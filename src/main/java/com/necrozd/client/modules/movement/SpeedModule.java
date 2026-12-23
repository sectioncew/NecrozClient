package com.necrozd.client.modules.movement;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.math.Vec3d;

public final class SpeedModule extends Module {

    private final ModeSetting mode = add(new ModeSetting(
            "mode", "Mode", "Режим",
            "Speed boost method.",
            "Метод ускорения движения.",
            0, "Vanilla", "BHop", "Strafe", "Low Hop"));

    private final NumberSetting speed = add(new NumberSetting(
            "speed", "Speed", "Скорость",
            "Speed multiplier.",
            "Множитель скорости.",
            1.5, 0.5, 5.0, 0.1, false, "x"));

    private final BooleanSetting autoJump = add(new BooleanSetting(
            "auto_jump", "Auto Jump", "Авто-прыжок",
            "Automatically jump for BHop/Low Hop modes.",
            "Автоматический прыжок в режимах BHop/Low Hop.", true));

    private final BooleanSetting inAir = add(new BooleanSetting(
            "in_air", "In Air", "В воздухе",
            "Apply speed boost while airborne.",
            "Применять ускорение в воздухе.", true));

    private final BooleanSetting inWater = add(new BooleanSetting(
            "in_water", "In Water", "В воде",
            "Apply speed boost while in water.",
            "Применять ускорение в воде.", false));

    private final BooleanSetting autoSprint = add(new BooleanSetting(
            "auto_sprint", "Auto Sprint", "Авто-бег",
            "Automatically enable sprinting while moving.",
            "Автоматически включать спринт при движении.", true));

    private final BooleanSetting onlyForward = add(new BooleanSetting(
            "only_forward", "Only Forward", "Только вперёд",
            "Apply speed only when moving forward.",
            "Применять ускорение только при движении вперёд.", false));

    private static final double MAX_HORIZONTAL_ACCELERATION = 0.035D;
    private int jumpTicks = 0;
    private boolean weAppliedSprint = false;
    private ClientPlayerEntity sprintOwner;

    public SpeedModule() {
        super("speed", "Speed", "Скорость",
                "Advanced movement speed boost.",
                "Продвинутое увеличение скорости движения.",
                ModuleCategory.MOVEMENT, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || client.currentScreen != null) return;

        ClientPlayerEntity player = client.player;
        if (player.isSpectator() || player.isRiding()) return;
        if (!inWater.get() && player.isTouchingWater()) return;
        if (player.isInLava()) return;
        if (!inAir.get() && !player.isOnGround()) return;
        if (onlyForward.get() && !client.options.forwardKey.isPressed()) return;

        if (autoSprint.get()) {
            boolean moving = isMovingInput();
            if (moving && !player.isSprinting() && !player.isSneaking() && !player.horizontalCollision) {
                player.setSprinting(true);
                sprintOwner = player;
                weAppliedSprint = true;
            }
        }

        String modeValue = mode.get();
        double speedValue = speed.get();

        switch (modeValue) {
            case "Vanilla" -> applyVanillaSpeed(player, speedValue);
            case "BHop" -> applyBHop(player, speedValue);
            case "Strafe" -> applyStrafe(player, speedValue, client);
            case "Low Hop" -> applyLowHop(player, speedValue);
            default -> applyVanillaSpeed(player, speedValue);
        }
    }

    private void applyVanillaSpeed(ClientPlayerEntity player, double speedValue) {
        Vec3d velocity = player.getVelocity();
        double horizontalSpeed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        double targetSpeed = 0.2873 * speedValue;

        if (player.hasStatusEffect(StatusEffects.SPEED)) {
            var effect = player.getStatusEffect(StatusEffects.SPEED);
            if (effect != null) {
                int amp = effect.getAmplifier() + 1;
                targetSpeed *= 1.0 + 0.2 * amp;
            }
        }

        if (horizontalSpeed < targetSpeed && horizontalSpeed > 0.001) {
            double nextSpeed = Math.min(targetSpeed, horizontalSpeed + MAX_HORIZONTAL_ACCELERATION);
            double scale = nextSpeed / horizontalSpeed;
            player.setVelocity(velocity.x * scale, velocity.y, velocity.z * scale);
        } else if (horizontalSpeed <= 0.001 && isMovingInput()) {
            MinecraftClient client = MinecraftClient.getInstance();
            double forward = client.options.forwardKey.isPressed() ? 1.0 : (client.options.backKey.isPressed() ? -1.0 : 0.0);
            double strafe = (client.options.leftKey.isPressed() ? 1.0 : 0.0) - (client.options.rightKey.isPressed() ? 1.0 : 0.0);
            if (forward != 0.0 || strafe != 0.0) {
                double inputLength = Math.sqrt(forward * forward + strafe * strafe);
                double stepSpeed = Math.min(targetSpeed, MAX_HORIZONTAL_ACCELERATION);
                double yaw = Math.toRadians(player.getYaw());
                double f = forward / inputLength, st = strafe / inputLength;
                double mx = -Math.sin(yaw) * f * stepSpeed + Math.cos(yaw) * st * stepSpeed;
                double mz = Math.cos(yaw) * f * stepSpeed + Math.sin(yaw) * st * stepSpeed;
                player.setVelocity(mx, velocity.y, mz);
            }
        }
    }

    private boolean isMovingInput() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.options.forwardKey.isPressed() || client.options.backKey.isPressed()
                || client.options.leftKey.isPressed() || client.options.rightKey.isPressed();
    }

    private void applyBHop(ClientPlayerEntity player, double speedValue) {
        if (player.isOnGround() && autoJump.get() && isMovingInput()) {
            jumpTicks++;
            if (jumpTicks >= 2) {
                player.jump();
                jumpTicks = 0;
            }
        } else if (!player.isOnGround()) {
            jumpTicks = 0;
        }
        applyVanillaSpeed(player, speedValue * 1.1);
    }

    private void applyStrafe(ClientPlayerEntity player, double speedValue, MinecraftClient client) {
        double forward = client.options.forwardKey.isPressed() ? 1.0 : (client.options.backKey.isPressed() ? -1.0 : 0.0);
        double strafe = (client.options.leftKey.isPressed() ? 1.0 : 0.0)
                - (client.options.rightKey.isPressed() ? 1.0 : 0.0);

        if (forward == 0 && strafe == 0) return;
        if (forward != 0) strafe *= 0.5;

        float yaw = player.getYaw();
        double radians = Math.toRadians(yaw);
        double spd = 0.2873 * speedValue;

        double mx = -Math.sin(radians) * forward * spd + Math.cos(radians) * strafe * spd;
        double mz = Math.cos(radians) * forward * spd + Math.sin(radians) * strafe * spd;

        Vec3d velocity = player.getVelocity();
        double smoothX = velocity.x + (mx - velocity.x) * 0.35D;
        double smoothZ = velocity.z + (mz - velocity.z) * 0.35D;
        player.setVelocity(smoothX, velocity.y, smoothZ);

        if (player.isOnGround() && autoJump.get()) {
            player.jump();
        }
    }

    private void applyLowHop(ClientPlayerEntity player, double speedValue) {
        if (player.isOnGround() && autoJump.get() && isMovingInput()) {
            player.jump();
            Vec3d vel = player.getVelocity();
            player.setVelocity(vel.x, 0.20, vel.z);
        }

        if (!player.isOnGround()) {
            Vec3d velocity = player.getVelocity();
            if (velocity.y > 0.1) {
                player.setVelocity(velocity.x, velocity.y * 0.75, velocity.z);
            }
        }

        applyVanillaSpeed(player, speedValue);
    }

    @Override
    public void onWorldChange() {
        jumpTicks = 0;
        releaseOwnedSprint();
    }

    @Override
    public void onDisable() {
        jumpTicks = 0;
        releaseOwnedSprint();
    }

    private void releaseOwnedSprint() {
        if (weAppliedSprint && sprintOwner != null && sprintOwner.isSprinting()) sprintOwner.setSprinting(false);
        sprintOwner = null;
        weAppliedSprint = false;
    }

    @Override
    public String getDisplayInfo() {
        return mode.get();
    }
}
