package com.necrozd.client.modules.player;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.RotationManager;
import com.necrozd.client.util.InventoryActionGuard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

/** Uses eligible splash buffs from the hotbar with silent, rate-limited downward rotation. */
public final class AutoPotionModule extends Module {
    private final BooleanSetting pauseMoving = add(new BooleanSetting(
            "pause_moving", "Pause While Moving", "Пауза при движении",
            "Wait until the player stops moving before using a potion.",
            "Ждать остановки игрока перед использованием зелья.", true));
    private final NumberSetting minDelay = add(NumberSetting.ofInt(
            "min_delay", "Minimum Delay", "Минимальная задержка",
            "Minimum ticks between potion throws.", "Минимум тиков между бросками зелий.", 24, 10, 80, " ticks"));
    private final NumberSetting maxDelay = add(NumberSetting.ofInt(
            "max_delay", "Maximum Delay", "Максимальная задержка",
            "Maximum ticks between potion throws.", "Максимум тиков между бросками зелий.", 34, 12, 100, " ticks"));
    private final NumberSetting healAt = add(NumberSetting.ofDouble(
            "heal_at", "Heal Below", "Лечить ниже",
            "Use instant-health splash potions below this health.", "Использовать лечение ниже этого уровня HP.",
            12.0D, 4.0D, 19.0D, 0.5D, " HP"));
    private int cooldown;
    private long randomState = 0xBB67AE8584CAA73BL;

    public AutoPotionModule() {
        super("auto_potion", "AutoPotion", "Авто-зелье",
                "Throws speed, strength, fire-resistance and emergency healing splash potions when needed.",
                "Бросает взрывные зелья скорости, силы, огнестойкости и лечения по необходимости.",
                ModuleCategory.PLAYER, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || client.interactionManager == null || client.currentScreen != null
                || client.player.isUsingItem() || client.player.isGliding()) return;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (pauseMoving.get() && client.player.getVelocity().horizontalLengthSquared() > 0.0025D) return;
        int slot = findEligiblePotion(client);
        if (slot < 0 || !InventoryActionGuard.tryAcquire(client)) return;

        int previousSlot = client.player.getInventory().selectedSlot;
        client.player.getInventory().selectedSlot = slot;
        RotationManager.request(client.player.getYaw(), 82.0F, 6.0F, true, "Smooth");
        try {
            client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
        } finally {
            client.player.getInventory().selectedSlot = previousSlot;
            RotationManager.clearTarget();
        }

        int min = minDelay.getInt();
        int max = Math.max(min, maxDelay.getInt());
        randomState ^= randomState << 13;
        randomState ^= randomState >>> 7;
        randomState ^= randomState << 17;
        cooldown = min + (int) Long.remainderUnsigned(randomState, max - min + 1);
    }

    private int findEligiblePotion(MinecraftClient client) {
        for (int slot = 0; slot < 9; slot++) {
            var stack = client.player.getInventory().getStack(slot);
            if (!stack.isOf(Items.SPLASH_POTION)) continue;
            PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
            if (contents == null) continue;
            for (StatusEffectInstance effect : contents.getEffects()) {
                var type = effect.getEffectType();
                if (type.equals(StatusEffects.SPEED) && !client.player.hasStatusEffect(StatusEffects.SPEED)) return slot;
                if (type.equals(StatusEffects.STRENGTH) && !client.player.hasStatusEffect(StatusEffects.STRENGTH)) return slot;
                if (type.equals(StatusEffects.FIRE_RESISTANCE)
                        && !client.player.hasStatusEffect(StatusEffects.FIRE_RESISTANCE)) return slot;
                if (type.equals(StatusEffects.INSTANT_HEALTH)
                        && client.player.getHealth() <= healAt.get()) return slot;
            }
        }
        return -1;
    }

    @Override
    public void onDisable() {
        cooldown = 0;
        RotationManager.clearTarget();
    }

    @Override
    public void onWorldChange() {
        cooldown = 0;
        RotationManager.clearTarget();
    }
}
