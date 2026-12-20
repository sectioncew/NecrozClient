package com.necrozd.client.util;

import com.necrozd.client.social.SocialManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class StaffTracker {
    private static final Set<String> tabNow = new HashSet<>();
    private static final Set<String> tabPrevious = new HashSet<>();
    private static final Set<String> nearbyNow = new HashSet<>();
    private static final Set<String> nearbyPrevious = new HashSet<>();

    private StaffTracker() {
    }

    public static void tick(MinecraftClient client) {
        if (client == null || client.getNetworkHandler() == null || client.world == null || client.player == null) {
            clear();
            return;
        }

        tabNow.clear();
        for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
            String name = normalize(entry.getProfile().getName());
            if (!name.isEmpty() && SocialManager.isStaff(name)) tabNow.add(name);
        }
        for (String name : tabNow) {
            if (!tabPrevious.contains(name)) Notifications.warn("Staff joined the server: " + name);
        }
        for (String name : tabPrevious) {
            if (!tabNow.contains(name)) Notifications.info("Staff left the server: " + name);
        }

        nearbyNow.clear();
        for (PlayerEntity player : client.world.getPlayers()) {
            String name = normalize(player.getGameProfile().getName());
            if (SocialManager.isStaff(name) && client.player.squaredDistanceTo(player) <= 64.0D * 64.0D) {
                nearbyNow.add(name);
            }
        }
        for (String name : nearbyNow) {
            if (!nearbyPrevious.contains(name)) Notifications.warn("Staff entered stream range: " + name);
        }
        for (String name : nearbyPrevious) {
            if (!nearbyNow.contains(name)) Notifications.info("Staff left stream range: " + name);
        }

        tabPrevious.clear();
        tabPrevious.addAll(tabNow);
        nearbyPrevious.clear();
        nearbyPrevious.addAll(nearbyNow);
    }

    public static int nearbyCount() {
        return nearbyPrevious.size();
    }

    public static void render(DrawContext context) {
        int count = nearbyCount();
        if (count <= 0) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.textRenderer == null) return;
        String label = "STAFF " + count;
        int x = context.getScaledWindowWidth() - client.textRenderer.getWidth(label) - 8;
        context.drawText(client.textRenderer, label, x, 8, 0xFFFF5F78, true);
    }

    public static void clear() {
        tabNow.clear();
        tabPrevious.clear();
        nearbyNow.clear();
        nearbyPrevious.clear();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }
}
