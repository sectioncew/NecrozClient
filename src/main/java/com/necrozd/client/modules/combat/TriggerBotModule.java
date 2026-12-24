package com.necrozd.client.modules.combat;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.social.SocialManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;

/** Crosshair-only trigger with vanilla 1.9 attack cooldown and player safety filters. */
public final class TriggerBotModule extends Module {
    private final BooleanSetting onlyCriticals = add(new BooleanSetting(
            "only_criticals", "Only Criticals", "Только криты",
            "Attack only during a valid falling critical window.",
            "Атаковать только в допустимой фазе падения.", false));
    private final NumberSetting range = add(NumberSetting.ofDouble(
            "range", "Range", "Дистанция", "Maximum distance to the crosshair target.",
            "Максимальная дистанция до цели под прицелом.", 3.0, 1.0, 4.5, 0.1, "m"));
    private final BooleanSetting playersOnly = add(new BooleanSetting(
            "players_only", "Players Only", "Только игроки",
            "Ignore non-player living entities.", "Игнорировать существ, кроме игроков.", false));

    public TriggerBotModule() {
        super("trigger_bot", "TriggerBot", "Триггер-бот",
                "Attacks only the living entity currently under the crosshair.",
                "Атакует только живую цель, находящуюся под прицелом.",
                ModuleCategory.COMBAT, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || client.interactionManager == null || client.currentScreen != null
                || client.player.isUsingItem()) return;
        if (!(client.crosshairTarget instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof LivingEntity target)
                || target == client.player || !target.isAlive()
                || target.squaredDistanceTo(client.player) > range.get() * range.get()) return;
        if (playersOnly.get() && !(target instanceof PlayerEntity)) return;
        if (target instanceof PlayerEntity player) {
            String name = player.getGameProfile().getName();
            if (SocialManager.isFriend(name) || SocialManager.isStaff(name)
                    || AntiBotModule.isBot(player)) return;
            if (client.getNetworkHandler() != null
                    && client.getNetworkHandler().getPlayerListEntry(player.getUuid()) == null) return;
        }
        if (client.player.getAttackCooldownProgress(0.5F) < 0.92F) return;
        if (onlyCriticals.get() && (client.player.isOnGround()
                || client.player.fallDistance <= 0.08F || client.player.isTouchingWater()
                || client.player.isInLava() || client.player.isClimbing()
                || client.player.hasVehicle() || client.player.isGliding())) return;
        client.interactionManager.attackEntity(client.player, target);
        client.player.swingHand(Hand.MAIN_HAND);
    }

    @Override
    public void onWorldChange() {
        // No retained target or timer state.
    }
}
