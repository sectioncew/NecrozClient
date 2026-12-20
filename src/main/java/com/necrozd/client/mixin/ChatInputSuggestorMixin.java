package com.necrozd.client.mixin;

import com.necrozd.client.command.CommandManager;
import net.minecraft.client.gui.screen.ChatInputSuggestor;
import net.minecraft.client.gui.widget.TextFieldWidget;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tab completion for the local dot-command namespace. */
@Mixin(ChatInputSuggestor.class)
public abstract class ChatInputSuggestorMixin {
    @Shadow
    @Final
    private TextFieldWidget textField;

    @Inject(method = "keyPressed(III)Z", at = @At("HEAD"), cancellable = true)
    private void necrozd$completeLocalCommand(int keyCode, int scanCode, int modifiers,
                                               CallbackInfoReturnable<Boolean> cir) {
        if (keyCode != GLFW.GLFW_KEY_TAB || textField == null) return;
        String current = textField.getText();
        String completion = CommandManager.complete(current);
        if (completion == null || completion.equals(current)) return;
        textField.setText(completion);
        cir.setReturnValue(true);
    }
}
