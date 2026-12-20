package com.necrozd.client.modules.player;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

/** Uses a hotbar/inventory ender pearl on middle-click, then restores the slot. */
public final class MiddleClickPearlModule extends Module {

    private boolean wasPressed;
    private ClientPlayerEntity pendingPlayer;
    private ScreenHandler pendingHandler;
    private int pendingOriginalSlot = -1;
    private int pendingInventorySlotId = -1;
    private int restoreAtAge = -1;

    public MiddleClickPearlModule() {
        super("middle_click_pearl", "Middle Click Pearl", "Эндер-жемчуг на колёсико",
                "Middle-click to throw an ender pearl from the hotbar or inventory, then restore your slot.",
                "Нажмите колёсико, чтобы бросить жемчуг из хотбара или инвентаря с возвратом слота.",
                ModuleCategory.PLAYER, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        restoreIfDue(client);
        if (client == null || client.player == null || client.world == null
                || client.interactionManager == null || client.getWindow() == null
                || client.currentScreen != null) {
            wasPressed = false;
            return;
        }

        boolean pressed = GLFW.glfwGetMouseButton(client.getWindow().getHandle(),
                GLFW.GLFW_MOUSE_BUTTON_MIDDLE) == GLFW.GLFW_PRESS;
        if (!pressed || wasPressed) {
            wasPressed = pressed;
            return;
        }
        wasPressed = true;
        usePearl(client);
    }

    private void usePearl(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        int originalSlot = player.getInventory().selectedSlot;
        int pearlSlot = -1;
        for (int i = 0; i < player.getInventory().size(); i++) {
            if (player.getInventory().getStack(i).isOf(Items.ENDER_PEARL)) {
                pearlSlot = i;
                break;
            }
        }
        if (pearlSlot < 0) {
            player.sendMessage(Text.literal("[NECROZDLC] No ender pearl found"), true);
            return;
        }

        ScreenHandler handler = player.currentScreenHandler;
        int inventorySlotId = -1;
        if (pearlSlot < 9) {
            player.getInventory().selectedSlot = pearlSlot;
        } else {
            for (Slot slot : handler.slots) {
                if (slot.inventory == player.getInventory() && slot.getIndex() == pearlSlot) {
                    inventorySlotId = slot.id;
                    break;
                }
            }
            if (inventorySlotId < 0) return;
            client.interactionManager.clickSlot(handler.syncId, inventorySlotId, originalSlot,
                    SlotActionType.SWAP, player);
        }

        pendingPlayer = player;
        pendingHandler = handler;
        pendingOriginalSlot = originalSlot;
        pendingInventorySlotId = inventorySlotId;
        restoreAtAge = player.age + 1;
        client.interactionManager.interactItem(player, Hand.MAIN_HAND);
    }

    private void restoreIfDue(MinecraftClient client) {
        if (pendingPlayer == null || client == null || client.player != pendingPlayer
                || pendingPlayer.age < restoreAtAge) return;
        restorePending(client);
    }

    private void restorePending(MinecraftClient client) {
        if (pendingPlayer == null) return;
        if (client != null && client.player == pendingPlayer) {
            if (pendingInventorySlotId >= 0 && pendingPlayer.currentScreenHandler == pendingHandler
                    && client.interactionManager != null) {
                client.interactionManager.clickSlot(pendingHandler.syncId, pendingInventorySlotId,
                        pendingOriginalSlot, SlotActionType.SWAP, pendingPlayer);
            }
            pendingPlayer.getInventory().selectedSlot = pendingOriginalSlot;
        }
        pendingPlayer = null;
        pendingHandler = null;
        pendingOriginalSlot = -1;
        pendingInventorySlotId = -1;
        restoreAtAge = -1;
    }

    @Override
    public void onDisable() {
        restorePending(MinecraftClient.getInstance());
        wasPressed = false;
    }

    @Override
    public void onShutdown() {
        restorePending(MinecraftClient.getInstance());
    }
}
