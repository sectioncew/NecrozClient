package com.necrozd.client.mixin;

import com.necrozd.client.util.MixinHelper;
import com.necrozd.client.util.RotationManager;
import com.necrozd.client.modules.player.FreecamModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client-side no-slow hook and silent rotation packet substitution. */
@Mixin(ClientPlayerEntity.class)
public class ClientPlayerTickMixin {
    @Unique
    private float necrozd$savedYaw;
    @Unique
    private float necrozd$savedPitch;
    @Unique
    private boolean necrozd$rotationApplied;

    @Inject(method = "isUsingItem", at = @At("HEAD"), cancellable = true)
    private void necrozd$noUsingItemSlow(CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;
        if ((Object) this != client.player) return;
        if (MixinHelper.isSettingEnabled("no_slow", "using_item")) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "tickMovement", at = @At("HEAD"), cancellable = true)
    private void necrozd$freezeLocalMovementDuringFreecam(CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (FreecamModule.isActive() && client != null && client.player == (Object) this) {
            ci.cancel();
        }
    }

    @Inject(method = "sendMovementPackets()V", at = @At("HEAD"), cancellable = true)
    private void necrozd$applyServerRotation(CallbackInfo ci) {
        ClientPlayerEntity player = (ClientPlayerEntity) (Object) this;
        MinecraftClient client = MinecraftClient.getInstance();
        if (FreecamModule.isActive() && client != null && client.player == player) {
            necrozd$rotationApplied = false;
            ci.cancel();
            return;
        }
        necrozd$rotationApplied = false;
        if (!RotationManager.preparePacketRotation(player.getYaw(), player.getPitch())) return;
        necrozd$savedYaw = player.getYaw();
        necrozd$savedPitch = player.getPitch();
        player.setYaw(RotationManager.serverYaw());
        player.setPitch(RotationManager.serverPitch());
        necrozd$rotationApplied = true;
    }

    @Inject(method = "sendMovementPackets()V", at = @At("RETURN"))
    private void necrozd$restoreCameraRotation(CallbackInfo ci) {
        if (!necrozd$rotationApplied) return;
        ClientPlayerEntity player = (ClientPlayerEntity) (Object) this;
        player.setYaw(necrozd$savedYaw);
        player.setPitch(necrozd$savedPitch);
        necrozd$rotationApplied = false;
    }
}
