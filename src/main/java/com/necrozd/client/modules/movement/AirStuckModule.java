package com.necrozd.client.modules.movement;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

/**
 * Freezes the player in mid-air by cancelling movement updates.
 *
 * LIMITATIONS:
 * - Singleplayer and vanilla/fabric/quilt servers only.
 * - Server-side position checks on anticheat servers will flag this.
 * - Does not cancel gravity on the server; client-only effect.
 */
public final class AirStuckModule extends Module {

    public static volatile boolean freezeMovement = false;

    public AirStuckModule() {
        super("air_stuck", "Air Stuck", "Зависание",
                "Freezes the player in mid-air by cancelling movement ticks.",
                "Замораживает игрока в воздухе, отменяя тики движения.",
                ModuleCategory.MOVEMENT, false);
    }

    @Override
    public void onEnable() {
        if (!isAllowedEnvironment()) {
            setEnabled(false);
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.player != null) {
                client.player.sendMessage(
                        Text.literal("§c[NECROZDLC] Air Stuck disabled: server not allowed"), false);
            }
            return;
        }
        freezeMovement = true;
    }

    @Override
    public void onDisable() {
        freezeMovement = false;
    }

    @Override
    public void onShutdown() {
        freezeMovement = false;
    }

    private boolean isAllowedEnvironment() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return false;
        if (client.isInSingleplayer()) return true;
        if (client.getNetworkHandler() != null && client.getNetworkHandler().getServerInfo() != null) {
            String brand = client.getNetworkHandler().getServerInfo().version.getString();
            if (brand != null) {
                String b = brand.toLowerCase();
                return b.contains("vanilla") || b.contains("fabric")
                        || b.contains("quilt") || b.contains("1.");
            }
        }
        return false;
    }
}
