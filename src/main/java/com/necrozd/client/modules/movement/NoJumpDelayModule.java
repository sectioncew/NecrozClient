package com.necrozd.client.modules.movement;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;

/** Removes the vanilla delay between consecutive jumps for the local player. */
public final class NoJumpDelayModule extends Module {

    private static volatile boolean active;
    private static volatile boolean onGroundOnly = true;

    private final BooleanSetting groundOnly = add(new BooleanSetting(
            "on_ground", "On Ground Only", "On Ground Only",
            "Only clear the delay while standing on the ground.",
            "Only clear the delay while standing on the ground.", true));

    public NoJumpDelayModule() {
        super("no_jump_delay", "No Jump Delay", "No Jump Delay",
                "Removes the small delay between jumps.", "Removes the small delay between jumps.",
                ModuleCategory.MOVEMENT, false);
    }

    @Override
    public void onEnable() { sync(); }

    @Override
    public void onDisable() { active = false; }

    @Override
    public void onShutdown() { active = false; }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return;
        sync();
    }

    private void sync() {
        active = isEnabled();
        onGroundOnly = groundOnly.get();
    }

    public static boolean shouldApply(net.minecraft.entity.Entity entity) {
        MinecraftClient client = MinecraftClient.getInstance();
        return active && client != null && client.player != null && client.world != null
                && entity == client.player && (!onGroundOnly || entity.isOnGround());
    }
}
