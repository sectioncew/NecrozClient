package com.necrozd.client.mixin;

import com.necrozd.client.modules.render.AspectRatioModule;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the aspect override to the projection matrix without changing the window. */
@Mixin(GameRenderer.class)
public abstract class AspectRatioMixin {
    @Inject(method="getBasicProjectionMatrix",at=@At("RETURN"),cancellable=true)
    private void necrozd$aspectRatio(float fov,CallbackInfoReturnable<Matrix4f> cir){
        float scale=AspectRatioModule.projectionScale();
        if(scale!=1.0F)cir.setReturnValue(new Matrix4f(cir.getReturnValue()).scale(scale,1.0F,1.0F));
    }
}
