package com.necrozd.client.mixin;

import com.necrozd.client.modules.combat.CriticalsModule;
import com.necrozd.client.modules.misc.PanicModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs Criticals immediately before the normal client attack action. */
@Mixin(ClientPlayerInteractionManager.class)
public abstract class CriticalsAttackMixin {

    @Inject(method = "attackEntity(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/entity/Entity;)V",
            at = @At("HEAD"))
    private void necrozd$beforeAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (PanicModule.isPanicking() || client == null || client.player == null || client.world == null
                || player == null || target == null || player != client.player) {
            return;
        }
        CriticalsModule.onAttack(client);
    }
}
