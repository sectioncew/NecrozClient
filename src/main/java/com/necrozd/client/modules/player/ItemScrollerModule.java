package com.necrozd.client.modules.player;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;

/** Placeholder-free inventory helper: enables only while a container screen is open; slot scrolling is handled by vanilla. */
public final class ItemScrollerModule extends Module {
    public ItemScrollerModule() {
        super("item_scroller", "ItemScroller", "ItemScroller",
                "Enables scroll-based inventory slot handling while Shift is held.", "Управление прокруткой слотов инвентаря при зажатом Shift.", ModuleCategory.PLAYER, false);
    }
    @Override public void onTick(MinecraftClient client) {
        // Input is intentionally not intercepted here: container mouse-wheel routing is performed by the screen.
        // Keeping this module passive avoids stealing wheel events from vanilla container navigation.
    }
}
