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

/** Packet payloads are handed to the main client thread before touching render caches. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class StorageBlockPacketMixin {
    @Inject(method = "onBlockUpdate(Lnet/minecraft/network/packet/s2c/play/BlockUpdateS2CPacket;)V",
            at = @At("HEAD"))
    private void necrozd$blockUpdate(BlockUpdateS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || packet == null) return;
        if (!client.isOnThread()) {
            client.execute(() -> necrozd$applyBlockUpdate(client, packet));
            return;
        }
        necrozd$applyBlockUpdate(client, packet);
    }

    @Inject(method = "onChunkDeltaUpdate(Lnet/minecraft/network/packet/s2c/play/ChunkDeltaUpdateS2CPacket;)V",
            at = @At("HEAD"))
    private void necrozd$chunkDelta(ChunkDeltaUpdateS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || packet == null) return;
        if (!client.isOnThread()) {
            client.execute(() -> necrozd$applyChunkDelta(client, packet));
            return;
        }
        necrozd$applyChunkDelta(client, packet);
    }

    private static void necrozd$applyBlockUpdate(MinecraftClient client, BlockUpdateS2CPacket packet) {
        if (PanicModule.isPanicking() || client.player == null || client.world == null) return;
        StorageEspModule.onBlockUpdate(packet.getPos(), packet.getState());
    }

    private static void necrozd$applyChunkDelta(MinecraftClient client, ChunkDeltaUpdateS2CPacket packet) {
        if (PanicModule.isPanicking() || client.player == null || client.world == null) return;
        packet.visitUpdates(StorageEspModule::onBlockUpdate);
    }
}
