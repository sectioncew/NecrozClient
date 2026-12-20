package com.necrozd.client.mixin;

import com.necrozd.client.util.MixinHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameOverlayRenderer.class)
public abstract class InGameOverlayRendererMixin {

    @Inject(
            method = "renderUnderwaterOverlay(Lnet/minecraft/client/MinecraftClient;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void necrozd$hideWaterOverlay(MinecraftClient client, MatrixStack matrices,
                                                  VertexConsumerProvider vertexConsumers, CallbackInfo ci) {
        if (client == null || client.player == null || client.world == null) return;
        if (MixinHelper.isSettingEnabled("no_render", "water")
                || MixinHelper.isSettingEnabled("no_render", "overlays")) {
            ci.cancel();
        }
    }

    @Inject(
            method = "renderOverlays(Lnet/minecraft/client/MinecraftClient;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void necrozd$hideScreenOverlays(MinecraftClient client, MatrixStack matrices,
                                                    VertexConsumerProvider vertexConsumers, CallbackInfo ci) {
        if (client == null || client.player == null || client.world == null) return;
        if (MixinHelper.isSettingEnabled("no_render", "overlays")) ci.cancel();
    }

    @Inject(method = "renderFireOverlay", at = @At("HEAD"), cancellable = true)
    private static void necrozd$hideFirstPersonFire(MatrixStack matrices,
                                                     VertexConsumerProvider vertexConsumers,
                                                     CallbackInfo ci) {
        net.minecraft.client.MinecraftClient client = net.minecraft.client.MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;
        if (MixinHelper.isSettingEnabled("no_render", "fire")) ci.cancel();
    }
}
