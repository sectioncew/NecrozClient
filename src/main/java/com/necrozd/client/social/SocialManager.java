package com.necrozd.client.social;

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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Persistent storage for friends, staff, and custom entity tags.
 * All lists are case-insensitive (stored lowercase).
 */
public final class SocialManager {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final long MAX_FILE_BYTES = 256L * 1024L;
    private static Path file;

    private static final Set<String> friends = new HashSet<>();
    private static final Set<String> staff = new HashSet<>();
    private static final Map<String, String> tags = new LinkedHashMap<>();
    private static boolean loaded = false;

    private SocialManager() {}

    public static void load() {
        if (loaded) return;
        file = FabricLoader.getInstance().getConfigDir().resolve("necrozd").resolve("social.json");
        if (!Files.isRegularFile(file)) {
            loaded = true;
            return;
        }
        try {
            String text = SafeFiles.readLimited(file, MAX_FILE_BYTES);
            JsonElement root = JsonParser.parseString(text);
            if (!root.isJsonObject()) throw new IllegalStateException("social root is not an object");
            JsonObject object = root.getAsJsonObject();

            if (object.has("friends") && object.get("friends").isJsonArray()) {
                for (JsonElement el : object.getAsJsonArray("friends")) {
                    if (el.isJsonPrimitive()) {
                        String name = el.getAsString();
                        if (!name.isEmpty()) friends.add(name.toLowerCase(Locale.ROOT));
                    }
                }
            }

            if (object.has("staff") && object.get("staff").isJsonArray()) {
                for (JsonElement el : object.getAsJsonArray("staff")) {
                    if (el.isJsonPrimitive()) {
                        String name = el.getAsString();
                        if (!name.isEmpty()) staff.add(name.toLowerCase(Locale.ROOT));
                    }
                }
            }

            if (object.has("tags") && object.get("tags").isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : object.getAsJsonObject("tags").entrySet()) {
                    if (entry.getValue().isJsonPrimitive()) {
                        tags.put(entry.getKey().toLowerCase(Locale.ROOT), entry.getValue().getAsString());
                    }
                }
            }
            loaded = true;
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] social list could not be read, keeping defaults", e);
            SafeFiles.quarantine(file);
            loaded = true;
        }
    }

    private static void save() {
        if (file == null) return;
        JsonObject root = new JsonObject();

        com.google.gson.JsonArray friendsArr = new com.google.gson.JsonArray();
        for (String f : friends()) friendsArr.add(f);
        root.add("friends", friendsArr);

        com.google.gson.JsonArray staffArr = new com.google.gson.JsonArray();
        for (String s : staff()) staffArr.add(s);
        root.add("staff", staffArr);

        JsonObject tagObj = new JsonObject();
        for (Map.Entry<String, String> entry : tags.entrySet()) {
            tagObj.addProperty(entry.getKey(), entry.getValue());
        }
        root.add("tags", tagObj);

        try {
            SafeFiles.atomicWrite(file, GSON.toJson(root));
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] social list save failed", e);
        }
    }

    // ===== Friends =====
    public static List<String> friends() {
        List<String> sorted = new ArrayList<>(friends);
        sorted.sort(String::compareTo);
        return sorted;
    }

    public static boolean isFriend(String name) {
        if (name == null) return false;
        return friends.contains(name.toLowerCase(Locale.ROOT));
    }

    public static boolean addFriend(String name) {
        if (name == null || name.isEmpty()) return false;
        boolean added = friends.add(name.toLowerCase(Locale.ROOT));
        if (added) save();
        return added;
    }

    public static boolean removeFriend(String name) {
        if (name == null) return false;
        boolean removed = friends.remove(name.toLowerCase(Locale.ROOT));
        if (removed) save();
        return removed;
    }

    public static void clearFriends() {
        friends.clear();
        save();
    }

    // ===== Staff =====
    public static List<String> staff() {
        List<String> sorted = new ArrayList<>(staff);
        sorted.sort(String::compareTo);
        return sorted;
    }

    public static boolean isStaff(String name) {
        if (name == null) return false;
        return staff.contains(name.toLowerCase(Locale.ROOT));
    }

    public static boolean addStaff(String name) {
        if (name == null || name.isEmpty()) return false;
        boolean added = staff.add(name.toLowerCase(Locale.ROOT));
        if (added) save();
        return added;
    }

    public static boolean removeStaff(String name) {
        if (name == null) return false;
        boolean removed = staff.remove(name.toLowerCase(Locale.ROOT));
        if (removed) save();
        return removed;
    }

    public static void clearStaff() {
        staff.clear();
        save();
    }

    // ===== Tags =====
    public static void setTag(String name, String value) {
        if (name == null || value == null) return;
        tags.put(name.toLowerCase(Locale.ROOT), value);
        save();
    }

    public static void removeTag(String name) {
        if (name == null) return;
        if (tags.remove(name.toLowerCase(Locale.ROOT)) != null) save();
    }

    public static String getTag(String name) {
        if (name == null) return null;
        return tags.get(name.toLowerCase(Locale.ROOT));
    }

    public static Map<String, String> tags() {
        return new LinkedHashMap<>(tags);
    }

    public static String tagsSummary() {
        if (tags.isEmpty()) return "(none)";
        StringBuilder sb = new StringBuilder();
        int i = 0;
        for (Map.Entry<String, String> entry : tags.entrySet()) {
            if (i > 0) sb.append(", ");
            sb.append(entry.getKey()).append(":").append(entry.getValue());
            i++;
        }
        return sb.toString();
    }
}