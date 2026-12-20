package com.necrozd.client.mixin;

import com.necrozd.client.modules.player.FastPlaceModule;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the vanilla item-use cooldown at zero while Fast Place is active. */
@Mixin(MinecraftClient.class)
public abstract class FastPlaceMixin {

    @Shadow private int itemUseCooldown;

    @Inject(method = "tick", at = @At("TAIL"))
    private void necrozd$fastPlace(CallbackInfo ci) {
        MinecraftClient client = (MinecraftClient) (Object) this;
        if (client.player != null && client.world != null && FastPlaceModule.shouldApply(client)) {
            itemUseCooldown = 0;
        }
    }
}
