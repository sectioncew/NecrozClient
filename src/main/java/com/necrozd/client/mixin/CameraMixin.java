package com.necrozd.client.mixin;

import com.necrozd.client.util.RotationManager;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void necrozd$applySmoothAuraRotation(BlockView area, Entity focusedEntity, boolean thirdPerson,
                                                 boolean inverseView, float tickDelta, CallbackInfo ci) {
        // Apply only for the local player's camera to avoid touching other camera contexts.
        net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc == null || mc.player == null || focusedEntity != mc.player) return;

        float[] rot = RotationManager.getCameraRotation(mc.player.getYaw(), mc.player.getPitch());
        if (rot != null) {
            this.setRotation(rot[0], rot[1]);
        }
    }
}
