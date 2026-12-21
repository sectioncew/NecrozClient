package com.necrozd.client.modules.combat;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;

/** Orbit movement around the current crosshair entity, with edge and collision guards. */
public final class TargetStrafeModule extends Module {
    private final NumberSetting speed = add(NumberSetting.ofDouble("speed", "Speed", "Скорость", "Orbit speed.", "Скорость движения по кругу.", 0.22, 0.05, 0.45, 0.01, ""));
    private final NumberSetting radius = add(NumberSetting.ofDouble("radius", "Radius", "Радиус", "Preferred distance to target.", "Предпочтительная дистанция до цели.", 2.2, 1.0, 4.0, 0.1, "m"));
    private final BooleanSetting avoidEdges = add(new BooleanSetting("avoid_edges", "Avoid Edges", "Избегать обрывов", "Stop strafing when the next step has no floor.", "Останавливать движение при отсутствии блока под следующим шагом.", true));
    private int direction = 1;
    public TargetStrafeModule() {
        super("target_strafe", "TargetStrafe", "TargetStrafe", "Circles around a visible combat target.", "Движение по кругу вокруг видимой цели.", ModuleCategory.MOVEMENT, false);
    }
    @Override public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || client.currentScreen != null
                || !(client.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity target) || target == client.player || !target.isAlive()) return;
        double distance = client.player.distanceTo(target);
        if (distance > 6.0 || distance < 0.2) return;
        float yaw = (float) Math.atan2(target.getZ() - client.player.getZ(), target.getX() - client.player.getX());
        double radial = distance - radius.get();
        double tangent = speed.get();
        double vx = -Math.sin(yaw) * radial * 0.08 + Math.cos(yaw) * tangent * direction;
        double vz = Math.cos(yaw) * radial * 0.08 + Math.sin(yaw) * tangent * direction;
        if (avoidEdges.get()) {
            var next = client.player.getBlockPos().add((int)Math.signum(vx), -1, (int)Math.signum(vz));
            if (client.world.getBlockState(next).isAir()) { direction = -direction; return; }
        }
        if (client.player.horizontalCollision) direction = -direction;
        client.player.setVelocity(vx, client.player.getVelocity().y, vz);
    }
}
