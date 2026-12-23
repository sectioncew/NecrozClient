package com.necrozd.client.mixin;

import com.necrozd.client.modules.misc.PanicModule;
import com.necrozd.client.modules.player.ItemScrollerModule;
import com.necrozd.client.util.InventoryActionGuard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Input interception for ItemScroller; vanilla behavior is preserved when the module is off. */
@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {
    @Inject(method = "removed()V", at = @At("TAIL"))
    private void necrozd$releaseInventoryReservation(CallbackInfo ci) {
        InventoryActionGuard.reset();
    }

    @Shadow protected ScreenHandler handler;
    @Shadow protected abstract Slot getSlotAt(double x, double y);

    @Inject(method = "mouseScrolled(DDDD)Z", at = @At("HEAD"), cancellable = true)
    private void necrozd$itemScrollerWheel(double mouseX, double mouseY,
                                           double horizontalAmount, double verticalAmount,
                                           CallbackInfoReturnable<Boolean> cir) {
        if (PanicModule.isPanicking() || verticalAmount == 0.0D) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (ItemScrollerModule.quickMove(client, handler, getSlotAt(mouseX, mouseY))) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseClicked(DDI)Z", at = @At("HEAD"), cancellable = true)
    private void necrozd$itemScrollerShiftClick(double mouseX, double mouseY, int button,
                                                 CallbackInfoReturnable<Boolean> cir) {
        if (button != 0 || !net.minecraft.client.gui.screen.Screen.hasShiftDown()
                || PanicModule.isPanicking()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (ItemScrollerModule.quickMove(client, handler, getSlotAt(mouseX, mouseY))) {
            cir.setReturnValue(true);
        }
    }
}
