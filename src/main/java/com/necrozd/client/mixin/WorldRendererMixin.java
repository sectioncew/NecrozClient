package com.necrozd.client.mixin;

import com.necrozd.client.modules.render.SkyShaderModule;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Fog;
import net.minecraft.client.render.FrameGraphBuilder;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
    @Inject(method = "renderSky(Lnet/minecraft/client/render/FrameGraphBuilder;Lnet/minecraft/client/render/Camera;FLnet/minecraft/client/render/Fog;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void necrozd$renderCustomSky(FrameGraphBuilder frameGraphBuilder, Camera camera,
                                          float tickDelta, Fog fog, CallbackInfo ci) {
        if (SkyShaderModule.render(camera, tickDelta)) ci.cancel();
    }
}
