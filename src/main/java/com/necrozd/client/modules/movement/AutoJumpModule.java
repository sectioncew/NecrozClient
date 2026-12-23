package com.necrozd.client.modules.movement;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

/** Legit auto-jump: sends the normal jump input while moving forward. */
public final class AutoJumpModule extends Module {
    private ClientPlayerEntity jumpOwner;

    private final BooleanSetting onlyForward = add(new BooleanSetting(
            "only_forward", "Only Forward", "Only Forward",
            "Jump only while moving forward, not while strafing.",
            "Jump only while moving forward, not while strafing.", true));
    private final BooleanSetting onGround = add(new BooleanSetting(
            "on_ground", "On Ground Only", "On Ground Only",
            "Do not attempt to jump while in the air.",
            "Do not attempt to jump while in the air.", true));

    public AutoJumpModule() {
        super("auto_jump", "Auto Jump", "Auto Jump",
                "Automatically jumps while you move.",
                "Automatically jumps while you move.",
                ModuleCategory.MOVEMENT, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return;
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) return;
        if (client.currentScreen != null) return;
        if (onGround.get() && !player.isOnGround()) return;
        if (player.isSneaking() || player.isUsingItem()) return;
        if (onlyForward.get()) {
            if (player.forwardSpeed <= 0.0F) return;
        } else if (player.forwardSpeed == 0.0F && player.sidewaysSpeed == 0.0F) {
            return;
        }
        player.setJumping(true);
        jumpOwner = player;
    }

    @Override
    public void onDisable() {
        if (jumpOwner != null) jumpOwner.setJumping(false);
        jumpOwner = null;
    }

    @Override
    public void onWorldChange() {
        onDisable();
    }
}
