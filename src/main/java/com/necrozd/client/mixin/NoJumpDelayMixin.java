package com.necrozd.client.mixin;

import com.necrozd.client.modules.movement.NoJumpDelayModule;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clears the local player's jump cooldown each tick when enabled. */
@Mixin(LivingEntity.class)
public abstract class NoJumpDelayMixin {

    @Shadow private int jumpingCooldown;

    @Inject(method = "tickMovement", at = @At("TAIL"))
    private void necrozd$noJumpDelay(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (NoJumpDelayModule.shouldApply(self)) {
            jumpingCooldown = 0;
        }
    }
}
