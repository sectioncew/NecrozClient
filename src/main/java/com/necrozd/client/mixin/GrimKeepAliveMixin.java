package com.necrozd.client.mixin;

import com.necrozd.client.modules.misc.DisablerModule;
import com.necrozd.client.modules.misc.PanicModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientCommonNetworkHandler;
import net.minecraft.network.packet.s2c.common.KeepAliveS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Server-profile hook; its timing state is discarded whenever the profile is inactive. */
@Mixin(ClientCommonNetworkHandler.class)
public abstract class GrimKeepAliveMixin {

    @Unique
    private static long necrozd$lastKeepAlive;

    @Inject(
            method = "onKeepAlive(Lnet/minecraft/network/packet/s2c/common/KeepAliveS2CPacket;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void necrozd$delayKeepAlive(KeepAliveS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (PanicModule.isPanicking() || client == null || client.player == null || client.world == null
                || !DisablerModule.grimSpectate) {
            necrozd$lastKeepAlive = 0L;
            return;
        }

        long now = System.currentTimeMillis();
        if (necrozd$lastKeepAlive != 0L && now - necrozd$lastKeepAlive < 400L) {
            necrozd$lastKeepAlive = now;
            ci.cancel();
            return;
        }
        necrozd$lastKeepAlive = now;
    }
}
