package com.necrozd.client.mixin;

import com.necrozd.client.util.MixinHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps fluid detection intact while suppressing the local player's fluid flow push. */
@Mixin(Entity.class)
public abstract class EntityFluidPushMixin {

    @Inject(method = "updateMovementInFluid", at = @At("HEAD"), cancellable = true)
    private void necrozd$cancelFluidPush(CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null && client.world != null && client.player == (Object) this
                && MixinHelper.isSettingEnabled("no_push", "fluids")) {
            // Return true to preserve the method's "inside fluid" result, but skip
            // its client-side current/flow velocity adjustment.
            cir.setReturnValue(true);
        }
    }
}
