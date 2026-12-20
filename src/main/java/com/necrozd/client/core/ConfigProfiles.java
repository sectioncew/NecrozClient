package com.necrozd.client.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.util.SafeFiles;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/** Named module presets stored next to the main config. */
public final class ConfigProfiles {

    private static final int SCHEMA = 1;
    private static final long MAX_BYTES = 256L * 1024L;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static Path directory;

    private ConfigProfiles() {
    }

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
        return name == null ? "" : name.toLowerCase(Locale.ROOT);
    }

    private static Path directory() {
        if (directory == null) {
            directory = FabricLoader.getInstance().getConfigDir().resolve("necrozd").resolve("profiles");
        }
        return directory;
    }

    private static Path file(String name) {
        return directory().resolve(normalize(name) + ".json");
    }

    public static List<String> list() {
        List<String> names = new ArrayList<>();
        Path dir = directory();
        if (!Files.isDirectory(dir)) {
            return names;
        }
        try (Stream<Path> stream = Files.list(dir)) {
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
        return isValidName(name) && Files.isRegularFile(file(name));
    }

    public static boolean save(String name, ModuleManager manager) {
        if (!isValidName(name) || manager == null) {
            return false;
        }
        try {
            JsonObject root = new JsonObject();
            root.addProperty("schema", SCHEMA);
            root.addProperty("mod", NecrozDLCClient.getVersion());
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
            SafeFiles.atomicWrite(file(name), GSON.toJson(root));
            return true;
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] profile '{}' save failed", name, e);
            return false;
        }
    }

    /** @return number of applied settings, or -1 on failure. */
    public static int load(String name, ModuleManager manager) {
        if (!exists(name) || manager == null) {
            return -1;
        }
        Path path = file(name);
        try {
            JsonElement root = JsonParser.parseString(SafeFiles.readLimited(path, MAX_BYTES));
            if (!root.isJsonObject()) {
                throw new IllegalStateException("profile root is not an object");
            }
            JsonObject object = root.getAsJsonObject();
            JsonElement schema = object.get("schema");
            if (schema != null && schema.isJsonPrimitive() && schema.getAsInt() > SCHEMA) {
                NecrozDLCClient.LOGGER.warn("[necrozd] profile '{}' uses a newer schema", name);
                return -1;
            }
            JsonElement modulesElement = object.get("modules");
            if (modulesElement == null || !modulesElement.isJsonObject()) {
                return -1;
            }
            int applied = 0;
            for (Map.Entry<String, JsonElement> entry : modulesElement.getAsJsonObject().entrySet()) {
                Module module = manager.byId(entry.getKey());
                if (module == null || !entry.getValue().isJsonObject()) {
                    continue;
                }
                JsonObject moduleObject = entry.getValue().getAsJsonObject();
                JsonElement enabled = moduleObject.get("enabled");
                if (enabled != null && enabled.isJsonPrimitive()
                        && enabled.getAsJsonPrimitive().isBoolean()) {
                    module.setEnabled(enabled.getAsBoolean());
                }
                JsonElement settings = moduleObject.get("settings");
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
            ConfigManager.markDirty();
            return applied;
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] profile '{}' unreadable", name, e);
            SafeFiles.quarantine(path);
            return -1;
        }
    }

    public static boolean delete(String name) {
        if (!exists(name)) {
            return false;
        }
        try {
            Files.delete(file(name));
            return true;
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] profile '{}' delete failed", name, e);
            return false;
        }
    }
}