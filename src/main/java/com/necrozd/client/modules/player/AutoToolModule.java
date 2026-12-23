package com.necrozd.client.modules.player;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

public final class AutoToolModule extends Module {
    private ClientPlayerEntity slotOwner;
    private int originalSlot = -1;

    private final BooleanSetting onlyTools = add(new BooleanSetting(
            "only_tools", "Only tools", "Только инструменты",
            "Only switch to pickaxe/axe/shovel/hoe/sword.",
            "Переключаться только на кирку/топор/лопату/мотыгу/меч.", true));

    public AutoToolModule() {
        super("auto_tool", "Auto Tool", "Авто-инструмент",
                "Automatically selects the best tool for the block you are mining.",
                "Автоматически выбирает лучший инструмент для добываемого блока.",
                ModuleCategory.PLAYER, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || client.interactionManager == null) return;
        if (!client.options.attackKey.isPressed()) { restore(client); return; }
        HitResult hit = client.crosshairTarget;
        if (!(hit instanceof BlockHitResult blockHit)) { restore(client); return; }
        BlockPos pos = blockHit.getBlockPos();
        BlockState state = client.world.getBlockState(pos);
        if (state.isAir()) { restore(client); return; }

        int bestSlot = findBestSlot(client, state);
        if (bestSlot == -1 || bestSlot == client.player.getInventory().selectedSlot) return;
        client.player.getInventory().selectedSlot = bestSlot;
    }

    private void selectSlot(MinecraftClient client, int slot) {
        if (client.getNetworkHandler() != null) {
            client.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slot));
        }
        client.player.getInventory().selectedSlot = slot;
    }

    private void restore(MinecraftClient client) {
        ClientPlayerEntity owner = slotOwner;
        if (owner != null && originalSlot >= 0) {
            if (client != null && client.player == owner && client.getNetworkHandler() != null) {
                client.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(originalSlot));
            }
            owner.getInventory().selectedSlot = originalSlot;
        }
        slotOwner = null;
        originalSlot = -1;
    }

    @Override
    public void onDisable() {
        restore(MinecraftClient.getInstance());
    }

    @Override
    public void onWorldChange() {
        restore(MinecraftClient.getInstance());
    }

    private int findBestSlot(MinecraftClient client, BlockState state) {
        int bestSlot = -1;
        float bestSpeed = 1.0F;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = client.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed <= 1.0F) continue;

            if (onlyTools.get() && !isTool(stack)) continue;

            if (speed > bestSpeed) {
                bestSpeed = speed;
                bestSlot = i;
            }
        }
        return bestSlot;
    }

    private boolean isTool(ItemStack stack) {
        String id = stack.getItem().toString().toLowerCase();
        return id.contains("pickaxe") || id.contains("axe")
                || id.contains("shovel") || id.contains("hoe")
                || id.contains("sword");
    }
}