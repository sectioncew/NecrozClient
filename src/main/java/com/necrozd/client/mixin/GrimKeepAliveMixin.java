package com.necrozd.client.mixin;

import com.necrozd.client.modules.misc.DisablerModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.network.packet.s2c.common.KeepAliveS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * GrimSpectate: задерживает ответ на keep-alive, чтобы Grim считал,
 * что игрок всё ещё в «spectate»-состоянии после смерти.
 */
@Mixin(ClientCommonNetworkHandler.class)
public class GrimKeepAliveMixin {

    @Unique
    private static long necrozd$lastKeepAlive;

    @Inject(
            method = "onKeepAlive(Lnet/minecraft/network/packet/s2c/common/KeepAliveS2CPacket;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void necrozd$delayKeepAlive(KeepAliveS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null
                || !DisablerModule.grimSpectate) return;
        long now = System.currentTimeMillis();
        if (now - necrozd$lastKeepAlive < 400L) {
            necrozd$lastKeepAlive = now;
            ci.cancel();
            return;
        }
        necrozd$lastKeepAlive = now;
    }
}