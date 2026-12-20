package com.necrozd.client.mixin;

import com.necrozd.client.util.MixinHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "No Push": only affects collisions involving the local player. */
@Mixin(Entity.class)
public class EntityPushMixin {
    @Inject(method = "pushAwayFrom", at = @At("HEAD"), cancellable = true)
    private void necrozd$cancelPush(Entity entity, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;
        Entity self = (Entity) (Object) this;
        if (self != client.player && entity != client.player) return;
        if (MixinHelper.isSettingEnabled("no_push", "entities")) ci.cancel();
    }

    @Inject(method = "pushOutOfBlocks", at = @At("HEAD"), cancellable = true)
    private void necrozd$cancelBlockPush(double x, double y, double z, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null && client.world != null && client.player == (Object) this
                && MixinHelper.isSettingEnabled("no_push", "blocks")) {
            ci.cancel();
        }
    }
}
