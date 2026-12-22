package com.necrozd.client.modules.player;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Client-only detached camera. The real player never receives local position changes. */
public final class FreecamModule extends Module {
    private static volatile boolean active;
    private double movementX, movementY, movementZ;

    public static boolean isActive() { return active; }
    private final NumberSetting speed = add(NumberSetting.ofDouble(
            "speed", "Speed", "Скорость",
            "Detached camera speed in blocks per tick.",
            "Скорость отделённой камеры в блоках за тик.",
            0.5, 0.1, 5.0, 0.1, "b/t"));

    private OtherClientPlayerEntity camera;
    private PlayerEntity owner;

    public FreecamModule() {
        super("freecam", "Freecam", "Фрикамера",
                "Detaches the local camera without sending player movement packets.",
                "Отделяет локальную камеру без отправки пакетов перемещения игрока.",
                ModuleCategory.PLAYER, false);
    }

    @Override
    public void onEnable() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) {
            setEnabled(false);
            return;
        }
        owner = client.player;
        active = true;
        camera = new OtherClientPlayerEntity(client.world, owner.getGameProfile());
        camera.copyPositionAndRotation(owner);
        camera.setInvisible(true);
        client.setCameraEntity(camera);
    }

    @Override
    public void onDisable() {
        active = false;
        restoreCamera();
    }

    @Override
    public void onShutdown() {
        active = false;
        restoreCamera();
    }

    @Override
    public void onWorldChange() {
        active = false;
        restoreCamera();
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || camera == null || owner != client.player) {
            setEnabled(false);
            return;
        }
        if (client.getCameraEntity() != camera) client.setCameraEntity(camera);

        double yaw = Math.toRadians(camera.getYaw());
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        double rightX = -forwardZ, rightZ = forwardX;
        double targetX = 0.0D, targetY = 0.0D, targetZ = 0.0D;
        if (client.options.forwardKey.isPressed()) { targetX += forwardX; targetZ += forwardZ; }
        if (client.options.backKey.isPressed()) { targetX -= forwardX; targetZ -= forwardZ; }
        if (client.options.rightKey.isPressed()) { targetX += rightX; targetZ += rightZ; }
        if (client.options.leftKey.isPressed()) { targetX -= rightX; targetZ -= rightZ; }
        if (client.options.jumpKey.isPressed()) targetY += 1.0D;
        if (client.options.sneakKey.isPressed()) targetY -= 1.0D;
        double length = Math.sqrt(targetX * targetX + targetY * targetY + targetZ * targetZ);
        if (length > 1.0E-6D) {
            double velocity = speed.get() / length;
            targetX *= velocity; targetY *= velocity; targetZ *= velocity;
        }
        movementX += (targetX - movementX) * 0.35D;
        movementY += (targetY - movementY) * 0.35D;
        movementZ += (targetZ - movementZ) * 0.35D;
        camera.setPosition(camera.getX() + movementX, camera.getY() + movementY, camera.getZ() + movementZ);
        camera.setYaw(owner.getYaw());
        camera.setPitch(owner.getPitch());
    }

    private void restoreCamera() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) client.setCameraEntity(client.player);
        camera = null;
        owner = null;
        movementX = movementY = movementZ = 0.0D;
    }
}
