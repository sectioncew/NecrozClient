package com.necrozd.client.mixin;

import com.necrozd.client.util.MixinHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.util.Identifier;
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

    // Some renderer integrations replace or bypass the vanilla post-processor path.
    @Inject(method = "setPostProcessor", at = @At("HEAD"), cancellable = true, require = 0)
    private void necrozd$hideNauseaAndBlindnessShader(Identifier processor, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;

        boolean hideNausea = MixinHelper.isSettingEnabled("no_render", "nausea")
                && client.player.hasStatusEffect(StatusEffects.NAUSEA);
        boolean hideBlindness = MixinHelper.isSettingEnabled("no_render", "blindness")
                && client.player.hasStatusEffect(StatusEffects.BLINDNESS);
        if (hideNausea || hideBlindness) ci.cancel();
    }
}
