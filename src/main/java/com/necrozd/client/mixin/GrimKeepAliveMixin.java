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

import java.util.concurrent.atomic.AtomicLong;

/** Thread-safe profile timing state for the optional keep-alive hook. */
@Mixin(ClientCommonNetworkHandler.class)
public abstract class GrimKeepAliveMixin {
    @Unique
    private static final AtomicLong NECROZD_LAST_KEEP_ALIVE = new AtomicLong();

    @Inject(method = "onKeepAlive(Lnet/minecraft/network/packet/s2c/common/KeepAliveS2CPacket;)V",
            at = @At("HEAD"), cancellable = true)
    private void necrozd$delayKeepAlive(KeepAliveS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (PanicModule.isPanicking() || client == null || !DisablerModule.grimSpectate) {
            NECROZD_LAST_KEEP_ALIVE.set(0L);
            return;
        }

        long now = System.currentTimeMillis();
        long previous = NECROZD_LAST_KEEP_ALIVE.getAndSet(now);
        if (previous != 0L && now - previous < 400L) ci.cancel();
    }
}
