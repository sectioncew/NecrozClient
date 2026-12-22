package com.necrozd.client.modules.player;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.InventoryActionGuard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Automatically shifts-clicks items out of an open container.
 *
 * LIMITATIONS:
 * - Works with generic containers (chests, barrels, shulkers).
 * - Container transfers are handled by the client interaction manager.
 */
public final class ChestStealerModule extends Module {

    private final BooleanSetting onlyValuables = add(new BooleanSetting(
            "valuables", "Only valuables", "Только ценное",
            "Only take diamonds, netherite, emeralds, gold and enchanted items.",
            "Брать только алмазы, незерит, изумруды, золото и зачарованные предметы.",
            false));
    private final NumberSetting minDelay = add(NumberSetting.ofInt(
            "min_delay", "Minimum Delay", "Минимальная задержка",
            "Minimum randomized delay between transfers.", "Минимальная случайная задержка между переносами.", 100, 50, 500, " ms"));
    private final NumberSetting maxDelay = add(NumberSetting.ofInt(
            "max_delay", "Maximum Delay", "Максимальная задержка",
            "Maximum randomized delay between transfers.", "Максимальная случайная задержка между переносами.", 180, 50, 1000, " ms"));
    private final BooleanSetting pauseMoving = add(new BooleanSetting(
            "pause_moving", "Pause While Moving", "Пауза при движении",
            "Do not transfer items while moving.", "Не перемещать предметы во время движения.", true));
    private int nextClickAge = Integer.MIN_VALUE;

    private int lastClickTick = Integer.MIN_VALUE;

    public ChestStealerModule() {
        super("chest_stealer", "Chest Stealer", "Кража из сундуков",
                "Automatically takes items from open containers.",
                "Автоматически забирает предметы из открытых контейнеров.",
                ModuleCategory.PLAYER, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || client.interactionManager == null) {
            return;
        }
        ClientPlayerEntity player = client.player;
        if (pauseMoving.get() && player.getVelocity().horizontalLengthSquared() > 0.0025D) return;
        ScreenHandler handler = player.currentScreenHandler;
        if (!(handler instanceof GenericContainerScreenHandler container)) {
            return;
        }
        // Pace transfers through the client interaction manager.
        if (nextClickAge != Integer.MIN_VALUE && player.age < nextClickAge) {
            return;
        }

        int playerSlotStart = container.slots.size() - 36;
        List<Slot> slots = container.slots;
        for (int i = 0; i < playerSlotStart; i++) {
            Slot slot = slots.get(i);
            if (slot == null) {
                continue;
            }
            ItemStack stack = slot.getStack();
            if (stack.isEmpty()) {
                continue;
            }
            if (onlyValuables.get() && !isValuable(stack)) {
                continue;
            }
            if (!InventoryActionGuard.tryAcquire(client)) return;
            client.interactionManager.clickSlot(container.syncId, slot.id, 0,
                    SlotActionType.QUICK_MOVE, player);
            lastClickTick = player.age;
            int low = Math.min(minDelay.getInt(), maxDelay.getInt());
            int high = Math.max(minDelay.getInt(), maxDelay.getInt());
            int delayMs = ThreadLocalRandom.current().nextInt(low, high + 1);
            nextClickAge = player.age + Math.max(1, (int) Math.ceil(delayMs / 50.0D));
            return;
        }
    }

    @Override public void onDisable() { nextClickAge = Integer.MIN_VALUE; lastClickTick = Integer.MIN_VALUE; }
    @Override public void onWorldChange() { nextClickAge = Integer.MIN_VALUE; lastClickTick = Integer.MIN_VALUE; }

    private boolean isValuable(ItemStack stack) {
        String id = stack.getItem().toString();
        if (stack.hasEnchantments()) {
            return true;
        }
        return id.contains("diamond") || id.contains("netherite")
                || id.contains("emerald") || id.contains("gold_ingot")
                || id.contains("gold_block") || id.contains("ancient_debris");
    }
}
