package com.necrozd.client.mixin;

import com.necrozd.client.modules.render.ItemPhysicsModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds a smooth, client-only spin offset to dropped item rendering. */
@Mixin(ItemEntity.class)
public abstract class ItemPhysicsMixin {

    @Shadow private int itemAge;

    @Inject(method = "getItemAge", at = @At("HEAD"), cancellable = true)
    private void necrozd$spin(CallbackInfoReturnable<Integer> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;
        if (ItemPhysicsModule.isActive()) {
            cir.setReturnValue(itemAge + ItemPhysicsModule.spinOffset());
        }
    }
}
