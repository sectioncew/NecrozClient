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
    private final NumberSetting delay = add(NumberSetting.ofInt("delay", "Minimum Delay", "Минимальная задержка",
            "Minimum delay between quick-move actions in milliseconds.",
            "Минимальная задержка между перемещениями в миллисекундах.", 80, 20, 500, "ms"));
    private final NumberSetting maximumDelay = add(NumberSetting.ofInt("max_delay", "Maximum Delay", "Максимальная задержка",
            "Maximum randomized delay between quick-move actions in milliseconds.",
            "Максимальная случайная задержка между перемещениями.", 140, 20, 800, "ms"));
    private final com.necrozd.client.core.BooleanSetting pauseMoving = add(new com.necrozd.client.core.BooleanSetting(
            "pause_moving", "Pause While Moving", "Пауза при движении",
            "Do not move container stacks while the player is moving.",
            "Не перемещать предметы из контейнера во время движения.", false));
    private static volatile boolean active;
    private static volatile long delayMs = 80L;
    private static volatile long maxDelayMs = 140L;
    private static volatile boolean pauseWhileMoving;
    private static long nextActionAt;
    private static long randomState = 0x94D049BB133111EBL;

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
        maxDelayMs = Math.max(delayMs, Math.round(maximumDelay.get()));
        pauseWhileMoving = pauseMoving.get();
    }

    /** Called only by the HandledScreen input mixin on the client thread. */
    public static boolean quickMove(MinecraftClient client, ScreenHandler handler, Slot slot) {
        if (!active || client == null || client.player == null || client.world == null
                || client.interactionManager == null || handler == null || slot == null || !slot.hasStack()) return false;
        if (pauseWhileMoving && client.player.getVelocity().horizontalLengthSquared() > 0.0025D) return true;
        if (!com.necrozd.client.util.InventoryActionGuard.tryAcquire(client, !pauseWhileMoving)) return true;
        long now = System.currentTimeMillis();
        if (now < nextActionAt) return true;
        randomState ^= randomState << 13;
        randomState ^= randomState >>> 7;
        randomState ^= randomState << 17;
        long range = maxDelayMs - delayMs + 1L;
        long randomizedDelay = delayMs + Long.remainderUnsigned(randomState, Math.max(1L, range));
        nextActionAt = now + randomizedDelay;
        client.interactionManager.clickSlot(handler.syncId, slot.id, 0,
                SlotActionType.QUICK_MOVE, client.player);
        return true;
    }
}
