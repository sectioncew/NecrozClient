package com.necrozd.client.mixin;

import com.necrozd.client.gui.NecrozTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Routes the vanilla title screen into the responsive NecrozClient glass menu.
 *
 * <p>The custom screen is not a {@link TitleScreen}, so replacing every time the
 * vanilla screen initialises cannot loop. A per-instance flag only prevents a
 * second replacement from being queued for the same screen (resize/init).</p>
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {

    @Unique
    private boolean necrozd$replacementScheduled;

    @Inject(method = "init", at = @At("TAIL"))
    private void necrozd$replaceTitleScreen(CallbackInfo ci) {
        if (necrozd$replacementScheduled) return;
        necrozd$replacementScheduled = true;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        if (client.currentScreen instanceof NecrozTitleScreen) return;
        if (!(client.currentScreen instanceof TitleScreen)) return;

        client.execute(() -> {
            MinecraftClient current = MinecraftClient.getInstance();
            if (current != null && current.currentScreen == (Object) this\n                    && current.currentScreen instanceof TitleScreen) {
                current.setScreen(new NecrozTitleScreen());
            }
        });
    }
}
