package com.necrozd.client.mixin;

import com.necrozd.client.util.TpsCounter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds vanilla time-update packets into the HUD TPS sampler. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class TpsMixin {

    @Inject(method = "onWorldTimeUpdate", at = @At("HEAD"))
    private void necrozd$sampleTps(WorldTimeUpdateS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;
        TpsCounter.INSTANCE.onTimeUpdate(packet);
    }
}
