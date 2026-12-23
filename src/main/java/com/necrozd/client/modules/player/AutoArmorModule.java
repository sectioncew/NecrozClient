package com.necrozd.client.modules.player;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.InventoryActionGuard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

import java.util.concurrent.ThreadLocalRandom;

/** Automatically equips better armor found in the player's inventory. */
public final class AutoArmorModule extends Module {

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final int[] SCREEN_ARMOR_SLOTS = {5, 6, 7, 8};

    private final NumberSetting minDelay = add(NumberSetting.ofInt(
            "min_delay", "Minimum Delay", "Минимальная задержка",
            "Minimum randomized delay between armor swaps.", "Минимальная случайная задержка между сменами брони.", 120, 50, 500, " ms"));
    private final NumberSetting maxDelay = add(NumberSetting.ofInt(
            "max_delay", "Maximum Delay", "Максимальная задержка",
            "Maximum randomized delay between armor swaps.", "Максимальная случайная задержка между сменами брони.", 220, 50, 1000, " ms"));
    private int nextActionAge = Integer.MIN_VALUE;
    private final BooleanSetting pauseWhileMoving = add(new BooleanSetting(
            "pause_moving", "Pause while moving", "Пауза при движении",
            "Do not equip armor while moving or sprinting.",
            "Не надевать броню во время движения или спринта.", true));
    private final BooleanSetting pauseInCombat = add(new BooleanSetting(
            "pause_combat", "Pause in combat", "Пауза в бою",
            "Pause while another player is within 8 blocks.",
            "Приостанавливать работу, если другой игрок ближе 8 блоков.", true));

    private int lastActionTick = Integer.MIN_VALUE;
    // Reused scratch storage: armorScore runs in the client tick hot path.
    private final double[] armorValues = new double[2];

    public AutoArmorModule() {
        super("auto_armor", "Auto Armor", "Авто-броня",
                "Equips the best available armor with configurable pacing and safety checks.",
                "Надевает лучшую доступную броню с настраиваемой задержкой и проверками безопасности.",
                ModuleCategory.PLAYER, false);
    }

    @Override
    public void onEnable() {
        lastActionTick = Integer.MIN_VALUE;
        nextActionAge = Integer.MIN_VALUE;
    }

    @Override
    public void onDisable() {
        lastActionTick = Integer.MIN_VALUE;
        nextActionAge = Integer.MIN_VALUE;
    }

    @Override
    public void onWorldChange() {
        lastActionTick = Integer.MIN_VALUE;
        nextActionAge = Integer.MIN_VALUE;
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || client.interactionManager == null
                || client.currentScreen != null
                || !(client.player.currentScreenHandler instanceof PlayerScreenHandler handler)) {
            return;
        }

        PlayerEntity player = client.player;
        if (pauseWhileMoving.get() && (player.isSprinting()
                || player.getVelocity().horizontalLengthSquared() > 0.0025D)) return;
        if (pauseInCombat.get() && hasNearbyPlayer(client, player)) return;
        if (nextActionAge != Integer.MIN_VALUE && player.age < nextActionAge) return;

        for (int i = 0; i < ARMOR_SLOTS.length; i++) {
            EquipmentSlot equipmentSlot = ARMOR_SLOTS[i];
            ItemStack equipped = player.getEquippedStack(equipmentSlot);
            int sourceSlot = findBestUpgrade(handler, equipmentSlot, equipped);
            if (sourceSlot < 0) continue;
            if (!InventoryActionGuard.tryAcquire(client)) return;

            if (equipped.isEmpty()) {
                client.interactionManager.clickSlot(handler.syncId, sourceSlot, 0,
                        SlotActionType.QUICK_MOVE, player);
            } else {
                // Move the old armor back into the inventory slot occupied by the upgrade.
                client.interactionManager.clickSlot(handler.syncId, sourceSlot, 0,
                        SlotActionType.PICKUP, player);
                client.interactionManager.clickSlot(handler.syncId, SCREEN_ARMOR_SLOTS[i], 0,
                        SlotActionType.PICKUP, player);
                client.interactionManager.clickSlot(handler.syncId, sourceSlot, 0,
                        SlotActionType.PICKUP, player);
            }
            lastActionTick = player.age;
            int low = Math.min(minDelay.getInt(), maxDelay.getInt());
            int high = Math.max(minDelay.getInt(), maxDelay.getInt());
            int delayMs = ThreadLocalRandom.current().nextInt(low, high + 1);
            nextActionAge = player.age + Math.max(1, (int) Math.ceil(delayMs / 50.0D));
            return;
        }
    }

    private int findBestUpgrade(PlayerScreenHandler handler, EquipmentSlot target, ItemStack equipped) {
        double currentScore = equipped.isEmpty() ? 0.0D : armorScore(equipped, target);
        double bestScore = currentScore;
        int bestSlot = -1;

        // PlayerScreenHandler inventory slots are 9..44; 45 is the offhand.
        for (int slotId = 9; slotId < Math.min(45, handler.slots.size()); slotId++) {
            Slot slot = handler.slots.get(slotId);
            ItemStack candidate = slot.getStack();
            if (candidate.isEmpty()) continue;
            var equippable = candidate.get(DataComponentTypes.EQUIPPABLE);
            if (equippable == null || equippable.slot() != target) continue;

            double score = armorScore(candidate, target);
            if (score > bestScore + 0.001D) {
                bestScore = score;
                bestSlot = slotId;
            }
        }
        return bestSlot;
    }

    private double armorScore(ItemStack stack, EquipmentSlot slot) {
        double[] values = armorValues;
        values[0] = 0.0D;
        values[1] = 0.0D;
        stack.applyAttributeModifiers(slot, (attribute, modifier) -> {
            if (attribute.equals(EntityAttributes.ARMOR)) {
                values[0] += modifier.value();
            } else if (attribute.equals(EntityAttributes.ARMOR_TOUGHNESS)) {
                values[1] += modifier.value();
            }
        });
        double durability = stack.isDamageable()
                ? 1.0D - (double) stack.getDamage() / Math.max(1, stack.getMaxDamage()) : 1.0D;
        return values[0] + values[1] * 0.25D + (stack.hasEnchantments() ? 0.2D : 0.0D)
                + durability * 0.01D;
    }

    private boolean hasNearbyPlayer(MinecraftClient client, PlayerEntity player) {
        if (client.world == null) return false;
        for (PlayerEntity other : client.world.getPlayers()) {
            if (other != player && !other.isSpectator()
                    && player.squaredDistanceTo(other) <= 64.0D) return true;
        }
        return false;
    }
}
