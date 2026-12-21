package com.necrozd.client.modules.combat;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.TargetTracker;
import com.necrozd.client.util.RotationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.TridentItem;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.concurrent.ThreadLocalRandom;

public final class AimAssistModule extends Module {

    private final NumberSetting range = add(NumberSetting.ofDouble(
            "range", "Range", "Дистанция", "Maximum distance to target.",
            "Максимальная дистанция до цели.", 4.5, 1.0, 6.0, 0.1, "m"));
    private final NumberSetting fov = add(NumberSetting.ofDouble(
            "fov", "FOV", "Угол обзора", "Maximum angle from the crosshair.",
            "Максимальный угол от прицела.", 60.0, 10.0, 180.0, 5.0, "°"));
    private final NumberSetting speedX = add(NumberSetting.ofDouble(
            "speed_x", "Speed X", "Скорость X", "Maximum horizontal rotation step per tick.",
            "Максимальный шаг горизонтального поворота за тик.", 4.0, 0.5, 20.0, 0.5, "°"));
    private final NumberSetting speedY = add(NumberSetting.ofDouble(
            "speed_y", "Speed Y", "Скорость Y", "Maximum vertical rotation step per tick.",
            "Максимальный шаг вертикального поворота за тик.", 2.5, 0.5, 15.0, 0.5, "°"));
    private final NumberSetting heightOffset = add(NumberSetting.ofDouble(
            "height_offset", "Height Offset", "Смещение по высоте",
            "Vertical offset from the hitbox center.", "Смещение точки наведения от центра хитбокса.",
            0.0, -1.0, 1.0, 0.05, "m"));
    private final BooleanSetting players = add(new BooleanSetting(
            "players", "Target Players", "Игроки", "Include players as targets.",
            "Включать игроков в список целей.", true));
    private final BooleanSetting invisibles = add(new BooleanSetting(
            "invisibles", "Invisibles", "Невидимые", "Include invisible players.",
            "Включать невидимых игроков.", true));
    private final ModeSetting movementFix = add(new ModeSetting(
            "movement_fix", "Movement Fix", "Коррекция движения", "Preserve world movement during silent rotations.",
            "Сохранять направление движения при тихой ротации.", 0, "Silent", "Focused", "Off"));
    private final BooleanSetting monsters = add(new BooleanSetting(
            "monsters", "Target Monsters", "Монстры", "Include hostile mobs as targets.",
            "Включать враждебных мобов в список целей.", true));
    private final BooleanSetting animals = add(new BooleanSetting(
            "animals", "Target Animals", "Животные", "Include passive mobs as targets.",
            "Включать мирных мобов в список целей.", false));
    private final BooleanSetting visibility = add(new BooleanSetting(
            "visibility", "Require Line of Sight", "Требовать видимость",
            "Only aim at targets a block raycast can reach.", "Наводиться только на цели без блока на пути.", true));
    private final BooleanSetting randomness = add(new BooleanSetting(
            "randomness", "Small Rotation Variation", "Небольшой разброс",
            "Apply a small variation to rotation speed.", "Немного варьировать скорость поворота.", true));
    private final BooleanSetting requireClick = add(new BooleanSetting(
            "require_click", "Require Attack Key", "Только при атаке",
            "Aim only while the attack key is held.", "Наводиться только при зажатой клавише атаки.", false));
    private final BooleanSetting onlyWeapon = add(new BooleanSetting(
            "only_weapon", "Only With Weapon", "Только с оружием",
            "Aim only while holding a sword, axe or trident.", "Наводиться только с мечом, топором или трезубцем.", false));

    public AimAssistModule() {
        super("aim_assist", "Smooth Aim", "Плавный аим",
                "Smoothly turns the camera toward the nearest valid target.",
                "Плавно доводит камеру до ближайшей подходящей цели.",
                ModuleCategory.COMBAT, false);
    }

    @Override
    public void onDisable() {
        TargetTracker.clearAim();
        RotationManager.clearTarget();
    }

    @Override
    public void onWorldChange() {
        TargetTracker.clearAim();
        RotationManager.clearTarget();
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || client.currentScreen != null
                || (requireClick.get() && !client.options.attackKey.isPressed())
                || (onlyWeapon.get() && !isHoldingWeapon(client.player))) {
            TargetTracker.clearAim();
            RotationManager.clearTarget();
            return;
        }

        RotationManager.setMovementFixMode(movementFix.get());
        Entity target = findBestTarget(client);
        if (target == null) {
            TargetTracker.clearAim();
            return;
        }
        TargetTracker.setAim(target);

        Vec3d eyePos = client.player.getEyePos();
        Vec3d aimPoint = aimPoint(target);
        double dx = aimPoint.x - eyePos.x;
        double dy = aimPoint.y - eyePos.y;
        double dz = aimPoint.z - eyePos.z;
        double horizontalDist = Math.sqrt(dx * dx + dz * dz);
        float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
        float targetPitch = (float) -Math.toDegrees(Math.atan2(dy, horizontalDist));

        float yawLimit = (float) speedX.get();
        float pitchLimit = (float) speedY.get();
        if (randomness.get()) {
            yawLimit *= ThreadLocalRandom.current().nextFloat(0.85F, 1.15F);
            pitchLimit *= ThreadLocalRandom.current().nextFloat(0.85F, 1.15F);
        }
        if (lookingInside(client, target)) {
            yawLimit *= 0.35F;
            pitchLimit *= 0.35F;
        }
        float currentYaw = RotationManager.serverYawOr(client.player.getYaw());
        float currentPitch = RotationManager.serverPitchOr(client.player.getPitch());
        float yawDiff = MathHelper.wrapDegrees(targetYaw - currentYaw);
        float pitchDiff = MathHelper.wrapDegrees(targetPitch - currentPitch);
        float nextYaw = currentYaw + MathHelper.clamp(yawDiff * 0.35F, -yawLimit, yawLimit);
        float nextPitch = MathHelper.clamp(currentPitch
                + MathHelper.clamp(pitchDiff * 0.35F, -pitchLimit, pitchLimit), -90.0F, 90.0F);
        RotationManager.request(nextYaw, nextPitch, Math.max(yawLimit, pitchLimit), true, "Smooth");
    }

    private Entity findBestTarget(MinecraftClient client) {
        Entity best = null;
        double bestScore = Double.MAX_VALUE;
        Vec3d eyePos = client.player.getEyePos();
        for (Entity entity : client.world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || entity == client.player || !living.isAlive()) continue;
            if (NoFriendDamageModule.isProtected(entity) || AntiBotModule.isBot(entity)) continue;
            if (entity instanceof PlayerEntity player && player.isInvisible() && !invisibles.get()) continue;
            if (client.player.distanceTo(entity) > range.get() || !isValidTarget(entity)) continue;
            if (visibility.get() && !canSee(client, entity)) continue;
            Vec3d point = aimPoint(entity);
            double dx = point.x - eyePos.x;
            double dy = point.y - eyePos.y;
            double dz = point.z - eyePos.z;
            double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
            float targetYaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
            float targetPitch = (float) -Math.toDegrees(Math.atan2(dy, horizontalDistance));
            double yawDiff = MathHelper.wrapDegrees(targetYaw - client.player.getYaw());
            double pitchDiff = MathHelper.wrapDegrees(targetPitch - client.player.getPitch());
            double angularDistance = Math.hypot(yawDiff, pitchDiff);
            if (angularDistance > fov.get()) continue;
            double score = client.player.distanceTo(entity) + angularDistance * 0.1D;
            if (score < bestScore) {
                bestScore = score;
                best = entity;
            }
        }
        return best;
    }

    private Vec3d aimPoint(Entity entity) {
        Vec3d center = entity.getBoundingBox().getCenter();
        return new Vec3d(center.x, center.y + heightOffset.get(), center.z);
    }

    private boolean lookingInside(MinecraftClient client, Entity target) {
        Vec3d eye = client.player.getEyePos();
        Box box = target.getBoundingBox();
        if (box.contains(eye)) return true;
        Vec3d end = eye.add(client.player.getRotationVec(1.0F).multiply(Math.max(range.get(), 0.5D)));
        return box.raycast(eye, end).isPresent();
    }

    private boolean canSee(MinecraftClient client, Entity target) {
        BlockHitResult hit = client.world.raycast(new RaycastContext(
                client.player.getEyePos(), target.getBoundingBox().getCenter(),
                RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,
                client.player));
        return hit.getType() == HitResult.Type.MISS;
    }

    private boolean isValidTarget(Entity entity) {
        if (entity instanceof PlayerEntity) return players.get();
        if (entity instanceof HostileEntity) return monsters.get();
        if (entity instanceof PassiveEntity) return animals.get();
        return false;
    }

    private boolean isHoldingWeapon(PlayerEntity player) {
        var item = player.getMainHandStack().getItem();
        return item instanceof SwordItem || item instanceof AxeItem || item instanceof TridentItem;
    }
}
