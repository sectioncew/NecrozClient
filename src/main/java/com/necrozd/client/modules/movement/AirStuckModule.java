package com.necrozd.client.modules.movement;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

/**
 * Freezes the player in mid-air by cancelling movement updates.
 *
 * Client-side freeze. Remote servers may correct movement according to their rules.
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

}
