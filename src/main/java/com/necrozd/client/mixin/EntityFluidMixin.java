package com.necrozd.client.mixin;

import com.necrozd.client.util.MixinHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** "No Slow": ignore water slowdown for the local player only. */
@Mixin(Entity.class)
public class EntityFluidMixin {
    @Inject(method = "isTouchingWater", at = @At("HEAD"), cancellable = true)
    private void necrozd$noWaterSlow(CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;
        if ((Object) this != client.player) return;
        if (MixinHelper.isSettingEnabled("no_slow", "in_water")) {
            cir.setReturnValue(false);
        }
    }
}
