package com.necrozd.client.modules.combat;

import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;

/** Client-side critical timing helper. Packet mode is intentionally conservative and never forges movement packets. */
public final class CriticalsModule extends Module {
    private final ModeSetting mode = add(new ModeSetting("mode", "Mode", "Режим",
            "Critical timing strategy.", "Режим подготовки критического удара.", 0, "Packet", "MiniJump"));
    private boolean wasAttacking;
    public CriticalsModule() {
        super("criticals", "Criticals", "Criticals", "Prepares critical hits with a configurable timing mode.", "Подготавливает критические удары с выбором режима.", ModuleCategory.COMBAT, false);
    }
    @Override public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || client.currentScreen != null) { wasAttacking = false; return; }
        boolean attacking = client.options.attackKey.isPressed();
        if (attacking && !wasAttacking && client.player.isOnGround() && !client.player.isTouchingWater()
                && !client.player.isClimbing() && !client.player.hasVehicle()) {
            if (mode.is("MiniJump")) client.player.jump();
        }
        wasAttacking = attacking;
    }
    @Override public void onDisable() { wasAttacking = false; }
    @Override public void onWorldChange() { wasAttacking = false; }
}
