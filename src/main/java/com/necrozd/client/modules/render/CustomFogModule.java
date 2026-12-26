package com.necrozd.client.modules.render;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Fog;
import net.minecraft.client.render.FogShape;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.joml.Vector4f;

/** Cached client-side terrain fog. The immutable Fog is rebuilt only when an input changes. */
public final class CustomFogModule extends Module {
    private static volatile CustomFogModule instance;

    private final NumberSetting density = add(NumberSetting.ofDouble(
            "fog_density", "Density", "Плотность",
            "Fog density multiplier.", "Множитель плотности тумана.", 1.0D, 0.1D, 3.0D, 0.05D, "x"));
    private final NumberSetting start = add(NumberSetting.ofDouble(
            "fog_start", "Start", "Начало",
            "Fog start distance in blocks.", "Расстояние начала тумана в блоках.", 24.0D, 0.0D, 256.0D, 1.0D, "m"));
    private final NumberSetting end = add(NumberSetting.ofDouble(
            "fog_end", "End", "Конец",
            "Fog end distance in blocks.", "Расстояние окончания тумана в блоках.", 192.0D, 16.0D, 512.0D, 1.0D, "m"));
    private final NumberSetting heightFalloff = add(NumberSetting.ofDouble(
            "height_falloff", "Height Falloff", "Спад по высоте",
            "Fog thins with altitude.", "Ослабление тумана с высотой.", 0.004D, 0.0D, 0.03D, 0.001D, "x"));

    private static Fog cachedFog;
    private static long cachedDensity, cachedStart, cachedEnd, cachedFalloff;
    private static int cachedHeightBand, cachedViewDistance, cachedRed, cachedGreen, cachedBlue;
    private static boolean cacheValid;

    public CustomFogModule() {
        super("custom_fog", "Custom Fog", "Настраиваемый туман",
                "Configurable terrain fog with vanilla fluid and status-effect guards.",
                "Настраиваемый туман мира с защитой ванильных жидкостей и эффектов.",
                ModuleCategory.RENDER, false);
        instance = this;
    }

    /** Returns null when vanilla fog must remain in control. Render-thread only. */
    public static Fog create(Camera camera, BackgroundRenderer.FogType type,
                             Vector4f color, float viewDistance, MinecraftClient client) {
        CustomFogModule module = instance;
        if (module == null || !module.isEnabled() || camera == null || color == null
                || client == null || client.world == null || client.player == null
                || type != BackgroundRenderer.FogType.FOG_TERRAIN) return null;

        Entity focused = camera.getFocusedEntity();
        if (focused == null || focused.isSubmergedInWater() || focused.isInLava()
                || client.player.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.BLINDNESS)
                || client.player.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.DARKNESS)) return null;

        long d = Double.doubleToLongBits(module.density.get());
        long s = Double.doubleToLongBits(module.start.get());
        long e = Double.doubleToLongBits(module.end.get());
        long h = Double.doubleToLongBits(module.heightFalloff.get());
        int heightBand = ((int) camera.getPos().y / 16) * 16;
        int distance = Float.floatToIntBits(viewDistance);
        int red = Float.floatToIntBits(color.x);
        int green = Float.floatToIntBits(color.y);
        int blue = Float.floatToIntBits(color.z);
        if (!cacheValid || d != cachedDensity || s != cachedStart || e != cachedEnd
                || h != cachedFalloff || heightBand != cachedHeightBand
                || distance != cachedViewDistance || red != cachedRed
                || green != cachedGreen || blue != cachedBlue) {
            float densityValue = (float) module.density.get();
            float altitude = Math.max(0.0F, heightBand - 64.0F);
            float altitudeScale = Math.min(2.5F, 1.0F + altitude * (float) module.heightFalloff.get());
            float fogEnd = Math.min(Math.max(16.0F, viewDistance),
                    (float) module.end.get() * altitudeScale / densityValue);
            float fogStart = Math.min(fogEnd - 1.0F, (float) module.start.get() / densityValue);
            cachedFog = new Fog(Math.max(0.0F, fogStart), Math.max(1.0F, fogEnd),
                    FogShape.SPHERE, color.x, color.y, color.z, color.w);
            cachedDensity = d;
            cachedStart = s;
            cachedEnd = e;
            cachedFalloff = h;
            cachedHeightBand = heightBand;
            cachedViewDistance = distance;
            cachedRed = red;
            cachedGreen = green;
            cachedBlue = blue;
            cacheValid = true;
        }
        return cachedFog;
    }

    private static void invalidate() {
        cachedFog = null;
        cacheValid = false;
    }

    @Override public void onEnable() { invalidate(); }
    @Override public void onDisable() { invalidate(); }
    @Override public void onWorldChange() { invalidate(); }
    @Override public void onShutdown() {
        invalidate();
        if (instance == this) instance = null;
    }
}
