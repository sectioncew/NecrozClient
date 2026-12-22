package com.necrozd.client.mixin;

import com.necrozd.client.modules.misc.FlagDetectorModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.ScreenHandlerSlotUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Defers packet-head side effects to the main client thread. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class FlagDetectorPacketMixin {
    @Inject(method = "onPlayerPositionLook", at = @At("HEAD"))
    private void necrozd$positionCorrection(PlayerPositionLookS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || packet == null) return;
        if (!client.isOnThread()) {
            client.execute(FlagDetectorModule::onServerCorrection);
            return;
        }
        if (client.player == null || client.world == null) return;
        FlagDetectorModule.onServerCorrection();
    }

    @Inject(method = "onScreenHandlerSlotUpdate", at = @At("HEAD"))
    private void necrozd$slotRevision(ScreenHandlerSlotUpdateS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || packet == null) return;
        if (!client.isOnThread()) {
            client.execute(() -> necrozd$checkSlotRevision(client, packet));
            return;
        }
        necrozd$checkSlotRevision(client, packet);
    }

    private static void necrozd$checkSlotRevision(MinecraftClient client, ScreenHandlerSlotUpdateS2CPacket packet) {
        if (client.player == null || client.world == null || client.currentScreen != null) return;
        if (client.player.currentScreenHandler != null && packet.getSyncId() == 0
                && packet.getRevision() < client.player.currentScreenHandler.getRevision()) {
            FlagDetectorModule.onSlotDesync();
        }
    }
}
