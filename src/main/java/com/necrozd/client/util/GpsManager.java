package com.necrozd.client.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.necrozd.client.storage.ClientStorage;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKey;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class GpsManager {
    private static final Map<String, Waypoint> WAYPOINTS = new LinkedHashMap<>();
    private static final String[] ARROWS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
    private static volatile String activeName = "";

    private record Waypoint(String name, double x, double y, double z, String dimension, String server) {
    }

    private GpsManager() {
    }

    public static synchronized void load() {
        WAYPOINTS.clear();
        JsonElement element = ClientStorage.data("waypoints").get("items");
        if (element != null && element.isJsonArray()) {
            for (JsonElement value : element.getAsJsonArray()) {
                if (!value.isJsonObject()) continue;
                JsonObject object = value.getAsJsonObject();
                try {
                    String name = normalize(object.get("name").getAsString());
                    double x = object.get("x").getAsDouble();
                    double y = object.get("y").getAsDouble();
                    double z = object.get("z").getAsDouble();
                    String dimension = object.get("dimension").getAsString();
                    String server = object.get("server").getAsString();
                    if (validName(name) && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)) {
                        WAYPOINTS.put(name, new Waypoint(name, x, y, z, dimension, server));
                    }
                } catch (RuntimeException ignored) {
                }
            }
        }
        activeName = "";
    }

    public static synchronized boolean add(String name, double x, double y, double z, MinecraftClient client) {
        String normalized = normalize(name);
        if (!validName(normalized) || client == null || client.player == null || client.world == null
                || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) return false;
        String dimension = client.world.getRegistryKey().getValue().toString();
        String server = serverAddress(client);
        WAYPOINTS.put(normalized, new Waypoint(normalized, x, y, z, dimension, server));
        persist();
        return true;
    }

    public static synchronized boolean addCurrent(String name, MinecraftClient client) {
        if (client == null || client.player == null) return false;
        PlayerEntity player = client.player;
        return add(name, player.getX(), player.getY(), player.getZ(), client);
    }

    public static synchronized boolean remove(String name) {
        String normalized = normalize(name);
        if (WAYPOINTS.remove(normalized) == null) return false;
        if (activeName.equals(normalized)) activeName = "";
        persist();
        return true;
    }

    public static synchronized boolean setActive(String name) {
        String normalized = normalize(name);
        if (!WAYPOINTS.containsKey(normalized)) return false;
        activeName = normalized;
        return true;
    }

    public static synchronized void clearInMemory() {
        WAYPOINTS.clear();
        activeName = "";
    }

    public static void clearActive() {
        activeName = "";
    }

    public static synchronized List<String> names() {
        return new ArrayList<>(WAYPOINTS.keySet());
    }

    public static synchronized List<String> list() {
        List<String> result = new ArrayList<>(WAYPOINTS.size());
        for (Waypoint point : WAYPOINTS.values()) {
            result.add(point.name + " (" + Math.round(point.x) + ", " + Math.round(point.y)
                    + ", " + Math.round(point.z) + ") " + point.dimension);
        }
        return result;
    }

    public static void render(DrawContext context) {
        String selected = activeName;
        if (selected.isEmpty()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null || client.textRenderer == null) return;

        Waypoint waypoint;
        synchronized (GpsManager.class) {
            waypoint = WAYPOINTS.get(selected);
        }
        if (waypoint == null || !waypoint.server.equals(serverAddress(client))) return;

        String currentDimension = client.world.getRegistryKey().getValue().toString();
        double targetX = waypoint.x;
        double targetZ = waypoint.z;
        if (!currentDimension.equals(waypoint.dimension)) {
            if (isOverworldNether(currentDimension, waypoint.dimension)) {
                double factor = "minecraft:the_nether".equals(currentDimension) ? 0.125D : 8.0D;
                targetX *= factor;
                targetZ *= factor;
            } else {
                return;
            }
        }

        double dx = targetX - client.player.getX();
        double dz = targetZ - client.player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        double bearing = Math.toDegrees(Math.atan2(dz, dx)) - 90.0D;
        double relative = wrapDegrees(bearing - client.player.getYaw());
        String arrow = directionArrow(relative);
        String label = "GPS  " + waypoint.name + "  " + Math.round(distance) + "m  " + arrow;
        int x = Math.max(4, (context.getScaledWindowWidth() - client.textRenderer.getWidth(label)) / 2);
        int y = Math.max(4, context.getScaledWindowHeight() - 42);
        context.drawText(client.textRenderer, label, x, y, 0xFFFFB8D5, true);
    }

    private static boolean isOverworldNether(String current, String target) {
        return ("minecraft:overworld".equals(current) && "minecraft:the_nether".equals(target))
                || ("minecraft:the_nether".equals(current) && "minecraft:overworld".equals(target));
    }

    private static String directionArrow(double degrees) {
        int index = Math.floorMod((int) Math.round(degrees / 45.0D), 8);
        return ARROWS[index];
    }

    private static double wrapDegrees(double value) {
        value %= 360.0D;
        if (value >= 180.0D) value -= 360.0D;
        if (value < -180.0D) value += 360.0D;
        return value;
    }

    private static String serverAddress(MinecraftClient client) {
        if (client.getNetworkHandler() == null) return "disconnected";
        ServerInfo info = client.getNetworkHandler().getServerInfo();
        return info == null || info.address == null ? "singleplayer" : info.address.toLowerCase(Locale.ROOT);
    }

    private static synchronized void persist() {
        JsonArray array = new JsonArray();
        for (Waypoint point : WAYPOINTS.values()) {
            JsonObject object = new JsonObject();
            object.addProperty("name", point.name);
            object.addProperty("x", point.x);
            object.addProperty("y", point.y);
            object.addProperty("z", point.z);
            object.addProperty("dimension", point.dimension);
            object.addProperty("server", point.server);
            array.add(object);
        }
        JsonObject data = ClientStorage.data("waypoints");
        data.add("items", array);
        ClientStorage.replaceData("waypoints", data, true);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean validName(String name) {
        return name.matches("[a-z0-9_-]{1,32}");
    }
}
