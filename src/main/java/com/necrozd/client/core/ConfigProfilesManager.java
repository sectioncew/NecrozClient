package com.necrozd.client.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.util.SafeFiles;
import com.necrozd.client.storage.ClientStorage;
import com.necrozd.client.neural.NeuralCombatEngine;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.time.Instant;
import java.util.Map;

/**
 * Manages named configuration profiles.
 *
 * Each profile is stored as a separate JSON file in the "profiles" subdirectory.
 * Profiles contain the full state of all modules: enabled state and every setting.
 *
 * File format:
 * {
 *   "schema": 1,
 *   "modVersion": "0.8.0",
 *   "modules": {
 *     "module_id": { "enabled": true, "settings": { "setting_id": <value> } }
 *   }
 * }
 */
public final class ConfigProfilesManager {

    private static final int SCHEMA = 1;
    private static final long MAX_BYTES = 512L * 1024L;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static Path directory;
    private static volatile String activeProfile = "";
    private static final Map<String, String> MEMORY_PROFILES = new LinkedHashMap<>();

    /** Copies existing profiles into RAM before SafeFiles is locked to memory-only mode. */
    public static void captureDiskProfiles() {
        if (ConfigManager.isMemoryOnly()) return;
        for (String name : list()) {
            try {
                MEMORY_PROFILES.put(normalize(name), SafeFiles.readLimited(file(name), MAX_BYTES));
            } catch (Exception e) {
                NecrozDLCClient.LOGGER.warn("[necrozd] could not cache profile '{}' for MemoryOnly", name, e);
            }
        }
    }

    /** Writes RAM-only profiles back atomically when MemoryOnly is disabled. */
    public static void flushMemoryProfiles() {
        if (ConfigManager.isMemoryOnly() || MEMORY_PROFILES.isEmpty()) return;
        boolean complete = true;
        for (Map.Entry<String, String> entry : MEMORY_PROFILES.entrySet()) {
            try {
                SafeFiles.atomicWrite(file(entry.getKey()), entry.getValue());
            } catch (Exception e) {
                complete = false;
                NecrozDLCClient.LOGGER.error("[necrozd] could not persist RAM profile '{}'", entry.getKey(), e);
            }
        }
        if (complete) MEMORY_PROFILES.clear();
    }

    public static String activeName() {
        return activeProfile;
    }

    private ConfigProfilesManager() {
    }

    /** Valid profile name: a-z, 0-9, underscore, hyphen; 1-32 characters. */
    public static boolean isValidName(String name) {
        if (name == null || name.isEmpty() || name.length() > 32) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-';
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    public static String normalize(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ROOT).trim();
    }

    private static Path directory() {
        if (directory == null) {
            directory = ClientStorage.configsDirectory();
        }
        return directory;
    }

    private static Path file(String name) {
        return directory().resolve(normalize(name) + ".json");
    }

    /** Returns all profile names on disk, sorted alphabetically. */
    public static List<String> list() {
        List<String> names = new ArrayList<>();
        if (ConfigManager.isMemoryOnly()) {
            names.addAll(MEMORY_PROFILES.keySet());
            names.sort(String::compareTo);
            return names;
        }
        Path dir = directory();
        if (!Files.isDirectory(dir)) {
            return names;
        }
        try (var stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile).forEach(path -> {
                String fileName = path.getFileName().toString();
                if (fileName.endsWith(".json")) {
                    String name = fileName.substring(0, fileName.length() - 5);
                    if (isValidName(name)) {
                        names.add(name);
                    }
                }
            });
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] could not list profiles", e);
        }
        names.sort(String::compareTo);
        return names;
    }

    public static boolean exists(String name) {
        return isValidName(name) && (ConfigManager.isMemoryOnly() ? MEMORY_PROFILES.containsKey(normalize(name)) : Files.isRegularFile(file(name)));
    }

    /** Saves the current state of all modules to a named profile. */
    public static boolean save(String name, ModuleManager manager) {
        if (!isValidName(name) || manager == null) {
            return false;
        }
        try {
            JsonObject root = new JsonObject();
            root.addProperty("schema", SCHEMA);
            root.addProperty("modVersion", NecrozDLCClient.getVersion());
            root.addProperty("createdAt", Instant.now().toString());
            root.addProperty("description", "NecrozClient module, settings, HUD and neural profile");
            root.add("preferences", ClientPreferences.get().toProfileJson());
            if (!ConfigManager.isMemoryOnly()) NeuralCombatEngine.save();
            root.add("neural", ClientStorage.neural());

            JsonObject modules = new JsonObject();
            for (Module module : manager.all()) {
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

            String serialized = GSON.toJson(root);
            if (ConfigManager.isMemoryOnly()) MEMORY_PROFILES.put(normalize(name), serialized);
            else SafeFiles.atomicWrite(file(name), serialized);
            activeProfile = normalize(name);
            NecrozDLCClient.LOGGER.info("[necrozd] profile '{}' saved ({} modules)",
                    name, manager.size());
            return true;
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] profile '{}' save failed", name, e);
            return false;
        }
    }

    /**
     * Loads a profile and applies it to all matching modules.
     *
     * @return number of applied settings, or -1 on failure.
     */
    public static int load(String name, ModuleManager manager) {
        if (!exists(name) || manager == null) {
            return -1;
        }
        Path path = ConfigManager.isMemoryOnly() ? null : file(name);
        try {
            String serialized = ConfigManager.isMemoryOnly() ? MEMORY_PROFILES.get(normalize(name))
                    : SafeFiles.readLimited(path, MAX_BYTES);
            JsonElement root = JsonParser.parseString(serialized);
            if (!root.isJsonObject()) {
                throw new IllegalStateException("profile root is not an object");
            }
            JsonObject object = root.getAsJsonObject();

            JsonElement schema = object.get("schema");
            if (schema != null && schema.isJsonPrimitive() && schema.getAsInt() > SCHEMA) {
                // Never partially apply (and then overwrite) a format we do not understand.
                NecrozDLCClient.LOGGER.warn("[necrozd] profile '{}' uses a newer schema, leaving it untouched", name);
                return -1;
            }

            JsonElement modulesElement = object.get("modules");
            if (modulesElement == null || !modulesElement.isJsonObject()) {
                return -1;
            }

            int applied = 0;
            Map<String, JsonObject> moduleMap = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> entry : modulesElement.getAsJsonObject().entrySet()) {
                if (entry.getValue().isJsonObject()) {
                    moduleMap.put(canonicalModuleId(entry.getKey()), entry.getValue().getAsJsonObject());
                }
            }

            // Disable modules first, apply all settings, then enable the requested modules.
            for (Map.Entry<String, JsonObject> entry : moduleMap.entrySet()) {
                Module module = manager.byId(entry.getKey());
                if (module == null) continue;
                JsonElement enabled = entry.getValue().get("enabled");
                if (enabled != null && enabled.isJsonPrimitive()
                        && enabled.getAsJsonPrimitive().isBoolean() && module.isEnabled()) {
                    module.setEnabled(false);
                }
            }

            for (Map.Entry<String, JsonObject> entry : moduleMap.entrySet()) {
                Module module = manager.byId(entry.getKey());
                if (module == null) continue;
                JsonElement settings = entry.getValue().get("settings");
                if (settings != null && settings.isJsonObject()) {
                    for (Map.Entry<String, JsonElement> settingEntry
                            : settings.getAsJsonObject().entrySet()) {
                        Setting setting = module.getSetting(settingEntry.getKey());
                        if (setting != null && setting.read(settingEntry.getValue())) {
                            applied++;
                        }
                    }
                }
            }

            for (Map.Entry<String, JsonObject> entry : moduleMap.entrySet()) {
                Module module = manager.byId(entry.getKey());
                if (module == null) continue;
                JsonElement enabled = entry.getValue().get("enabled");
                if (enabled != null && enabled.isJsonPrimitive()
                        && enabled.getAsJsonPrimitive().isBoolean() && enabled.getAsBoolean()) {
                    module.setEnabled(true);
                }
            }

            JsonElement neural = object.get("neural");
            if (neural != null && neural.isJsonObject()) {
                ClientStorage.replaceNeural(neural.getAsJsonObject(), !ConfigManager.isMemoryOnly());
                NeuralCombatEngine.load();
            }

            JsonElement preferences = object.get("preferences");
            if (preferences != null && preferences.isJsonObject()) {
                ClientPreferences.get().applyProfileJson(preferences.getAsJsonObject());
            }

            activeProfile = normalize(name);
            ConfigManager.markDirty();
            NecrozDLCClient.LOGGER.info("[necrozd] profile '{}' loaded ({} settings applied)",
                    name, applied);
            return applied;
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] profile '{}' unreadable", name, e);
            if (path != null) SafeFiles.quarantine(path);
            return -1;
        }
    }


    /** Legacy combat module identifiers converge on the canonical KillAura profile entry. */
    private static String canonicalModuleId(String id) {
        return switch (id) {
            case "neuro_aura", "aim_assist", "trigger_bot" -> "kill_aura";
            default -> id;
        };
    }

    /** Human-readable profile summary; disk access occurs only on explicit .cfg info. */
    public static String info(String name, ModuleManager manager) {
        if (!exists(name) || manager == null) return null;
        try {
            String serialized = ConfigManager.isMemoryOnly() ? MEMORY_PROFILES.get(normalize(name))
                    : SafeFiles.readLimited(file(name), MAX_BYTES);
            JsonElement parsed = JsonParser.parseString(serialized);
            if (!parsed.isJsonObject()) return null;
            JsonObject root = parsed.getAsJsonObject();
            String created = root.has("createdAt") ? root.get("createdAt").getAsString() : "unknown";
            String version = root.has("modVersion") ? root.get("modVersion").getAsString() : "unknown";
            String description = root.has("description") ? root.get("description").getAsString() : "Legacy profile";
            JsonElement moduleElement = root.get("modules");
            StringBuilder enabled = new StringBuilder();
            int enabledCount = 0;
            int parameterCount = 0;
            int shownParameters = 0;
            StringBuilder parameters = new StringBuilder();
            if (moduleElement != null && moduleElement.isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : moduleElement.getAsJsonObject().entrySet()) {
                    if (!entry.getValue().isJsonObject()) continue;
                    JsonElement state = entry.getValue().getAsJsonObject().get("enabled");
                    if (state != null && state.isJsonPrimitive() && state.getAsBoolean()) {
                        if (enabledCount++ > 0) enabled.append(", ");
                        enabled.append(entry.getKey());
                    }
                    JsonElement settings = entry.getValue().getAsJsonObject().get("settings");
                    if (settings != null && settings.isJsonObject()) {
                        parameterCount += settings.getAsJsonObject().size();
                        for (Map.Entry<String, JsonElement> setting : settings.getAsJsonObject().entrySet()) {
                            if (shownParameters >= 10) break;
                            if (shownParameters++ > 0) parameters.append(", ");
                            parameters.append(entry.getKey()).append('.').append(setting.getKey())
                                    .append('=').append(setting.getValue());
                        }
                    }
                }
            }
            return "Profile " + normalize(name) + " | created=" + created + " | client=" + version
                    + " | enabled=" + enabledCount + " [" + enabled + "] | parameters=" + parameterCount
                    + " [" + parameters + "] | " + description;
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.warn("[necrozd] could not inspect profile '{}'", name, e);
            return null;
        }
    }

    /** Deletes a profile from disk. */
    public static boolean delete(String name) {
        if (!exists(name)) {
            return false;
        }
        if (ConfigManager.isMemoryOnly()) return MEMORY_PROFILES.remove(normalize(name)) != null;
        try {
            Files.delete(file(name));
            NecrozDLCClient.LOGGER.info("[necrozd] profile '{}' deleted", name);
            return true;
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] profile '{}' delete failed", name, e);
            return false;
        }
    }

    /** Renames a profile on disk. */
    public static boolean rename(String from, String to) {
        if (!exists(from) || !isValidName(to) || exists(to)) {
            return false;
        }
        if (ConfigManager.isMemoryOnly()) {
            String value = MEMORY_PROFILES.remove(normalize(from));
            if (value == null) return false;
            MEMORY_PROFILES.put(normalize(to), value);
            if (activeProfile.equals(normalize(from))) activeProfile = normalize(to);
            return true;
        }
        try {
            Path source = file(from);
            Path target = file(to);
            Files.createDirectories(target.getParent());
            Files.move(source, target);
            NecrozDLCClient.LOGGER.info("[necrozd] profile '{}' renamed to '{}'", from, to);
            return true;
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] profile '{}' rename failed", from, e);
            return false;
        }
    }
}