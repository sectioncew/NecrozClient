package com.necrozd.client.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.util.SafeFiles;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Util;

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
    private static final long SAVE_DEBOUNCE_MS = 750L;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static ModuleManager bound;
    private static Path file;
    private static volatile boolean dirty;
    private static boolean foreignSchema;
    private static long lastSave;

    private ConfigManager() {
    }

    private static Path file() {
        if (file == null) {
            Path configDirectory = FabricLoader.getInstance().getConfigDir().resolve("necrozd");
            Path currentFile = configDirectory.resolve("config.json");
            Path legacyFile = FabricLoader.getInstance().getGameDir()
                    .resolve("necrozdle").resolve("config.json");

            // The previous build wrote the main config to a misspelled game-root
            // directory. Copy it forward (rather than moving it) so migration is
            // non-destructive and the old file remains available as a backup.
            if (!Files.exists(currentFile) && Files.isRegularFile(legacyFile)) {
                try {
                    Files.createDirectories(configDirectory);
                    Files.copy(legacyFile, currentFile);
                    NecrozDLCClient.LOGGER.info(
                            "[necrozd] migrated legacy config from {} to {}", legacyFile, currentFile);
                } catch (java.nio.file.FileAlreadyExistsException ignored) {
                    // Another initialization path created the destination first.
                } catch (Exception e) {
                    NecrozDLCClient.LOGGER.warn(
                            "[necrozd] could not migrate legacy config; continuing with its original path", e);
                    file = legacyFile;
                    return file;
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

        Path path = file();
        if (!Files.exists(path)) {
            dirty = true; // write defaults on first flush
            return;
        }

        loading = true;
        try {
            String text = SafeFiles.readLimited(path, MAX_FILE_BYTES);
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
                try {
                    JsonElement enabled = moduleObject.get("enabled");
                    if (enabled != null && enabled.isJsonPrimitive()
                            && enabled.getAsJsonPrimitive().isBoolean()) {
                        module.setEnabled(enabled.getAsBoolean());
                    }
                } catch (RuntimeException e) {
                    rejected++;
                    NecrozDLCClient.LOGGER.warn("[necrozd] could not restore module state: {}", module.getId(), e);
                }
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
            NecrozDLCClient.LOGGER.info("[necrozd] config loaded: {} setting(s) applied, {} rejected",
                    applied, rejected);
            dirty = needsRewrite;
            lastSave = Util.getMeasuringTimeMs();
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] config could not be read, keeping defaults", e);
            SafeFiles.quarantine(path);
            dirty = true;
        } finally {
            loading = false;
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
        if (bound == null || (!dirty && !force)) {
            return;
        }
        long now = Util.getMeasuringTimeMs();
        if (!force && now - lastSave < SAVE_DEBOUNCE_MS) {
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

            SafeFiles.atomicWrite(file(), GSON.toJson(root));
            dirty = false;
            lastSave = Util.getMeasuringTimeMs();
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] config save failed", e);
        }
    }
}