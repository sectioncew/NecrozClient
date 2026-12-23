package com.necrozd.client.mixin;

import com.necrozd.client.modules.combat.CriticalsModule;
import com.necrozd.client.modules.player.FreecamModule;
import com.necrozd.client.modules.misc.PanicModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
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

/** Runs Criticals immediately before the normal client attack action. */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class CriticalsAttackMixin {

    @Inject(method = "attackEntity(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/entity/Entity;)V",
            at = @At("HEAD"))
    private void necrozd$beforeAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (FreecamModule.isActive()) {
            ci.cancel();
            return;
        }
        if (PanicModule.isPanicking() || client == null || client.player == null || client.world == null
                || player == null || target == null || player != client.player) {
            return;
        }
        CriticalsModule.onAttack(client);
    }
    @Inject(method = "interactItem", at = @At("HEAD"), cancellable = true)
    private void necrozd$blockFreecamItemUse(PlayerEntity player, Hand hand,
                                             org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<ActionResult> cir) {
        if (FreecamModule.isActive()) cir.setReturnValue(ActionResult.PASS);
    }

    @Inject(method = "interactBlock", at = @At("HEAD"), cancellable = true)
    private void necrozd$blockFreecamBlockUse(net.minecraft.client.network.ClientPlayerEntity player,
                                               Hand hand, BlockHitResult hit,
                                               org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<ActionResult> cir) {
        if (FreecamModule.isActive()) cir.setReturnValue(ActionResult.PASS);
    }

    @Inject(method = "interactEntity", at = @At("HEAD"), cancellable = true)
    private void necrozd$blockFreecamEntityUse(PlayerEntity player, Entity entity, Hand hand,
                                                org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<ActionResult> cir) {
        if (FreecamModule.isActive()) cir.setReturnValue(ActionResult.PASS);
    }

    @Inject(method = "interactEntityAtLocation", at = @At("HEAD"), cancellable = true)
    private void necrozd$blockFreecamEntityAtLocation(PlayerEntity player, Entity entity,
            EntityHitResult hit, Hand hand,
            org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<ActionResult> cir) {
        if (FreecamModule.isActive()) cir.setReturnValue(ActionResult.PASS);
    }

    @Inject(method = "attackBlock", at = @At("HEAD"), cancellable = true)
    private void necrozd$blockFreecamBlockAttack(BlockPos pos, Direction direction,
                                                  org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        if (FreecamModule.isActive()) cir.setReturnValue(false);
    }

}
