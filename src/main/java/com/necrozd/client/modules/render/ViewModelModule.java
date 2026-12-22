package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;

/**
 * Adjusts the held-item model transform. Values are applied by
 * {@code ViewModelMixin} around HeldItemRenderer#renderItem and are always
 * restored by the matrix stack pop.
 */
public final class ViewModelModule extends Module {

    private static volatile boolean active;
    private static volatile float offsetX;
    private static volatile float offsetY;
    private static volatile float scale = 1.0F;
    private static volatile boolean sway;

    private final NumberSetting x = add(NumberSetting.ofDouble("x", "Horizontal", "Horizontal",
            "Moves the held item left or right.", "Moves the held item left or right.",
            0.0, -0.5, 0.5, 0.01, ""));
    private final NumberSetting y = add(NumberSetting.ofDouble("y", "Vertical", "Vertical",
            "Moves the held item up or down.", "Moves the held item up or down.",
            0.0, -0.5, 0.5, 0.01, ""));
    private final NumberSetting size = add(NumberSetting.ofDouble("scale", "Scale", "Scale",
            "Size of the held item model.", "Size of the held item model.",
            1.0, 0.6, 1.5, 0.01, "x"));
    private final BooleanSetting swaySetting = add(new BooleanSetting("sway", "Sway", "Sway",
            "Add a subtle breathing motion.", "Add a subtle breathing motion.", true));

    public ViewModelModule() {
        super("view_model", "View Model", "View Model",
                "Custom held-item position and scale.", "Custom held-item position and scale.",
                ModuleCategory.RENDER, false);
    }

    @Override
    public void onEnable() { sync(); }

    @Override
    public void onDisable() { active = false; }

    @Override
    public void onShutdown() { active = false; }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return; sync(); }

    private void sync() {
        active = isEnabled();
        offsetX = (float) x.get();
        offsetY = (float) y.get();
        scale = Math.max(0.1F, (float) size.get());
        sway = swaySetting.get();
    }

    public static boolean isActive() {
        return active;
    }

    public static float offsetX() {
        return offsetX + (sway ? (float) Math.sin(System.currentTimeMillis() / 900.0D) * 0.006F : 0F);
    }

    public static float offsetY() {
        return offsetY + (sway ? (float) Math.cos(System.currentTimeMillis() / 700.0D) * 0.008F : 0F);
    }

    public static float scale() {
        return scale;
    }
}
