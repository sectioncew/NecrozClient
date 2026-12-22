package com.necrozd.client.mixin;

import com.necrozd.client.util.TpsCounter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Feeds world-time samples into the HUD sampler on the client thread. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class TpsMixin {
    @Inject(method = "onWorldTimeUpdate", at = @At("HEAD"))
    private void necrozd$sampleTps(WorldTimeUpdateS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || packet == null) return;
        if (!client.isOnThread()) {
            client.execute(() -> TpsCounter.INSTANCE.onTimeUpdate(packet));
            return;
        }
        if (client.player == null || client.world == null) return;
        TpsCounter.INSTANCE.onTimeUpdate(packet);
    }
}
