package com.necrozd.client.modules.render;

import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import org.joml.Vector4f;

/**
 * Low-cost atmospheric palette presets. The mixin only mutates the vanilla
 * fog color vector; no framebuffer, shader, texture or per-frame object is used.
 */
public final class AtmosphereModule extends Module {
    private static final float[][] COLORS = {
            {0.92F, 0.82F, 0.70F}, // Dawn
            {0.88F, 0.91F, 0.96F}, // Day
            {0.90F, 0.48F, 0.24F}, // Dusk
            {0.08F, 0.10F, 0.16F}, // Night
            {0.48F, 0.39F, 0.29F}, // Dust
            {0.70F, 0.82F, 0.96F}, // Snow
            {0.35F, 0.37F, 0.40F}, // Ash
            {0.94F, 0.78F, 0.84F}, // Sakura
            {0.48F, 0.19F, 0.085F}, // Halloween
            {0.22F, 0.44F, 0.62F}, // NewYear
            {0.20F, 0.78F, 0.66F}, // Aurora extension
            {0.20F, 0.18F, 0.48F}  // Galaxy extension
    };
    private static final String[] PRESETS = {
            "Dawn", "Day", "Dusk", "Night", "Dust", "Snow",
            "Ash", "Sakura", "Halloween", "NewYear", "Aurora", "Galaxy"
    };

    private final ModeSetting preset = add(new ModeSetting(
            "preset", "Atmosphere", "Атмосфера",
            "Select an atmospheric color palette.", "Выбор цветовой палитры атмосферы.",
            0, PRESETS));
    private final NumberSetting intensity = add(NumberSetting.ofDouble(
            "intensity", "Intensity", "Интенсивность",
            "Strength of the atmospheric palette.", "Сила цветовой палитры.",
            0.72D, 0.0D, 1.0D, 0.02D, "x"));

    private static volatile boolean active;
    private static volatile float blend;
    private static volatile float red = COLORS[0][0];
    private static volatile float green = COLORS[0][1];
    private static volatile float blue = COLORS[0][2];
    private static volatile int targetPreset;
    private static volatile float targetIntensity = 0.72F;

    public AtmosphereModule() {
        super("atmosphere", "Atmosphere", "Атмосфера",
                "Twelve smoothly blended world atmosphere palettes.",
                "Двенадцать плавно переключаемых палитр атмосферы мира.",
                ModuleCategory.RENDER, false);
    }

    @Override
    public void onEnable() {
        active = true;
        targetPreset = preset.getIndex();
        targetIntensity = (float) intensity.get();
    }

    @Override
    public void onDisable() {
        active = false;
        blend = 0.0F;
    }

    @Override
    public void onWorldChange() {
        blend = 0.0F;
        red = COLORS[0][0];
        green = COLORS[0][1];
        blue = COLORS[0][2];
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || !isEnabled()) {
            active = false;
            return;
        }
        active = true;
        targetPreset = preset.getIndex();
        targetIntensity = (float) intensity.get();
        float[] target = COLORS[targetPreset];
        red += (target[0] - red) * 0.16F;
        green += (target[1] - green) * 0.16F;
        blue += (target[2] - blue) * 0.16F;
        blend += (targetIntensity - blend) * 0.16F;
    }

    /** Called by BackgroundRendererMixin; mutates an existing vector only. */
    public static void modifyFogColor(Vector4f color) {
        if (!active || color == null || blend <= 0.001F) return;
        float amount = blend;
        color.set(
                color.x + (red - color.x) * amount,
                color.y + (green - color.y) * amount,
                color.z + (blue - color.z) * amount,
                color.w);
    }
}
