package com.necrozd.client.mixin;

import com.necrozd.client.modules.render.KillEffectsModule;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class KillEffectsMixin {
    @Inject(method="onEntityStatus",at=@At("TAIL"))
    private void necrozd$killEffects(EntityStatusS2CPacket packet,CallbackInfo ci){
        Entity entity=packet.getEntity(((ClientPlayNetworkHandler)(Object)this).getWorld());
        if(entity!=null)KillEffectsModule.onEntityStatus(entity,packet.getStatus());
    }
}
