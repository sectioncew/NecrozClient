package com.necrozd.client.modules.combat;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;

/** Switches to a mace while falling and the attack key is held, then restores the prior slot. */
public final class MaceSwapModule extends Module {
    private final BooleanSetting restore = add(new BooleanSetting("restore_slot", "Restore Slot", "Вернуть слот",
            "Restore the previously selected hotbar slot.", "Вернуть предыдущий слот хотбара.", true));
    private int originalSlot = -1;
    private int maceSlot = -1;
    private ClientPlayerEntity slotOwner;

    public MaceSwapModule() {
        super("mace_swap", "MaceSwap", "MaceSwap", "Selects a mace for falling attacks.", "Выбирает булаву для удара при падении.", ModuleCategory.COMBAT, false);
    }

    @Override public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || client.interactionManager == null) return;
        boolean fallingAttack = client.options.attackKey.isPressed() && client.player.getVelocity().y < -0.08 && client.player.fallDistance > 1.0F;
        if (fallingAttack) {
            if (maceSlot < 0) maceSlot = findMace(client);
            if (maceSlot >= 0) {
                if (originalSlot < 0) { originalSlot = client.player.getInventory().selectedSlot; slotOwner = client.player; }
                select(client, maceSlot);
            }
        } else if (originalSlot >= 0) {
            if (restore.get()) select(client, originalSlot);
            originalSlot = -1;
            maceSlot = -1;
        }
    }

    private static int findMace(MinecraftClient client) {
        for (int i = 0; i < 9; i++) if (client.player.getInventory().getStack(i).isOf(net.minecraft.item.Items.MACE)) return i;
        return -1;
    }
    private static void select(MinecraftClient client, int slot) {
        if (slot < 0 || slot > 8 || client.player.getInventory().selectedSlot == slot) return;
        client.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slot));
        client.player.getInventory().selectedSlot = slot;
    }
    private void reset() {
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity owner = slotOwner;
        if (restore.get() && owner != null && originalSlot >= 0) {
            if (client != null && client.player == owner && client.getNetworkHandler() != null) {
                select(client, originalSlot);
            } else {
                owner.getInventory().selectedSlot = originalSlot;
            }
        }
        originalSlot = -1;
        maceSlot = -1;
        slotOwner = null;
    }
    @Override public void onDisable() { reset(); }
    @Override public void onWorldChange() { reset(); }
}
