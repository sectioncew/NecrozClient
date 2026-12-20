package com.necrozd.client.modules.combat;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.TargetTracker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.TridentItem;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.concurrent.ThreadLocalRandom;

public final class TriggerBotModule extends Module {

    private final NumberSetting range = add(NumberSetting.ofDouble(
            "range", "Range", "Дистанция",
            "Maximum attack distance.", "Максимальная дистанция атаки.",
            4.0, 1.0, 6.0, 0.1, "m"));
    private final NumberSetting cooldownThreshold = add(NumberSetting.ofDouble(
            "cooldown_threshold", "Cooldown", "Кулдаун",
            "Attack when the weapon cooldown reaches this fraction.",
            "Атаковать, когда шкала перезарядки достигает этой доли.",
            0.9, 0.1, 1.0, 0.05, ""));
    private final NumberSetting delayMin = add(NumberSetting.ofInt(
            "delay_min", "Delay Min", "Задержка от",
            "Minimum randomized delay between attacks.", "Минимальная случайная задержка между атаками.",
            40, 0, 500, " ms"));
    private final NumberSetting delayMax = add(NumberSetting.ofInt(
            "delay_max", "Delay Max", "Задержка до",
            "Maximum randomized delay between attacks.", "Максимальная случайная задержка между атаками.",
            140, 0, 500, " ms"));
    private final BooleanSetting players = add(new BooleanSetting(
            "players", "Attack Players", "Игроки",
            "Attack players.", "Атаковать игроков.", true));
    private final BooleanSetting monsters = add(new BooleanSetting(
            "monsters", "Attack Monsters", "Монстры",
            "Attack hostile mobs.", "Атаковать враждебных мобов.", true));
    private final BooleanSetting animals = add(new BooleanSetting(
            "animals", "Attack Animals", "Животные",
            "Attack passive mobs.", "Атаковать мирных мобов.", false));
    private final BooleanSetting visibility = add(new BooleanSetting(
            "visibility", "Require Line of Sight", "Требовать видимость",
            "Attack only when a block raycast reaches the target.",
            "Атаковать только если луч не упирается в блок.", true));
    private final BooleanSetting onlyWeapon = add(new BooleanSetting(
            "only_weapon", "Only Weapon", "Только с оружием",
            "Attack only when holding a sword, axe or trident.", "Атаковать только с мечом, топором или трезубцем.", true));
    private final BooleanSetting criticalsOnly = add(new BooleanSetting(
            "criticals_only", "Criticals Only", "Только критические удары",
            "Attack only while falling in conditions that allow a critical hit.",
            "Атаковать только при падении в условиях критического удара.", false));
    private final BooleanSetting handleShields = add(new BooleanSetting(
            "handle_shields", "Shield Check", "Проверка щита",
            "Do not attack a blocking target unless holding an axe.",
            "Не атаковать блокирующую цель без топора в руке.", true));

    private long nextAttackAtMillis;

    public TriggerBotModule() {
        super("trigger_bot", "Auto Trigger", "Автотриггер",
                "Attacks a valid crosshair target after cooldown and a randomized delay.",
                "Атакует цель под прицелом после кулдауна и случайной задержки.",
                ModuleCategory.COMBAT, false);
    }

    @Override
    public void onDisable() {
        resetState();
    }

    @Override
    public void onWorldChange() {
        resetState();
    }

    private void resetState() {
        nextAttackAtMillis = 0L;
        TargetTracker.clearTrigger();
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || client.interactionManager == null || client.currentScreen != null) {
            TargetTracker.clearTrigger();
            return;
        }
        if (!(client.crosshairTarget instanceof EntityHitResult hit)) {
            TargetTracker.clearTrigger();
            return;
        }
        Entity target = hit.getEntity();
        if (!(target instanceof LivingEntity living) || !living.isAlive()
                || NoFriendDamageModule.isProtected(target) || AntiBotModule.isBot(target)
                || (onlyWeapon.get() && !isHoldingWeapon(client.player))
                || (target instanceof PlayerEntity player && handleShields.get()
                    && player.isBlocking() && !isHoldingAxe(client.player))
                || client.player.distanceTo(target) > range.get()
                || !isValidTarget(target)
                || (visibility.get() && !canSee(client, target))) {
            TargetTracker.clearTrigger();
            return;
        }

        TargetTracker.setTrigger(target);
        if (criticalsOnly.get() && !canCritical(client.player)) return;
        if (client.player.getAttackCooldownProgress(0.5F) < (float) cooldownThreshold.get()) return;
        long now = System.currentTimeMillis();
        if (now < nextAttackAtMillis) return;

        client.interactionManager.attackEntity(client.player, target);
        client.player.swingHand(Hand.MAIN_HAND);
        nextAttackAtMillis = now + randomizedDelay();
    }

    private long randomizedDelay() {
        long min = delayMin.getInt();
        long max = delayMax.getInt();
        if (min > max) {
            long swap = min;
            min = max;
            max = swap;
        }
        if (min == max) return min;
        return ThreadLocalRandom.current().nextLong(min, max + 1L);
    }

    private boolean canSee(MinecraftClient client, Entity target) {
        Vec3d eye = client.player.getEyePos();
        BlockHitResult hit = client.world.raycast(new RaycastContext(
                eye, target.getBoundingBox().getCenter(),
                RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,
                client.player));
        return hit.getType() == HitResult.Type.MISS;
    }

    private boolean canCritical(PlayerEntity player) {
        return !player.isOnGround() && player.fallDistance > 0.0F
                && !player.isTouchingWater() && !player.isInLava()
                && !player.isClimbing() && !player.hasVehicle()
                && !player.isGliding();
    }

    private boolean isHoldingWeapon(PlayerEntity player) {
        var item = player.getMainHandStack().getItem();
        return item instanceof SwordItem || item instanceof AxeItem || item instanceof TridentItem;
    }

    private boolean isHoldingAxe(PlayerEntity player) {
        return player.getMainHandStack().getItem() instanceof AxeItem;
    }

    private boolean isValidTarget(Entity entity) {
        if (entity instanceof PlayerEntity) return players.get();
        if (entity instanceof HostileEntity) return monsters.get();
        if (entity instanceof PassiveEntity) return animals.get();
        return false;
    }
}
