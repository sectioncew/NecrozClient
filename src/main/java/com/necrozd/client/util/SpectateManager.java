package com.necrozd.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;

import java.util.Locale;
import java.util.UUID;

public final class SpectateManager {
    private static volatile UUID targetUuid;
    private static volatile String targetName = "";

    private SpectateManager() {
    }

    public static boolean start(String name) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null
                || client.getNetworkHandler() == null || name == null || name.isBlank()) return false;
        String requested = name.trim();
        for (PlayerEntity player : client.world.getPlayers()) {
            if (!player.getGameProfile().getName().equalsIgnoreCase(requested)) continue;
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(player.getUuid());
            if (entry == null) return false;
            targetUuid = player.getUuid();
            targetName = entry.getProfile().getName();
            client.setCameraEntity(player);
            return true;
        }
        return false;
    }

    public static void stop() {
        targetUuid = null;
        targetName = "";
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) client.setCameraEntity(client.player);
    }

    public static boolean active() {
        return targetUuid != null;
    }

    public static void tick(MinecraftClient client) {
        UUID id = targetUuid;
        if (id == null) return;
        if (client == null || client.player == null || client.world == null || client.getNetworkHandler() == null) {
            targetUuid = null;
            targetName = "";
            return;
        }
        PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(id);
        if (entry == null) {
            stop();
            return;
        }
        PlayerEntity target = client.world.getPlayerByUuid(id);
        if (target == null || !target.isAlive()) {
            stop();
            return;
        }
        if (client.getCameraEntity() != target) client.setCameraEntity(target);
    }

    public static void render(DrawContext context) {
        UUID id = targetUuid;
        if (id == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.textRenderer == null) return;
        PlayerEntity target = client.world.getPlayerByUuid(id);
        if (target == null) return;
        String held = target.getMainHandStack().isEmpty()
                ? "Empty" : target.getMainHandStack().getName().getString();
        String status = String.format(Locale.ROOT, "SPEC  %s  HP %.1f  +%.1f  ARM %d  %s",
                targetName, target.getHealth(), target.getAbsorptionAmount(), target.getArmor(), held);
        int x = Math.max(4, (context.getScaledWindowWidth() - client.textRenderer.getWidth(status)) / 2);
        context.drawText(client.textRenderer, Text.literal(status), x, 12, 0xFFFFB8D5, true);
    }
}
