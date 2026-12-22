package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;

/**
 * Adds a gentle extra spin to dropped items. The visual offset is consumed by
 * {@code ItemPhysicsMixin} through {@link #spinOffset()}; no entity state is
 * mutated on the server.
 */
public final class ItemPhysicsModule extends Module {

    private static volatile boolean active;
    private static volatile float speed = 1.0F;
    private static volatile boolean bob = true;
    private static volatile float offset;
    private static long lastMs;

    private final NumberSetting spin = add(NumberSetting.ofDouble("spin_speed", "Spin Speed", "Spin Speed",
            "How much extra rotation dropped items get.", "How much extra rotation dropped items get.",
            1.0, 0.0, 4.0, 0.1, "x"));
    private final BooleanSetting wobble = add(new BooleanSetting("wobble", "Soft Wobble", "Soft Wobble",
            "Adds a subtle sinusoidal wobble to the spin.", "Adds a subtle sinusoidal wobble to the spin.", true));

    public ItemPhysicsModule() {
        super("item_physics", "Item Physics", "Item Physics",
                "Smooth visual spin for dropped items.", "Smooth visual spin for dropped items.",
                ModuleCategory.RENDER, false);
    }

    @Override
    public void onEnable() {
        lastMs = Util.getMeasuringTimeMs();
        sync();
    }

    @Override
    public void onDisable() { active = false; }

    @Override
    public void onShutdown() { active = false; }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return;
        sync();
        if (!active) return;
        long now = Util.getMeasuringTimeMs();
        float delta = Math.min(0.1F, (now - lastMs) / 1000.0F);
        lastMs = now;
        offset = (offset + delta * speed * 22.0F) % 65536.0F;
    }

    private void sync() {
        active = isEnabled();
        speed = (float) spin.get();
        bob = wobble.get();
    }

    public static boolean isActive() {
        return active;
    }

    public static int spinOffset() {
        if (!active) return 0;
        float wobbleAmount = bob ? (float) Math.sin(Util.getMeasuringTimeMs() / 320.0D) * 3.0F : 0.0F;
        return (int) (offset + wobbleAmount);
    }
}
