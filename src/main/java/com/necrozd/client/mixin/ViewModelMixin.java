package com.necrozd.client.mixin;

import com.necrozd.client.modules.render.ViewModelModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies configurable HUD-style transform around the held item model. */
@Mixin(HeldItemRenderer.class)
public abstract class ViewModelMixin {

    private static final String RENDER_ITEM =
            "renderItem(FLnet/minecraft/client/util/math/MatrixStack;"
                    + "Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;"
                    + "Lnet/minecraft/client/network/ClientPlayerEntity;I)V";

    @Unique private boolean necrozd$pushed;

    @Inject(method = RENDER_ITEM, at = @At("HEAD"))
    private void necrozd$push(float tickDelta, MatrixStack matrices,
                              VertexConsumerProvider.Immediate consumers,
                              ClientPlayerEntity player, int light, CallbackInfo ci) {
        necrozd$pushed = false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null || player != client.player
                || !ViewModelModule.isActive()) return;
        matrices.push();
        necrozd$pushed = true;
        matrices.translate(ViewModelModule.offsetX(), ViewModelModule.offsetY(), 0.0D);
        matrices.scale(ViewModelModule.scale(), ViewModelModule.scale(), 1.0F);
    }

    @Inject(method = RENDER_ITEM, at = @At("TAIL"))
    private void necrozd$pop(float tickDelta, MatrixStack matrices,
                             VertexConsumerProvider.Immediate consumers,
                             ClientPlayerEntity player, int light, CallbackInfo ci) {
        if (necrozd$pushed) {
            matrices.pop();
            necrozd$pushed = false;
        }
    }
}
