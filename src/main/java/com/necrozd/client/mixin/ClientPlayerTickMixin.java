package com.necrozd.client.mixin;

import com.necrozd.client.util.MixinHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** "No Slow": ignore the client-side slowdown while using an item. */
@Mixin(ClientPlayerEntity.class)
public class ClientPlayerTickMixin {
    @Inject(method = "isUsingItem", at = @At("HEAD"), cancellable = true)
    private void necrozd$noUsingItemSlow(CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;
        if ((Object) this != client.player) return;
        if (MixinHelper.isSettingEnabled("no_slow", "using_item")) {
            cir.setReturnValue(false);
        }
    }
}
