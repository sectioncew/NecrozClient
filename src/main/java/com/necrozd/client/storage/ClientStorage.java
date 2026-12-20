package com.necrozd.client.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.util.SafeFiles;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central RAM-first storage. Disk access is restricted to lifecycle and explicit
 * persistence calls; getters never perform I/O.
 */
public final class ClientStorage {
    public static final int SCHEMA = 1;
    private static final long MAX_BYTES = 1_048_576L;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Set<String> DATA_FILES = Set.of("friends", "staff", "macros", "waypoints");
    private static final Map<String, JsonObject> DATA = new ConcurrentHashMap<>();
    private static volatile JsonObject neural = new JsonObject();
    private static volatile Path root;
    private static volatile boolean initialized;

    private ClientStorage() {
    }

    public static synchronized void initialize() {
        if (initialized) return;
        Path gameDir = FabricLoader.getInstance().getGameDir();
        root = gameDir.resolve("necrozd");
        try {
            Files.createDirectories(root.resolve("configs"));
            Files.createDirectories(root.resolve("data"));
            Files.createDirectories(root.resolve("neural"));
            Files.createDirectories(root.resolve("cache"));
            reload();
            for (String name : DATA_FILES) {
                Path dataFile = root.resolve("data").resolve(name + ".json");
                if (!Files.isRegularFile(dataFile)) SafeFiles.atomicWrite(dataFile, GSON.toJson(envelope(new JsonObject())));
            }
            Path defaults = root.resolve("neural").resolve("default.json");
            if (!Files.isRegularFile(defaults)) {
                SafeFiles.atomicWrite(defaults, GSON.toJson(defaultNeural()));
            }
            initialized = true;
        } catch (IOException e) {
            NecrozDLCClient.LOGGER.error("[necrozd] storage initialization failed at {}", root, e);
            for (String key : DATA_FILES) DATA.putIfAbsent(key, new JsonObject());
            initialized = true;
        }
    }

    public static synchronized void reload() {
        ensureInitializedPath();
        for (String name : DATA_FILES) {
            DATA.put(name, readObject(root.resolve("data").resolve(name + ".json")));
        }
        Path neuralFile = root.resolve("neural").resolve("default.json");
        JsonObject loaded = readObject(neuralFile);
        neural = loaded.isEmpty() ? defaultNeural() : loaded;
    }

    public static JsonObject data(String name) {
        ensureInitializedPath();
        JsonObject value = DATA.get(name);
        return value == null ? new JsonObject() : value.deepCopy();
    }

    public static synchronized void replaceData(String name, JsonObject value, boolean persist) {
        ensureDataName(name);
        JsonObject next = value == null ? new JsonObject() : value.deepCopy();
        DATA.put(name, next);
        if (persist) saveData(name);
    }

    public static synchronized void saveData(String name) {
        ensureDataName(name);
        ensureInitializedPath();
        write(root.resolve("data").resolve(name + ".json"), envelope(DATA.get(name)));
    }

    public static JsonObject neural() {
        ensureInitializedPath();
        return neural.deepCopy();
    }

    public static synchronized void replaceNeural(JsonObject value, boolean persist) {
        neural = value == null ? defaultNeural() : value.deepCopy();
        if (persist) saveNeural();
    }

    public static synchronized void saveNeural() {
        ensureInitializedPath();
        write(root.resolve("neural").resolve("default.json"), envelope(neural));
    }

    public static synchronized void saveAll() {
        for (String name : DATA_FILES) saveData(name);
        saveNeural();
    }

    /** Clears sensitive in-memory state without touching user files on disk. */
    public static synchronized void clearSensitive() {
        for (String name : DATA_FILES) DATA.put(name, new JsonObject());
        neural = new JsonObject();
    }

    public static synchronized void wipeCache() {
        ensureInitializedPath();
        Path cache = root.resolve("cache");
        if (!Files.isDirectory(cache)) return;
        try (var paths = Files.list(cache)) {
            paths.forEach(path -> {
                try {
                    if (Files.isDirectory(path)) {
                        try (var children = Files.walk(path)) {
                            children.sorted(java.util.Comparator.reverseOrder()).forEach(child -> {
                                try {
                                    Files.deleteIfExists(child);
                                } catch (IOException e) {
                                    NecrozDLCClient.LOGGER.warn("[necrozd] cache cleanup failed for {}", child, e);
                                }
                            });
                        }
                    } else {
                        Files.deleteIfExists(path);
                    }
                } catch (IOException e) {
                    NecrozDLCClient.LOGGER.warn("[necrozd] cache cleanup failed for {}", path, e);
                }
            });
        } catch (IOException e) {
            NecrozDLCClient.LOGGER.warn("[necrozd] cache cleanup failed", e);
        }
    }

    /** Hide is supported by the DOS attribute provider; other OSes safely no-op. */
    public static void hideRoot() {
        ensureInitializedPath();
        if (!System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win")) return;
        try {
            Files.setAttribute(root, "dos:hidden", true);
        } catch (IOException | UnsupportedOperationException | IllegalArgumentException e) {
            NecrozDLCClient.LOGGER.debug("[necrozd] OS does not support hidden directory attribute", e);
        }
    }

    public static Path root() {
        ensureInitializedPath();
        return root;
    }

    public static Path configsDirectory() {
        return root().resolve("configs");
    }

    public static Path cacheDirectory() {
        return root().resolve("cache");
    }

    private static JsonObject readObject(Path path) {
        if (!Files.isRegularFile(path)) return new JsonObject();
        try {
            JsonElement parsed = JsonParser.parseString(SafeFiles.readLimited(path, MAX_BYTES));
            if (!parsed.isJsonObject()) throw new IOException("JSON root must be an object");
            JsonObject object = parsed.getAsJsonObject();
            JsonElement schema = object.get("schema");
            if (schema != null && schema.isJsonPrimitive() && schema.getAsInt() > SCHEMA) {
                throw new IOException("Unsupported future schema");
            }
            JsonElement payload = object.get("data");
            return payload != null && payload.isJsonObject() ? payload.getAsJsonObject() : object;
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.warn("[necrozd] ignoring invalid storage file {}", path, e);
            SafeFiles.quarantine(path);
            return new JsonObject();
        }
    }

    private static JsonObject envelope(JsonObject payload) {
        JsonObject result = new JsonObject();
        result.addProperty("schema", SCHEMA);
        result.add("data", payload == null ? new JsonObject() : payload.deepCopy());
        return result;
    }

    private static JsonObject defaultNeural() {
        JsonObject defaults = new JsonObject();
        defaults.addProperty("schema", SCHEMA);
        defaults.addProperty("samples", 0);
        defaults.add("rotationWeights", new JsonObject());
        defaults.add("aimPatterns", new JsonObject());
        defaults.add("combatStatistics", new JsonObject());
        return defaults;
    }

    private static void write(Path path, JsonObject object) {
        try {
            SafeFiles.atomicWrite(path, GSON.toJson(object));
        } catch (IOException e) {
            NecrozDLCClient.LOGGER.error("[necrozd] storage write failed: {}", path, e);
        }
    }

    private static void ensureDataName(String name) {
        if (!DATA_FILES.contains(name)) throw new IllegalArgumentException("Unknown data store: " + name);
    }

    private static void ensureInitializedPath() {
        if (root == null) initialize();
    }
}