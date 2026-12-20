package com.necrozd.client.mixin;

import com.necrozd.client.modules.movement.VelocityModule;
import com.necrozd.client.util.MixinHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class PlayerVelocityMixin {

    @Inject(method = "onEntityVelocityUpdate", at = @At("TAIL"))
    private void necrozd$adjustVelocity(EntityVelocityUpdateS2CPacket packet, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null
                || packet.getEntityId() != client.player.getId()) return;
        if (MixinHelper.isEnabled("velocity", "antikb", "anti_knockback")) {
            VelocityModule.onVelocityApplied(client.player);
        }
    }
}
