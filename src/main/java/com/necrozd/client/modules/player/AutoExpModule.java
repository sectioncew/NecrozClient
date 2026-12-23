package com.necrozd.client.modules.player;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.InventoryActionGuard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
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
    private final BooleanSetting pauseMoving = add(new BooleanSetting("pause_moving", "Pause While Moving", "Пауза при движении",
            "Only use bottles while standing still.", "Использовать бутылочки только стоя на месте.", false));
    private final NumberSetting minDelay = add(NumberSetting.ofInt("min_delay", "Minimum Delay", "Минимальная задержка",
            "Minimum ticks between uses.", "Минимум тиков между применениями.", 2, 1, 10, " ticks"));
    private final NumberSetting maxDelay = add(NumberSetting.ofInt("max_delay", "Maximum Delay", "Максимальная задержка",
            "Maximum ticks between uses.", "Максимум тиков между применениями.", 4, 1, 20, " ticks"));
    private int nextUseAge;
    private long randomState = 0xD1B54A32D192ED03L;
    private int restoreSlot = -1;
    private ClientPlayerEntity slotOwner;
    public AutoExpModule() {
        super("auto_exp", "AutoExp", "AutoExp", "Automatically throws experience bottles for armor repair.", "Автоматически использует опыт для починки брони.", ModuleCategory.PLAYER, false);
    }
    @Override public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || client.interactionManager == null
                || client.player.age < nextUseAge) return;
        if (client.currentScreen != null) {
            restore(client);
            return;
        }
        boolean requested = holdUse.get() && client.options.useKey.isPressed();
        if (!requested && lowDurability.get()) {
            for (var stack : client.player.getInventory().armor) {
                if (!stack.isEmpty() && stack.getMaxDamage() > 0
                        && (stack.getMaxDamage() - stack.getDamage()) * 100 / stack.getMaxDamage() <= threshold.getInt()) { requested = true; break; }
            }
        }
        if (!requested) {
            restore(client);
            return;
        }
        if (pauseMoving.get() && client.player.getVelocity().horizontalLengthSquared() > 0.0025D) return;
        if (!InventoryActionGuard.tryAcquire(client, !pauseMoving.get())) return;
        int slot = -1;
        for (int i = 0; i < 9; i++) if (client.player.getInventory().getStack(i).isOf(Items.EXPERIENCE_BOTTLE)) { slot = i; break; }
        if (slot < 0) return;
        if (restoreSlot < 0) { restoreSlot = client.player.getInventory().selectedSlot; slotOwner = client.player; }
        if (client.player.getInventory().selectedSlot != slot) {
            client.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slot));
            client.player.getInventory().selectedSlot = slot;
        }
        client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
        client.player.swingHand(Hand.MAIN_HAND);
        int min = minDelay.getInt();
        int max = Math.max(min, maxDelay.getInt());
        randomState ^= randomState << 13;
        randomState ^= randomState >>> 7;
        randomState ^= randomState << 17;
        nextUseAge = client.player.age + min
                + (int) Long.remainderUnsigned(randomState, max - min + 1);
    }
    private void restore(MinecraftClient client) {
        ClientPlayerEntity owner = slotOwner;
        if (restoreSlot >= 0 && owner != null) {
            if (client != null && client.player == owner && client.getNetworkHandler() != null) {
                client.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(restoreSlot));
            }
            owner.getInventory().selectedSlot = restoreSlot;
        }
        restoreSlot = -1;
        slotOwner = null;
    }
    @Override public void onDisable() { restore(MinecraftClient.getInstance()); nextUseAge = 0; }
    @Override public void onWorldChange() { restore(MinecraftClient.getInstance()); nextUseAge = 0; }
}
