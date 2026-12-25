package com.necrozd.client.mixin;

import com.necrozd.client.modules.render.ViewModelModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies transforms at the hand-aware renderer boundary and restores every push. */
@Mixin(HeldItemRenderer.class)
public abstract class ViewModelMixin {
    private static final String FIRST_PERSON =
            "renderFirstPersonItem(Lnet/minecraft/client/network/AbstractClientPlayerEntity;FF"
                    + "Lnet/minecraft/util/Hand;FLnet/minecraft/item/ItemStack;F"
                    + "Lnet/minecraft/client/util/math/MatrixStack;"
                    + "Lnet/minecraft/client/render/VertexConsumerProvider;I)V";
    private static final String ARM_HOLDING =
            "renderArmHoldingItem(Lnet/minecraft/client/util/math/MatrixStack;"
                    + "Lnet/minecraft/client/render/VertexConsumerProvider;IFFLnet/minecraft/util/Arm;)V";
    private static final String ARM =
            "renderArm(Lnet/minecraft/client/util/math/MatrixStack;"
                    + "Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/util/Arm;)V";
    private static final String EAT =
            "applyEatOrDrinkTransformation(Lnet/minecraft/client/util/math/MatrixStack;F"
                    + "Lnet/minecraft/util/Arm;Lnet/minecraft/item/ItemStack;"
                    + "Lnet/minecraft/entity/player/PlayerEntity;)V";
    private static final String SWING =
            "applySwingOffset(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/util/Arm;F)V";

    @Unique private boolean necrozd$itemPushed;
    @Unique private boolean necrozd$holdingArmPushed;
    @Unique private boolean necrozd$emptyArmPushed;

    @Inject(method = FIRST_PERSON, at = @At("HEAD"))
    private void necrozd$pushFirstPerson(AbstractClientPlayerEntity player, float tickDelta,
            float pitch, Hand hand, float swingProgress, ItemStack stack, float equipProgress,
            MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {
        necrozd$itemPushed = false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null
                || player != client.player || !ViewModelModule.isActive()) return;
        Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        necrozd$apply(matrices, arm, swingProgress);
        necrozd$itemPushed = true;
    }

    @Inject(method = FIRST_PERSON, at = @At("TAIL"))
    private void necrozd$popFirstPerson(AbstractClientPlayerEntity player, float tickDelta,
            float pitch, Hand hand, float swingProgress, ItemStack stack, float equipProgress,
            MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {
        if (necrozd$itemPushed) {
            matrices.pop();
            necrozd$itemPushed = false;
        }
    }

    @Inject(method = ARM_HOLDING, at = @At("HEAD"))
    private void necrozd$pushHoldingArm(MatrixStack matrices, VertexConsumerProvider consumers,
            int light, float equipProgress, float swingProgress, Arm arm, CallbackInfo ci) {
        necrozd$holdingArmPushed = false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (necrozd$itemPushed || client == null || client.player == null || client.world == null
                || !ViewModelModule.isActive()) return;
        necrozd$apply(matrices, arm, swingProgress);
        necrozd$holdingArmPushed = true;
    }

    @Inject(method = ARM_HOLDING, at = @At("TAIL"))
    private void necrozd$popHoldingArm(MatrixStack matrices, VertexConsumerProvider consumers,
            int light, float equipProgress, float swingProgress, Arm arm, CallbackInfo ci) {
        if (necrozd$holdingArmPushed) {
            matrices.pop();
            necrozd$holdingArmPushed = false;
        }
    }

    @Inject(method = ARM, at = @At("HEAD"))
    private void necrozd$pushEmptyArm(MatrixStack matrices, VertexConsumerProvider consumers,
            int light, Arm arm, CallbackInfo ci) {
        necrozd$emptyArmPushed = false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (necrozd$itemPushed || client == null || client.player == null || client.world == null
                || !ViewModelModule.isActive()) return;
        necrozd$apply(matrices, arm, 0.0F);
        necrozd$emptyArmPushed = true;
    }

    @Inject(method = ARM, at = @At("TAIL"))
    private void necrozd$popEmptyArm(MatrixStack matrices, VertexConsumerProvider consumers,
            int light, Arm arm, CallbackInfo ci) {
        if (necrozd$emptyArmPushed) {
            matrices.pop();
            necrozd$emptyArmPushed = false;
        }
    }

    @Inject(method = EAT, at = @At("HEAD"), cancellable = true)
    private void necrozd$disableEatWobble(MatrixStack matrices, float tickDelta, Arm arm,
            ItemStack stack, PlayerEntity player, CallbackInfo ci) {
        if (player != null && MinecraftClient.getInstance().player == player
                && ViewModelModule.noEatWobble()) ci.cancel();
    }

    @Inject(method = SWING, at = @At("HEAD"), cancellable = true)
    private void necrozd$freezeSwingOffset(MatrixStack matrices, Arm arm, float swingProgress,
            CallbackInfo ci) {
        if (ViewModelModule.freezeHandSway()) ci.cancel();
    }

    @Unique
    private static void necrozd$apply(MatrixStack matrices, Arm arm, float swingProgress) {
        matrices.push();
        float swing = swingProgress * ViewModelModule.swingModifier();
        matrices.translate(ViewModelModule.offsetX(arm),
                ViewModelModule.offsetY(arm) + swing * 0.012F, 0.0D);
        float scale = ViewModelModule.scale(arm);
        matrices.scale(scale, scale, 1.0F);
        int pose = ViewModelModule.pose();
        if (pose == 1) {
            matrices.translate(arm == Arm.LEFT ? -0.035D : 0.035D, -0.025D, -0.06D);
        } else if (pose == 2) {
            matrices.translate(arm == Arm.LEFT ? 0.035D : -0.035D, 0.015D, 0.04D);
        }
    }
}
