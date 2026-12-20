package com.necrozd.client.social;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.necrozd.client.storage.ClientStorage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Case-insensitive social lists backed by the centralized ClientStorage RAM cache. */
public final class SocialManager {
    private static final Set<String> friends = new TreeSet<>();
    private static final Set<String> staff = new TreeSet<>();
    private static final Map<String, String> tags = new LinkedHashMap<>();
    private static boolean loaded;

    private SocialManager() {
    }

    public static synchronized void load() {
        if (loaded) return;
        reload();
    }

    public static synchronized void reload() {
        friends.clear();
        staff.clear();
        tags.clear();
        readNames(ClientStorage.data("friends").get("players"), friends);
        readNames(ClientStorage.data("staff").get("players"), staff);
        JsonElement tagElement = ClientStorage.data("friends").get("tags");
        if (tagElement != null && tagElement.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : tagElement.getAsJsonObject().entrySet()) {
                if (entry.getValue().isJsonPrimitive() && entry.getValue().getAsJsonPrimitive().isString()) {
                    tags.put(normalize(entry.getKey()), entry.getValue().getAsString());
                }
            }
        }
        loaded = true;
    }

    /** Panic-only RAM reset. Does not write or delete persistent user data. */
    public static synchronized void clearInMemory() {
        friends.clear();
        staff.clear();
        tags.clear();
    }

    private static void readNames(JsonElement element, Set<String> destination) {
        if (element == null || !element.isJsonArray()) return;
        for (JsonElement value : element.getAsJsonArray()) {
            if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                String name = normalize(value.getAsString());
                if (!name.isEmpty() && name.length() <= 16) destination.add(name);
            }
        }
    }

    private static String normalize(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    private static void saveFriends() {
        JsonObject object = ClientStorage.data("friends");
        JsonArray values = new JsonArray();
        for (String name : friends) values.add(name);
        object.add("players", values);
        JsonObject tagObject = new JsonObject();
        for (Map.Entry<String, String> entry : tags.entrySet()) tagObject.addProperty(entry.getKey(), entry.getValue());
        object.add("tags", tagObject);
        ClientStorage.replaceData("friends", object, true);
    }

    private static void saveStaff() {
        JsonObject object = ClientStorage.data("staff");
        JsonArray values = new JsonArray();
        for (String name : staff) values.add(name);
        object.add("players", values);
        ClientStorage.replaceData("staff", object, true);
    }

    public static synchronized List<String> friends() {
        return new ArrayList<>(friends);
    }

    public static synchronized boolean isFriend(String name) {
        if (name == null) return false;
        for (String friend : friends) if (friend.equalsIgnoreCase(name)) return true;
        return false;
    }

    public static synchronized boolean addFriend(String name) {
        String normalized = normalize(name);
        if (!validName(normalized) || !friends.add(normalized)) return false;
        saveFriends();
        return true;
    }

    public static synchronized boolean removeFriend(String name) {
        if (name == null || !friends.remove(normalize(name))) return false;
        saveFriends();
        return true;
    }

    public static synchronized void clearFriends() {
        friends.clear();
        saveFriends();
    }

    public static synchronized List<String> staff() {
        return new ArrayList<>(staff);
    }

    public static synchronized boolean isStaff(String name) {
        if (name == null) return false;
        for (String member : staff) if (member.equalsIgnoreCase(name)) return true;
        return false;
    }

    public static synchronized boolean addStaff(String name) {
        String normalized = normalize(name);
        if (!validName(normalized) || !staff.add(normalized)) return false;
        saveStaff();
        return true;
    }

    public static synchronized boolean removeStaff(String name) {
        if (name == null || !staff.remove(normalize(name))) return false;
        saveStaff();
        return true;
    }

    public static synchronized void clearStaff() {
        staff.clear();
        saveStaff();
    }

    public static synchronized void setTag(String name, String value) {
        if (name == null || value == null || name.isBlank()) return;
        tags.put(normalize(name), value);
        saveFriends();
    }

    public static synchronized void removeTag(String name) {
        if (name != null && tags.remove(normalize(name)) != null) saveFriends();
    }

    public static synchronized String getTag(String name) {
        return name == null ? null : tags.get(normalize(name));
    }

    public static synchronized Map<String, String> tags() {
        return new LinkedHashMap<>(tags);
    }

    public static synchronized String tagsSummary() {
        if (tags.isEmpty()) return "(none)";
        StringBuilder result = new StringBuilder();
        for (Map.Entry<String, String> entry : tags.entrySet()) {
            if (!result.isEmpty()) result.append(", ");
            result.append(entry.getKey()).append(':').append(entry.getValue());
        }
        return result.toString();
    }

    private static boolean validName(String name) {
        if (name.isEmpty() || name.length() > 16) return false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == '_')) return false;
        }
        return true;
    }
}
