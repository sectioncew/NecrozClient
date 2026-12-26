package com.necrozd.client.modules.render;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;

/** Screen-space wet-surface reflections; no ray tracing or world-state mutation. */
public final class WetWorldModule extends Module {
    private static volatile WetWorldModule instance;
    private final NumberSetting strength = add(NumberSetting.ofDouble(
            "wet_strength", "Wet Strength", "Сила влажности",
            "Reflection and soaked-surface intensity.", "Интенсивность отражений и затемнения мокрых поверхностей.",
            0.72D, 0.0D, 1.0D, 0.02D, "x"));
    private final NumberSetting distance = add(NumberSetting.ofDouble(
            "reflection_distance", "Reflection Distance", "Дальность отражения",
            "Maximum screen-space ray length.", "Максимальная длина экранного луча.",
            28.0D, 4.0D, 64.0D, 1.0D, "m"));

    public WetWorldModule() {
        super("wet_world", "Wet World", "Мокрый мир",
                "Rain-driven screen-space reflections for wet surfaces.",
                "Экранные отражения мокрых поверхностей во время дождя.",
                ModuleCategory.RENDER, false);
        instance = this;
    }
    public static boolean isActive() {
        WetWorldModule module = instance;
        return module != null && module.isEnabled() && module.strength.get() > 0.001D;
    }
    public static float strength() {
        WetWorldModule module = instance;
        return module == null ? 0.0F : (float) module.strength.get();
    }
    public static float distance() {
        WetWorldModule module = instance;
        return module == null ? 0.0F : (float) module.distance.get();
    }
    @Override public void onEnable() { com.necrozd.client.gui.WetWorldRenderer.initialize(); }
    @Override public void onDisable() { com.necrozd.client.gui.WetWorldRenderer.shutdown(); }
    @Override public void onWorldChange() { com.necrozd.client.gui.WetWorldRenderer.resetHistory(); }
    @Override public void onShutdown() {
        com.necrozd.client.gui.WetWorldRenderer.shutdown();
        if (instance == this) instance = null;
    }
    @Override public void onTick(MinecraftClient client) {
        if (client == null || client.world == null || client.player == null)
            com.necrozd.client.gui.WetWorldRenderer.resetHistory();
    }
}
