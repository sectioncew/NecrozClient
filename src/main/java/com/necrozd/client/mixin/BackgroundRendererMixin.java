package com.necrozd.client.mixin;

import com.necrozd.client.util.MixinHelper;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Fog;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BackgroundRenderer.class)
public abstract class BackgroundRendererMixin {

    @Inject(method = "applyFog", at = @At("HEAD"), require = 0)
    private static void necrozd$applyAtmospherePalette(Camera camera, BackgroundRenderer.FogType fogType,
                                                        Vector4f color, float viewDistance, boolean thickenFog,
                                                        float tickDelta, CallbackInfoReturnable<Fog> cir) {
        com.necrozd.client.modules.render.AtmosphereModule.modifyFogColor(color);
    }

    @Inject(method = "applyFog", at = @At("HEAD"), cancellable = true)
    private static void necrozd$reduceFog(Camera camera, BackgroundRenderer.FogType fogType,
                                           Vector4f color, float viewDistance, boolean thickenFog,
                                           float tickDelta, CallbackInfoReturnable<Fog> cir) {
        net.minecraft.client.MinecraftClient client = net.minecraft.client.MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;
        if (MixinHelper.isSettingEnabled("no_render", "fog")) {
            cir.setReturnValue(Fog.DUMMY);
        }
    }
}
