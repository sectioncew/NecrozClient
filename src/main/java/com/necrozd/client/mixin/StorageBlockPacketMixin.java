package com.necrozd.client.mixin;

import com.necrozd.client.modules.misc.PanicModule;
import com.necrozd.client.modules.render.StorageEspModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Invalidates the RAM-only storage scan from client-thread block update packets. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class StorageBlockPacketMixin {

    @Inject(method = "onBlockUpdate(Lnet/minecraft/network/packet/s2c/play/BlockUpdateS2CPacket;)V",
            at = @At("HEAD"))
    private void necrozd$blockUpdate(BlockUpdateS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (PanicModule.isPanicking() || packet == null || client == null
                || client.player == null || client.world == null) {
            return;
        }
        StorageEspModule.onBlockUpdate(packet.getPos(), packet.getState());
    }

    @Inject(method = "onChunkDeltaUpdate(Lnet/minecraft/network/packet/s2c/play/ChunkDeltaUpdateS2CPacket;)V",
            at = @At("HEAD"))
    private void necrozd$chunkDelta(ChunkDeltaUpdateS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (PanicModule.isPanicking() || packet == null || client == null
                || client.player == null || client.world == null) {
            return;
        }
        packet.visitUpdates(StorageEspModule::onBlockUpdate);
    }
}
