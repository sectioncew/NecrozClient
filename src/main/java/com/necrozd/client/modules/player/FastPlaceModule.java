package com.necrozd.client.modules.player;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

/**
 * Removes the client-side item-use cooldown through a small mixin.
 *
 * <p>There is no manual tick slider: placement pace follows the vanilla
 * interaction flow, and the block/item toggles simply decide which held items
 * are affected.</p>
 */
public final class FastPlaceModule extends Module {

    private static volatile boolean active;
    private static volatile boolean allowBlocks = true;
    private static volatile boolean allowItems;

    private final BooleanSetting blocks = add(new BooleanSetting(
            "blocks", "Affect blocks", "Affect blocks",
            "Apply fast placement to block items.", "Apply fast placement to block items.", true));
    private final BooleanSetting items = add(new BooleanSetting(
            "items", "Affect items", "Affect items",
            "Apply fast placement to non-block items.", "Apply fast placement to non-block items.", false));

    public FastPlaceModule() {
        super("fast_place", "Fast Place", "Fast Place",
                "Removes the client-side placement delay. Singleplayer only.",
                "Removes the client-side placement delay. Singleplayer only.",
                ModuleCategory.PLAYER, false);
    }

    @Override
    public void onEnable() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || !client.isInSingleplayer()) {
            setEnabled(false);
            if (client != null && client.player != null) {
                client.player.sendMessage(
                        Text.literal("§c[NECROZDLC] Fast Place: singleplayer only"), false);
            }
            return;
        }
        sync();
    }

    @Override
    public void onDisable() {
        active = false;
    }

    @Override
    public void onShutdown() {
        active = false;
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client.player == null || !client.isInSingleplayer()) {
            setEnabled(false);
            return;
        }
        sync();
    }

    private void sync() {
        allowBlocks = blocks.get();
        allowItems = items.get();
        active = isEnabled();
    }

    /** Called by the mixin; never throws and never mutates settings. */
    public static boolean shouldApply(MinecraftClient client) {
        if (!active || client == null || client.player == null || !client.isInSingleplayer()) return false;
        ItemStack stack = client.player.getMainHandStack();
        if (stack == null || stack.isEmpty()) return false;
        boolean block = stack.getItem() instanceof BlockItem;
        return block ? allowBlocks : allowItems;
    }
}
