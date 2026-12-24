package com.necrozd.client.modules.movement;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.social.SocialManager;
import com.necrozd.client.util.RotationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Predictive camera steering and distance-gated rocket use while gliding. */
public final class ElytraTargetModule extends Module {
    private final NumberSetting range = add(NumberSetting.ofDouble(
            "range", "Range", "Дистанция", "Maximum distance to the target.",
            "Максимальная дистанция до цели.", 32.0, 8.0, 64.0, 1.0, "m"));
    private final NumberSetting lead = add(NumberSetting.ofDouble(
            "lead", "Prediction", "Упреждение", "Velocity prediction horizon.",
            "Горизонт предсказания скорости цели.", 8.0, 0.0, 20.0, 1.0, " ticks"));
    private final NumberSetting rocketDistance = add(NumberSetting.ofDouble(
            "rocket_distance", "Firework Distance", "Дистанция фейерверка",
            "Use a rocket only when target distance exceeds this value.",
            "Использовать фейерверк, если цель дальше указанного расстояния.", 18.0, 4.0, 48.0, 1.0, "m"));
    private final BooleanSetting useFireworks = add(new BooleanSetting(
            "fireworks", "Auto Firework", "Авто-фейерверк",
            "Use an existing hotbar rocket when the distance gate is met.",
            "Использовать имеющийся фейерверк при достижении дистанции.", true));
    private PlayerEntity target;
    private int rocketCooldown;

    public ElytraTargetModule() {
        super("elytra_target", "Elytra Target", "Цель на элитрах",
                "Smoothly predicts and follows a visible player while gliding.",
                "Плавно преследует видимого игрока на элитрах с упреждением.",
                ModuleCategory.MOVEMENT, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || client.interactionManager == null || client.currentScreen != null
                || !client.player.isGliding()) {
            reset();
            return;
        }
        if (rocketCooldown > 0) rocketCooldown--;
        target = findTarget(client);
        if (target == null) { RotationManager.clearTarget(); return; }
        Vec3d predicted = target.getPos().add(target.getVelocity().multiply(lead.get()));
        Vec3d delta = predicted.subtract(client.player.getEyePos());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0D);
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));
        RotationManager.request(yaw, MathHelper.clamp(pitch, -80.0F, 80.0F),
                14.0F, false, "Smooth", 25);
        double distance = client.player.distanceTo(target);
        if (useFireworks.get() && distance >= rocketDistance.get() && rocketCooldown == 0) {
            useRocket(client);
        }
    }

    private PlayerEntity findTarget(MinecraftClient client) {
        PlayerEntity best = null;
        double bestDistance = range.get() * range.get();
        for (Entity entity : client.world.getEntities()) {
            if (!(entity instanceof PlayerEntity player) || player == client.player
                    || !player.isAlive() || player.isSpectator()
                    || SocialManager.isFriend(player.getGameProfile().getName())) continue;
            double distance = player.squaredDistanceTo(client.player);
            if (distance > bestDistance) continue;
            if (!client.player.canSee(player)) continue;
            best = player;
            bestDistance = distance;
        }
        return best;
    }

    private void useRocket(MinecraftClient client) {
        int slot = -1;
        for (int i = 0; i < 9; i++) {
            if (client.player.getInventory().getStack(i).isOf(Items.FIREWORK_ROCKET)) { slot = i; break; }
        }
        if (slot < 0) return;
        int previous = client.player.getInventory().selectedSlot;
        if (slot != previous) {
            client.player.getInventory().selectedSlot = slot;
            client.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slot));
        }
        client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
        if (slot != previous) {
            client.player.getInventory().selectedSlot = previous;
            client.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(previous));
        }
        rocketCooldown = 12;
    }

    private void reset() {
        target = null;
        rocketCooldown = 0;
        RotationManager.clearTarget();
    }
    @Override public void onDisable() { reset(); }
    @Override public void onWorldChange() { reset(); }
}
