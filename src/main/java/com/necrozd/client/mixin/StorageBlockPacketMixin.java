package com.necrozd.client.mixin;
import com.necrozd.client.modules.render.StorageEspModule;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ChunkDeltaUpdateS2CPacket;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Hooks server block deltas to refresh the nearby Storage ESP scan promptly. */
@Mixin(ClientPlayNetworkHandler.class)
public abstract class StorageBlockPacketMixin {
 @Inject(method="onBlockUpdate(Lnet/minecraft/network/packet/s2c/play/BlockUpdateS2CPacket;)V",at=@At("HEAD"))
 private void necrozd$blockUpdate(BlockUpdateS2CPacket packet,CallbackInfo ci){StorageEspModule.onBlockUpdate(packet.getPos(),packet.getState());}
 @Inject(method="onChunkDeltaUpdate(Lnet/minecraft/network/packet/s2c/play/ChunkDeltaUpdateS2CPacket;)V",at=@At("HEAD"))
 private void necrozd$chunkDelta(ChunkDeltaUpdateS2CPacket packet,CallbackInfo ci){packet.visitUpdates(StorageEspModule::onBlockUpdate);}
}