package com.necrozd.client.mixin;

import com.necrozd.client.modules.misc.FlagDetectorModule;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class FlagDetectorPacketMixin {
    @Inject(method="onPlayerPositionLook", at=@At("HEAD"))
    private void necrozd$positionCorrection(PlayerPositionLookS2CPacket packet, CallbackInfo ci) {
        FlagDetectorModule.onServerCorrection();
    }
}
