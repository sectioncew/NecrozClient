package com.necrozd.client.mixin;

import com.necrozd.client.gui.PostProcessCoordinator;
import com.necrozd.client.util.MixinHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void necrozd$disableDamageCameraTilt(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;
        if (MixinHelper.isSettingEnabled("no_render", "camera_shake")) ci.cancel();
    }

    /** Yarn 1.21.4: renderWorld(RenderTickCounter) completes world and hands before HUD. */
    @Inject(method = "renderWorld(Lnet/minecraft/client/render/RenderTickCounter;)V",
            at = @At("TAIL"), require = 0)
    private void necrozd$runPostProcessing(RenderTickCounter tickCounter, CallbackInfo ci) {
        PostProcessCoordinator.afterWorld((GameRenderer) (Object) this);
    }
}
