package com.necrozd.client.mixin;

import net.minecraft.client.gui.screen.ChatInputSuggestor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Reserved hook for client command suggestions. It is intentionally NOT
 * registered in necrozd.mixins.json: the local '.' commands are documented in
 * .help, and replacing Brigadier suggestions needs a full adapter that is not
 * present in this build. Kept as a documented extension point only.
 */
@Mixin(ChatInputSuggestor.class)
public class ChatInputSuggestorMixin {
    @Inject(method = "refresh", at = @At("HEAD"))
    private void necrozd$refreshCommandSuggestions(CallbackInfo ci) {
        // No-op: see class javadoc. Register only together with a real adapter.
    }
}
