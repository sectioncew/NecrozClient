package com.necrozd.client.mixin;

import com.necrozd.client.gui.ClickGuiScreen;
import com.necrozd.client.modules.movement.GuiMoveModule;
import com.necrozd.client.modules.player.FreecamModule;
import com.necrozd.client.util.RotationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Temporarily feeds movement keys to vanilla input while a supported GUI is open. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {

    @Shadow @Final private GameOptions settings;
    @Unique private static final PlayerInput NECROZD_NO_INPUT = new PlayerInput(false, false, false, false, false, false, false);

    @Unique private boolean necrozd$restoreKeys;
    @Unique private boolean necrozd$forward;
    @Unique private boolean necrozd$back;
    @Unique private boolean necrozd$left;
    @Unique private boolean necrozd$right;
    @Unique private boolean necrozd$jump;
    @Unique private boolean necrozd$sneak;
    @Unique private boolean necrozd$sprint;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void necrozd$isolateFreecamInput(CallbackInfo ci) {
        if (!FreecamModule.isActive()) return;
        necrozd$restoreKeys = false;
        necrozd$freezeMovementInput();
        ci.cancel();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void necrozd$enableGuiMovement(CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null
                || !GuiMoveModule.shouldApply(client) || client.getWindow() == null) return;

        long window = client.getWindow().getHandle();

        necrozd$forward = settings.forwardKey.isPressed();
        necrozd$back = settings.backKey.isPressed();
        necrozd$left = settings.leftKey.isPressed();
        necrozd$right = settings.rightKey.isPressed();
        necrozd$jump = settings.jumpKey.isPressed();
        necrozd$sneak = settings.sneakKey.isPressed();
        necrozd$sprint = settings.sprintKey.isPressed();
        necrozd$restoreKeys = true;

        setFromWindow(settings.forwardKey, window);
        setFromWindow(settings.backKey, window);
        setFromWindow(settings.leftKey, window);
        setFromWindow(settings.rightKey, window);
        setFromWindow(settings.jumpKey, window);
        setFromWindow(settings.sneakKey, window);
        setFromWindow(settings.sprintKey, window);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void necrozd$restoreGuiKeys(CallbackInfo ci) {
        if (!necrozd$restoreKeys) {
            if (FreecamModule.isActive()) { necrozd$freezeMovementInput(); return; }
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null && client.player != null) {
                RotationManager.correctMovement((net.minecraft.client.input.Input) (Object) this, client.player.getYaw());
            }
            return;
        }

        settings.forwardKey.setPressed(necrozd$forward);
        settings.backKey.setPressed(necrozd$back);
        settings.leftKey.setPressed(necrozd$left);
        settings.rightKey.setPressed(necrozd$right);
        settings.jumpKey.setPressed(necrozd$jump);
        settings.sneakKey.setPressed(necrozd$sneak);
        settings.sprintKey.setPressed(necrozd$sprint);
        necrozd$restoreKeys = false;
        if (FreecamModule.isActive()) { necrozd$freezeMovementInput(); return; }
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            RotationManager.correctMovement((net.minecraft.client.input.Input) (Object) this, client.player.getYaw());
        }
    }


    @Unique
    private void necrozd$freezeMovementInput() {
        net.minecraft.client.input.Input input = (net.minecraft.client.input.Input) (Object) this;
        input.movementForward = 0.0F;
        input.movementSideways = 0.0F;
        input.playerInput = NECROZD_NO_INPUT;
    }

    @Unique
    private static void setFromWindow(KeyBinding key, long window) {
        boolean pressed = false;
        for (int code = GLFW.GLFW_KEY_SPACE; code <= GLFW.GLFW_KEY_LAST; code++) {
            if (key.matchesKey(code, GLFW.glfwGetKeyScancode(code))
                    && GLFW.glfwGetKey(window, code) == GLFW.GLFW_PRESS) {
                pressed = true;
                break;
            }
        }
        key.setPressed(pressed);
    }
}