package com.necrozd.client.modules.player;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/** Quick-moves hovered stacks in handled screens without allocating in the input path. */
public final class ItemScrollerModule extends Module {
    private final NumberSetting delay = add(NumberSetting.ofInt("delay", "Delay", "Задержка",
            "Minimum delay between quick-move actions in milliseconds.",
            "Минимальная задержка между перемещениями в миллисекундах.", 50, 0, 500, "ms"));
    private static volatile boolean active;
    private static volatile long delayMs = 50L;
    private static long nextActionAt;

    public ItemScrollerModule() {
        super("item_scroller", "ItemScroller", "Прокрутка предметов",
                "Quick-moves hovered stacks with the mouse wheel or Shift + left click.",
                "Быстро перемещает стаки колёсиком мыши или Shift + ЛКМ.",
                ModuleCategory.PLAYER, false);
    }

    @Override public void onEnable() { sync(); nextActionAt = 0L; }
    @Override public void onDisable() { active = false; nextActionAt = 0L; }
    @Override public void onWorldChange() { nextActionAt = 0L; }

    @Override public void onTick(MinecraftClient client) { sync(); }

    private void sync() {
        active = isEnabled();
        delayMs = Math.max(0L, Math.round(delay.get()));
    }

    /** Called only by the HandledScreen input mixin on the client thread. */
    public static boolean quickMove(MinecraftClient client, ScreenHandler handler, Slot slot) {
        if (!active || client == null || client.player == null || client.interactionManager == null
                || handler == null || slot == null || !slot.hasStack()) return false;
        long now = System.currentTimeMillis();
        if (now < nextActionAt) return true;
        nextActionAt = now + delayMs;
        client.interactionManager.clickSlot(handler.syncId, slot.id, 0,
                SlotActionType.QUICK_MOVE, client.player);
        return true;
    }
}
