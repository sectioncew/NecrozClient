package com.necrozd.client.mixin;

import com.necrozd.client.util.RotationManager;
import net.minecraft.client.MinecraftClient;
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

    @Inject(method = "clipToSpace(F)F", at = @At("HEAD"), cancellable = true)\n    private void necrozd$disableCameraCollision(float desiredDistance,\n                                                org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Float> cir) {\n        if (com.necrozd.client.modules.render.CameraClipModule.isActive()) {\n            cir.setReturnValue(desiredDistance);\n        }\n    }\n\n    @Inject(method = "update", at = @At("TAIL"))
    private void necrozd$applySmoothAuraRotation(BlockView area, Entity focusedEntity, boolean thirdPerson,
                                                 boolean inverseView, float tickDelta, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null
                || focusedEntity != client.player) {
            return;
        }

        if (RotationManager.updateCameraRotation(client.player.getYaw(), client.player.getPitch())) {
            setRotation(RotationManager.cameraYaw(), RotationManager.cameraPitch());
        }
    }
}
