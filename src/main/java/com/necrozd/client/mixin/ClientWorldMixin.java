package com.necrozd.client.mixin;

import com.necrozd.client.modules.render.AtmosphereModule;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Palette-aware world color returns. Iris owns the sky whenever a shader pack is active. */
@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin {\n    private static final boolean IRIS_PRESENT = FabricLoader.getInstance().isModLoaded("iris");
    @Inject(method = "getSkyColor(Lnet/minecraft/util/math/Vec3d;F)I", at = @At("RETURN"), cancellable = true, require = 0)
    private void necrozd$skyColor(Vec3d cameraPos, float tickDelta, CallbackInfoReturnable<Integer> cir) {
        if (!AtmosphereModule.isActive() || FabricLoader.getInstance().isModLoaded("iris")) return;
        int original = cir.getReturnValueI();
        float amount = AtmosphereModule.intensity() * 0.38F;
        cir.setReturnValue(blend(original, AtmosphereModule.zenithRed(),
                AtmosphereModule.zenithGreen(), AtmosphereModule.zenithBlue(), amount));
    }

    @Inject(method = "getCloudsColor(F)I", at = @At("RETURN"), cancellable = true, require = 0)
    private void necrozd$cloudColor(float tickDelta, CallbackInfoReturnable<Integer> cir) {
        if (!AtmosphereModule.isActive() || FabricLoader.getInstance().isModLoaded("iris")) return;
        cir.setReturnValue(blend(cir.getReturnValueI(), AtmosphereModule.fogRed(),
                AtmosphereModule.fogGreen(), AtmosphereModule.fogBlue(),
                AtmosphereModule.intensity() * 0.24F));
    }

    @Inject(method = "getStarBrightness(F)F", at = @At("RETURN"), cancellable = true, require = 0)
    private void necrozd$starBrightness(float tickDelta, CallbackInfoReturnable<Float> cir) {
        if (!AtmosphereModule.isActive() || FabricLoader.getInstance().isModLoaded("iris")) return;
        float multiplier = switch (AtmosphereModule.selectedPreset()) {
            case 3 -> 1.30F;
            case 4 -> 0.62F;
            case 6 -> 0.38F;
            case 10 -> 0.78F;
            default -> 1.0F;
        };
        cir.setReturnValue(clamp(cir.getReturnValueF() * multiplier));
    }

    @Inject(method = "getSkyBrightness(F)F", at = @At("RETURN"), cancellable = true, require = 0)
    private void necrozd$skyBrightness(float tickDelta, CallbackInfoReturnable<Float> cir) {
        if (!AtmosphereModule.isActive() || FabricLoader.getInstance().isModLoaded("iris")) return;
        float multiplier = switch (AtmosphereModule.selectedPreset()) {
            case 3 -> 0.72F;
            case 4 -> 0.82F;
            case 6 -> 0.76F;
            case 10 -> 0.92F;
            default -> 1.0F;
        };
        cir.setReturnValue(clamp(cir.getReturnValueF() * multiplier));
    }

    private static int blend(int argb, float r, float g, float b, float amount) {
        float a = clamp(amount);
        int red = (argb >>> 16) & 255;
        int green = (argb >>> 8) & 255;
        int blue = argb & 255;
        int nr = (int)(red + (r * 255.0F - red) * a);
        int ng = (int)(green + (g * 255.0F - green) * a);
        int nb = (int)(blue + (b * 255.0F - blue) * a);
        return (argb & 0xFF000000) | (nr << 16) | (ng << 8) | nb;
    }

    private static float clamp(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }
}
