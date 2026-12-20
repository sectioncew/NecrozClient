package com.necrozd.client.mixin;

import com.necrozd.client.gui.PixelSpiderLilyRenderer;
import com.necrozd.client.util.Easing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.resource.ResourceReload;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * Replaces the vanilla Mojang/Microsoft splash with the NECROZDLC loading
 * screen: a dark animated background, an eye that opens with load progress
 * and a slim rounded progress bar.
 *
 * <p>The vanilla fade-out is kept: once the resource reload completes, the
 * scene fades to black over one second before the overlay is removed and the
 * title screen appears.</p>
 */
@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {

    private static final long FADE_IN_MS = 450L;
    private static final long FADE_OUT_MS = 1000L;

    @Shadow @Final private ResourceReload reload;
    @Shadow @Final private Consumer<Optional<Throwable>> exceptionHandler;
    @Shadow @Final private boolean reloading;
    @Shadow private float progress;
    @Shadow private long reloadCompleteTime;
    @Shadow private long reloadStartTime;

    @Unique private static final PixelSpiderLilyRenderer NECROZD$FLOWER = new PixelSpiderLilyRenderer();\n    @Unique private float necrozd$displayProgress;
    @Unique private long necrozd$lastFrameMs;

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("HEAD"), cancellable = true)
    private void necrozd$renderCustomSplash(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        long now = Util.getMeasuringTimeMs();

        if (necrozd$lastFrameMs == 0L) {
            necrozd$lastFrameMs = now;
        }
        float dt = Math.min(0.25f, (now - necrozd$lastFrameMs) / 1000.0f);
        necrozd$lastFrameMs = now;

        if (reloadStartTime == -1L) {
            reloadStartTime = now;
        }

        // Frame-rate independent progress smoothing.
        float rawProgress = reload.getProgress();
        float target = Float.isFinite(rawProgress)
                ? Easing.clamp01(rawProgress) : necrozd$displayProgress;
        necrozd$displayProgress += (target - necrozd$displayProgress) * Math.min(1.0f, dt * 7.0f);
        if (Math.abs(necrozd$displayProgress - target) < 0.0005f) {
            necrozd$displayProgress = target;
        }
        this.progress = necrozd$displayProgress;

        // Start fade-in.
        float fadeIn = Easing.clamp01((now - reloadStartTime) / (float) FADE_IN_MS);

        // Complete detection + fade-out. Vanilla's render() is responsible for
        // invoking exceptionHandler, which is what actually creates the title
        // screen. Since we cancel render(), the callback must be replicated
        // here, otherwise the overlay disappears and leaves a black screen.
        if (reloadCompleteTime == -1L && reload.isComplete()
                && (!reloading || now - reloadStartTime >= 1000L)) {
            try {
                reload.throwException();
                exceptionHandler.accept(Optional.empty());
            } catch (Throwable throwable) {
                exceptionHandler.accept(Optional.of(throwable));
            }
            reloadCompleteTime = now;
            MinecraftClient current = MinecraftClient.getInstance();
            if (current != null && current.currentScreen != null) {
                current.currentScreen.init(current,
                        context.getScaledWindowWidth(), context.getScaledWindowHeight());
            }
        }

        float fadeOut = 1.0f;
        if (reloadCompleteTime != -1L) {
            fadeOut = Easing.clamp01(1.0f - (now - reloadCompleteTime) / (float) FADE_OUT_MS);
            if (fadeOut <= 0.0f) {
                // Match vanilla behaviour: drop the overlay once faded out.
                client.setOverlay(null);
                ci.cancel();
                return;
            }
        }

        float fade = Easing.easeInOutSine(fadeIn) * Easing.easeInOutSine(fadeOut);

        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();

        StartupEye.INSTANCE.renderLoading(context, width, height, mouseX, mouseY,
                necrozd$displayProgress, fade);

        // Never let the vanilla red splash paint over our scene.
        ci.cancel();
    }
}
