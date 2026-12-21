package com.necrozd.client.modules.movement;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

/** Uses an existing hotbar rocket while gliding, with a bounded variable cooldown. */
public final class ElytraBoostModule extends Module {
    private final NumberSetting minimumDelay = add(NumberSetting.ofInt(
            "min_delay", "Minimum Delay", "Минимальная задержка",
            "Minimum ticks between rocket uses.", "Минимум тиков между фейерверками.", 18, 8, 60, " ticks"));
    private final NumberSetting maximumDelay = add(NumberSetting.ofInt(
            "max_delay", "Maximum Delay", "Максимальная задержка",
            "Maximum ticks between rocket uses.", "Максимум тиков между фейерверками.", 26, 10, 80, " ticks"));
    private int cooldown;
    private long randomState = 0x6A09E667F3BCC909L;

    public ElytraBoostModule() {
        super("elytra_boost", "Elytra Boost", "Ускорение на элитрах",
                "Uses rockets already present in the hotbar while gliding.",
                "Использует имеющиеся в хотбаре фейерверки во время полёта на элитрах.",
                ModuleCategory.MOVEMENT, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || client.interactionManager == null || client.currentScreen != null
                || !client.player.isGliding()) return;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        int slot = -1;
        for (int i = 0; i < 9; i++) {
            if (client.player.getInventory().getStack(i).isOf(Items.FIREWORK_ROCKET)) {
                slot = i;
                break;
            }
        }
        if (slot < 0) return;
        int previousSlot = client.player.getInventory().selectedSlot;
        client.player.getInventory().selectedSlot = slot;
        try {
            client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
        } finally {
            client.player.getInventory().selectedSlot = previousSlot;
        }
        int min = minimumDelay.getInt();
        int max = Math.max(min, maximumDelay.getInt());
        randomState ^= randomState << 13;
        randomState ^= randomState >>> 7;
        randomState ^= randomState << 17;
        int range = max - min + 1;
        cooldown = min + (int) Long.remainderUnsigned(randomState, range);
    }

    @Override
    public void onDisable() {
        cooldown = 0;
    }

    @Override
    public void onWorldChange() {
        cooldown = 0;
    }
}
