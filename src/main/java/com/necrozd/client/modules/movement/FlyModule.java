package com.necrozd.client.modules.movement;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

/** Client-side flight modes available in both integrated and remote worlds. */
public final class FlyModule extends Module {

    private final ModeSetting mode = add(new ModeSetting(
            "mode", "Mode", "Режим",
            "Flight style: Creative abilities or direct velocity.",
            "Режим полёта: способности креатива или прямая скорость.",
            0, "Creative", "Velocity"));

    private final NumberSetting speed = add(NumberSetting.ofDouble(
            "speed", "Speed", "Скорость",
            "Flight speed multiplier.",
            "Множитель скорости полёта.",
            1.0, 0.1, 5.0, 0.1, "x"));

    private final NumberSetting verticalSpeed = add(NumberSetting.ofDouble(
            "vertical_speed", "Vertical Speed", "Вертикальная скорость",
            "Vertical movement speed for Velocity mode.",
            "Скорость вертикального движения в режиме Velocity.",
            0.6, 0.1, 3.0, 0.1, "x"));

    private final BooleanSetting antiKick = add(new BooleanSetting(
            "anti_kick", "Anti-kick", "Анти-кик",
            "Periodically nudges vertical velocity to reduce idle kicks on some servers.",
            "Периодически корректирует вертикальную скорость, чтобы уменьшить кики за простой.", true));


    private long lastAntiKickTime = 0L;
    private boolean warned;
    private boolean abilitiesSaved;
    private ClientPlayerEntity abilitiesOwner;
    private double velocityX, velocityY, velocityZ;
    private boolean savedAllowFlying;
    private boolean savedFlying;
    private float savedFlySpeed;

    public FlyModule() {
        super("fly", "Fly", "Полёт",
                "Allows flying in survival/adventure mode.",
                "Позволяет летать в режиме выживания/приключения.",
                ModuleCategory.MOVEMENT, false);
    }

    @Override
    public void onEnable() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!canUse(client)) {
            setEnabled(false);
            if (client != null && client.player != null) {
                client.player.sendMessage(Text.literal("§c[NECROZDLC] Fly: disabled in this environment."), false);
            }
            return;
        }
        saveAbilities();
        warned = false;
        lastAntiKickTime = 0L;
    }

    @Override
    public void onDisable() {
        velocityX = velocityY = velocityZ = 0.0D;
        restoreAbilities();
    }

    @Override
    public void onShutdown() {
        velocityX = velocityY = velocityZ = 0.0D;
        // Never let temporary ability changes leak into options.txt or the server.
        restoreAbilities();
    }

    @Override
    public void onWorldChange() {
        velocityX = velocityY = velocityZ = 0.0D;
        restoreAbilities();
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || client.currentScreen != null) return;
        if (!canUse(client)) {
            setEnabled(false);
            return;
        }

        ClientPlayerEntity player = client.player;
        if (!warned && !client.isInSingleplayer()) {
            warned = true;
            player.sendMessage(Text.literal("§e[NECROZDLC] Fly on multiplayer may be blocked by anticheat."), false);
        }

        if ("Creative".equals(mode.get())) {
            applyCreativeFly(player);
        } else {
            applyVelocityFly(client, player);
            if (antiKick.get() && !player.isCreative() && !player.isSpectator()) {
                long now = System.currentTimeMillis();
                if (lastAntiKickTime == 0L) lastAntiKickTime = now;
                if (now - lastAntiKickTime > 1000L
                        && !client.options.jumpKey.isPressed() && !client.options.sneakKey.isPressed()) {
                    Vec3d vel = player.getVelocity();
                    double y = vel.y <= -0.04D ? 0.04D : -0.04D;
                    player.setVelocity(vel.x, y, vel.z);
                    lastAntiKickTime = now;
                }
            }
        }
    }

    private void saveAbilities() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || abilitiesSaved) return;
        abilitiesOwner = client.player;
        var abilities = abilitiesOwner.getAbilities();
        savedAllowFlying = abilities.allowFlying;
        savedFlying = abilities.flying;
        savedFlySpeed = abilities.getFlySpeed();
        abilitiesSaved = true;
    }

    private void restoreAbilities() {
        if (!abilitiesSaved) return;
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity owner = abilitiesOwner;
        if (owner != null) {
            var abilities = owner.getAbilities();
            abilities.allowFlying = savedAllowFlying;
            abilities.flying = savedFlying;
            abilities.setFlySpeed(savedFlySpeed);
            if (client != null && client.player == owner && client.world != null) owner.sendAbilitiesUpdate();
        }
        abilitiesOwner = null;
        abilitiesSaved = false;
    }

    private void applyCreativeFly(ClientPlayerEntity player) {
        float flySpeed = (float) (0.05F * speed.get());
        var abilities = player.getAbilities();
        boolean changed = false;
        if (!abilities.allowFlying) { abilities.allowFlying = true; changed = true; }
        if (!abilities.flying) { abilities.flying = true; changed = true; }
        if (Math.abs(abilities.getFlySpeed() - flySpeed) > 1.0E-4F) {
            abilities.setFlySpeed(flySpeed);
            changed = true;
        }
        // Sending abilities every tick is noisy and can trip server-side checks.
        if (changed) player.sendAbilitiesUpdate();
    }

    private void applyVelocityFly(MinecraftClient client, ClientPlayerEntity player) {
        double base = 0.25D * speed.get();
        double y = 0.0D;
        if (client.options.jumpKey.isPressed()) y += verticalSpeed.get() * 0.4D;
        if (client.options.sneakKey.isPressed()) y -= verticalSpeed.get() * 0.4D;

        double forward = client.options.forwardKey.isPressed() ? 1.0 : (client.options.backKey.isPressed() ? -1.0 : 0.0);
        double strafe = (client.options.leftKey.isPressed() ? 1.0 : 0.0) - (client.options.rightKey.isPressed() ? 1.0 : 0.0);
        double mx = 0.0;
        double mz = 0.0;
        if (forward != 0.0 || strafe != 0.0) {
            double yaw = Math.toRadians(player.getYaw());
            mx = -Math.sin(yaw) * forward * base + Math.cos(yaw) * strafe * base;
            mz = Math.cos(yaw) * forward * base + Math.sin(yaw) * strafe * base;
        }
        velocityX += (mx - velocityX) * 0.35D;
        velocityY += (y - velocityY) * 0.35D;
        velocityZ += (mz - velocityZ) * 0.35D;
        player.setVelocity(velocityX, velocityY, velocityZ);
        player.fallDistance = 0.0F;
    }

    private boolean canUse(MinecraftClient client) {
        if (client == null || client.player == null) return false;
        return client != null && client.player != null && client.world != null;
    }
}
