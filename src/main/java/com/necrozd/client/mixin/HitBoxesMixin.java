package com.necrozd.client.mixin;

import com.necrozd.client.modules.combat.HitBoxesModule;
import com.necrozd.client.modules.combat.AntiBotModule;
import com.necrozd.client.social.SocialManager;
import com.necrozd.client.util.MixinHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class HitBoxesMixin {

    @Inject(method = "getBoundingBox", at = @At("RETURN"), cancellable = true)
    private void necrozd$expandBoundingBox(CallbackInfoReturnable<Box> cir) {
        if (!MixinHelper.isEnabled("hitboxes")) return;
        Entity entity = (Entity) (Object) this;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null
                || entity == null || entity == client.player) return;
        if (HitBoxesModule.playersOnly && !(entity instanceof PlayerEntity)) return;
        if (entity instanceof PlayerEntity target) {
            if (SocialManager.isFriend(target.getGameProfile().getName()) || AntiBotModule.isBot(target)) return;
            if (client.player.isTeammate(target)) return;
        }
        double amount = HitBoxesModule.expansion;
        if (amount > 0.0D) cir.setReturnValue(cir.getReturnValue().expand(amount));
    }
}
