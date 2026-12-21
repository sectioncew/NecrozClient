package com.necrozd.client.modules.player;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.InventoryActionGuard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;

/** Uses hotbar experience bottles while the use key is held or armor durability is low. */
public final class AutoExpModule extends Module {
    private final BooleanSetting lowDurability = add(new BooleanSetting("low_durability", "Low Durability", "Низкая прочность",
            "Use bottles when any equipped armor piece is below the threshold.", "Использовать опыт, когда прочность части брони ниже порога.", true));
    private final NumberSetting threshold = add(NumberSetting.ofInt("durability_percent", "Durability", "Прочность",
            "Armor durability threshold in percent.", "Порог прочности брони в процентах.", 35, 5, 90, "%"));
    private final BooleanSetting holdUse = add(new BooleanSetting("hold_use", "Hold Use", "Зажатие",
            "Use bottles while the use key is held.", "Использовать бутылочки при зажатой клавише применения.", true));
    private int nextUseAge;
    private int restoreSlot = -1;
    public AutoExpModule() {
        super("auto_exp", "AutoExp", "AutoExp", "Automatically throws experience bottles for armor repair.", "Автоматически использует опыт для починки брони.", ModuleCategory.PLAYER, false);
    }
    @Override public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || client.interactionManager == null
                || client.currentScreen != null || client.player.age < nextUseAge) return;
        boolean requested = holdUse.get() && client.options.useKey.isPressed();
        if (!requested && lowDurability.get()) {
            for (var stack : client.player.getInventory().armor) {
                if (!stack.isEmpty() && stack.getMaxDamage() > 0
                        && (stack.getMaxDamage() - stack.getDamage()) * 100 / stack.getMaxDamage() <= threshold.getInt()) { requested = true; break; }
            }
        }
        if (!requested || !InventoryActionGuard.tryAcquire(client)) return;
        int slot = -1;
        for (int i = 0; i < 9; i++) if (client.player.getInventory().getStack(i).isOf(Items.EXPERIENCE_BOTTLE)) { slot = i; break; }
        if (slot < 0) return;
        if (restoreSlot < 0) restoreSlot = client.player.getInventory().selectedSlot;
        if (client.player.getInventory().selectedSlot != slot) {
            client.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slot));
            client.player.getInventory().selectedSlot = slot;
        }
        client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
        client.player.swingHand(Hand.MAIN_HAND);
        nextUseAge = client.player.age + 2;
        if (!requested) restore(client);
    }
    private void restore(MinecraftClient client) {
        if (restoreSlot >= 0 && client.player != null && client.getNetworkHandler() != null) {
            client.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(restoreSlot));
            client.player.getInventory().selectedSlot = restoreSlot;
        }
        restoreSlot = -1;
    }
    @Override public void onDisable() { restore(MinecraftClient.getInstance()); nextUseAge = 0; }
    @Override public void onWorldChange() { restore(MinecraftClient.getInstance()); nextUseAge = 0; }
}
