package com.necrozd.client.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.util.SafeFiles;
import com.necrozd.client.storage.ClientStorage;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * Versioned module config. Presentation preferences live in ClientPreferences, not here.
 * Nothing but module state and setting values is ever written.
 */
public final class ConfigManager {

    public static final int SCHEMA = 2;
    private static final long MAX_FILE_BYTES = 256L * 1024L;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static ModuleManager bound;
    private static Path file;
    private static volatile boolean dirty;
    private static boolean foreignSchema;
    private static volatile boolean memoryOnly;
    private static String memorySnapshot;

    public static boolean isMemoryOnly() { return memoryOnly; }

    public static synchronized void setMemoryOnly(boolean enabled) {
        if (memoryOnly == enabled) return;
        if (enabled) {
            ConfigProfilesManager.captureDiskProfiles();
            memoryOnly = true;
            SafeFiles.setMemoryOnly(true);
            dirty = true;
            if (!loading) save();
        } else {
            memoryOnly = false;
            SafeFiles.setMemoryOnly(false);
            ConfigProfilesManager.flushMemoryProfiles();
            dirty = true;
            save();
        }
    }

    private ConfigManager() {
    }

    private static Path file() {
        if (file == null) {
            Path currentFile = ClientStorage.configsDirectory().resolve("default.json");
            Path legacyFile = FabricLoader.getInstance().getConfigDir()
                    .resolve("necrozd").resolve("config.json");
            Path misspelledLegacy = FabricLoader.getInstance().getGameDir()
                    .resolve("necrozdle").resolve("config.json");
            Path source = Files.isRegularFile(legacyFile) ? legacyFile : misspelledLegacy;
            if (!Files.exists(currentFile) && Files.isRegularFile(source)) {
                try {
                    SafeFiles.atomicWrite(currentFile, SafeFiles.readLimited(source, MAX_FILE_BYTES));
                    NecrozDLCClient.LOGGER.info("[necrozd] migrated legacy settings from {} to {}",
                            source, currentFile);
                } catch (java.nio.file.FileAlreadyExistsException ignored) {
                } catch (Exception e) {
                    NecrozDLCClient.LOGGER.warn("[necrozd] could not migrate legacy settings", e);
                }
            }
            file = currentFile;
        }
        return file;
    }

    public static void markDirty() {
        if (loading) return;
        dirty = true;
    }

    private static boolean loading;
    private static boolean shutdownHookInstalled;

    public static synchronized void load(ModuleManager manager) {
        bound = manager;
        manager.setPersistenceHook(ConfigManager::markDirty);
        if (!shutdownHookInstalled) {
            try {
                Runtime.getRuntime().addShutdownHook(new Thread(() -> flush(true), "necrozd-config-save"));
                shutdownHookInstalled = true;
            } catch (IllegalStateException | SecurityException ignored) {
                // The normal client shutdown path can still flush the config.
            }
        }
        foreignSchema = false;

        Path path = memoryOnly ? null : file();
        String text = memoryOnly ? memorySnapshot : null;
        if (!memoryOnly && path != null && Files.exists(path)) {
            try { text = SafeFiles.readLimited(path, MAX_FILE_BYTES); }
            catch (Exception readFailure) { text = null; }
        }
        if (text == null) {
            dirty = true;
            return;
        }

        loading = true;
        try {
            JsonElement root = JsonParser.parseString(text);
            if (!root.isJsonObject()) {
                throw new IllegalStateException("config root is not an object");
            }
            JsonObject object = root.getAsJsonObject();
            int schema = readInt(object, "schema", 1);
            if (schema > SCHEMA) {
                foreignSchema = true;
                NecrozDLCClient.LOGGER.warn(
                        "[necrozd] config schema {} is newer than supported {}; leaving the file untouched",
                        schema, SCHEMA);
                dirty = false;
                return;
            }

            int applied = 0;
            int rejected = 0;
            boolean needsRewrite = schema < SCHEMA;
            JsonElement modulesElement = object.get("modules");
            JsonObject configuredModules = modulesElement != null && modulesElement.isJsonObject()
                    ? modulesElement.getAsJsonObject() : new JsonObject();
            if (modulesElement == null || !modulesElement.isJsonObject()) {
                needsRewrite = true;
            }
            if (!configuredModules.has("kill_aura")) {
                for (String legacyId : new String[]{"neuro_aura", "aim_assist", "trigger_bot"}) {
                    JsonElement legacy = configuredModules.get(legacyId);
                    if (legacy != null && legacy.isJsonObject()) {
                        configuredModules.add("kill_aura", legacy.deepCopy());
                        needsRewrite = true;
                        break;
                    }
                }
            }
            for (Module module : manager.all()) {
                JsonElement moduleElement = configuredModules.get(module.getId());
                if (moduleElement == null || !moduleElement.isJsonObject()) continue;
                JsonElement enabled = moduleElement.getAsJsonObject().get("enabled");
                if (enabled != null && enabled.isJsonPrimitive()
                        && enabled.getAsJsonPrimitive().isBoolean() && module.isEnabled()) {
                    module.setEnabled(false);
                }
            }

            for (Module module : manager.all()) {
                JsonElement moduleElement = configuredModules.get(module.getId());
                if (moduleElement == null) {
                    needsRewrite = true;
                    continue;
                }
                if (!moduleElement.isJsonObject()) {
                    rejected++;
                    needsRewrite = true;
                    continue;
                }
                JsonObject moduleObject = moduleElement.getAsJsonObject();
                JsonElement settingsElement = moduleObject.get("settings");
                if (settingsElement == null || !settingsElement.isJsonObject()) {
                    needsRewrite |= !module.getSettings().isEmpty();
                    if (settingsElement != null) rejected++;
                } else {
                    JsonObject configuredSettings = settingsElement.getAsJsonObject();
                    for (Setting setting : module.getSettings()) {
                        if (!configuredSettings.has(setting.getId())) needsRewrite = true;
                    }
                    for (Map.Entry<String, JsonElement> settingEntry : configuredSettings.entrySet()) {
                        try {
                            Setting setting = module.getSetting(settingEntry.getKey());
                            if (setting != null && setting.read(settingEntry.getValue())) {
                                applied++;
                            } else {
                                rejected++;
                                needsRewrite = true;
                            }
                        } catch (RuntimeException e) {
                            rejected++;
                            needsRewrite = true;
                            NecrozDLCClient.LOGGER.warn("[necrozd] could not restore setting {}.{}",
                                    module.getId(), settingEntry.getKey(), e);
                        }
                    }
                }
            }
            for (Module module : manager.all()) {
                JsonElement moduleElement = configuredModules.get(module.getId());
                if (moduleElement == null || !moduleElement.isJsonObject()) continue;
                JsonElement enabled = moduleElement.getAsJsonObject().get("enabled");
                if (enabled != null && enabled.isJsonPrimitive()
                        && enabled.getAsJsonPrimitive().isBoolean()) {
                    module.setEnabled(enabled.getAsBoolean());
                }
            }

            NecrozDLCClient.LOGGER.info("[necrozd] config loaded: {} setting(s) applied, {} rejected",
                    applied, rejected);
            dirty = needsRewrite;
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] config could not be read, keeping defaults", e);
            if (path != null) SafeFiles.quarantine(path);
            dirty = true;
        } finally {
            loading = false;
        }
        if (memoryOnly) {
            dirty = true;
            save();
        }
    }

    private static int readInt(JsonObject object, String key, int fallback) {
        JsonElement element = object.get(key);
        if (element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            return element.getAsInt();
        }
        return fallback;
    }

    public static void flush(boolean force) {
        if (!force || bound == null || !dirty) {
            return;
        }
        save();
    }

    public static synchronized void save() {
        if (bound == null || foreignSchema) {
            return;
        }
        try {
            JsonObject root = new JsonObject();
            root.addProperty("schema", SCHEMA);
            root.addProperty("mod", NecrozDLCClient.getVersion());

            JsonObject modules = new JsonObject();
            for (Module module : bound.all()) {
                JsonObject moduleObject = new JsonObject();
                moduleObject.addProperty("enabled", module.isEnabled());
                JsonObject settings = new JsonObject();
                for (Setting setting : module.getSettings()) {
                    settings.add(setting.getId(), setting.write());
                }
                moduleObject.add("settings", settings);
                modules.add(module.getId(), moduleObject);
            }
            root.add("modules", modules);

            memorySnapshot = GSON.toJson(root);
            if (!memoryOnly) SafeFiles.atomicWrite(file(), memorySnapshot);
            dirty = false;
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] config save failed", e);
        }
    }
}