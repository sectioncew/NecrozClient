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
        camera = new OtherClientPlayerEntity(client.world, owner.getGameProfile());
        camera.copyPositionAndRotation(owner);
        camera.setNoClip(true);
        camera.setInvisible(true);
        client.setCameraEntity(camera);
    }

    @Override
    public void onDisable() {
        restoreCamera();
    }

    @Override
    public void onShutdown() {
        restoreCamera();
    }

    @Override
    public void onWorldChange() {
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

        double velocity = speed.get();
        Vec3d forward = camera.getRotationVec(1.0F);
        Vec3d horizontalForward = new Vec3d(forward.x, 0.0D, forward.z);
        if (horizontalForward.lengthSquared() > 1.0E-6D) horizontalForward = horizontalForward.normalize();
        Vec3d right = new Vec3d(-horizontalForward.z, 0.0D, horizontalForward.x);
        Vec3d movement = Vec3d.ZERO;
        if (client.options.forwardKey.isPressed()) movement = movement.add(horizontalForward);
        if (client.options.backKey.isPressed()) movement = movement.subtract(horizontalForward);
        if (client.options.rightKey.isPressed()) movement = movement.add(right);
        if (client.options.leftKey.isPressed()) movement = movement.subtract(right);
        if (client.options.jumpKey.isPressed()) movement = movement.add(0.0D, 1.0D, 0.0D);
        if (client.options.sneakKey.isPressed()) movement = movement.subtract(0.0D, 1.0D, 0.0D);
        if (movement.lengthSquared() > 1.0E-6D) {
            camera.setPosition(camera.getPos().add(movement.normalize().multiply(velocity)));
        }
        camera.setYaw(owner.getYaw());
        camera.setPitch(owner.getPitch());
    }

    private void restoreCamera() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) client.setCameraEntity(client.player);
        camera = null;
        owner = null;
    }
}
