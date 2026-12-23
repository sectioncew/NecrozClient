package com.necrozd.client.mixin;

import com.necrozd.client.modules.player.FreecamModule;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents detached-camera clicks from producing actions for the stationary real player. */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class FreecamInteractionMixin {
    @Inject(method = "attackBlock", at = @At("HEAD"), cancellable = true)
    private void necrozd$blockFreecamBlockAttack(BlockPos pos, Direction direction,
                                                  CallbackInfoReturnable<Boolean> cir) {
        if (FreecamModule.isActive()) cir.setReturnValue(false);
    }

    @Inject(method = "updateBlockBreakingProgress", at = @At("HEAD"), cancellable = true)
    private void necrozd$blockFreecamBlockProgress(BlockPos pos, Direction direction,
                                                    CallbackInfoReturnable<Boolean> cir) {
        if (FreecamModule.isActive()) cir.setReturnValue(false);
    }

    @Inject(method = "breakBlock", at = @At("HEAD"), cancellable = true)
    private void necrozd$blockFreecamBlockBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (FreecamModule.isActive()) cir.setReturnValue(false);
    }

    @Inject(method = "attackEntity", at = @At("HEAD"), cancellable = true)
    private void necrozd$blockFreecamAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (FreecamModule.isActive()) ci.cancel();
    }

    @Inject(method = "interactEntity", at = @At("HEAD"), cancellable = true)
    private void necrozd$blockFreecamEntityInteract(PlayerEntity player, Entity target, Hand hand,
                                                     CallbackInfoReturnable<ActionResult> cir) {
        if (FreecamModule.isActive()) cir.setReturnValue(ActionResult.PASS);
    }

    @Inject(method = "interactEntityAtLocation", at = @At("HEAD"), cancellable = true)
    private void necrozd$blockFreecamEntityAtLocation(PlayerEntity player, Entity target,
            EntityHitResult hit, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        if (FreecamModule.isActive()) cir.setReturnValue(ActionResult.PASS);
    }

    @Inject(method = "interactBlock", at = @At("HEAD"), cancellable = true)
    private void necrozd$blockFreecamBlockInteract(ClientPlayerEntity player, Hand hand, BlockHitResult hit,
                                                    CallbackInfoReturnable<ActionResult> cir) {
        if (FreecamModule.isActive()) cir.setReturnValue(ActionResult.PASS);
    }

    @Inject(method = "interactItem", at = @At("HEAD"), cancellable = true)
    private void necrozd$blockFreecamItemUse(PlayerEntity player, Hand hand,
                                              CallbackInfoReturnable<ActionResult> cir) {
        if (FreecamModule.isActive()) cir.setReturnValue(ActionResult.PASS);
    }
}
