package com.necrozd.client.mixin;

import com.necrozd.client.modules.misc.DisablerModule;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * VulcanScaffold: шлёт фиктивные пакеты sprint/unsneak, чтобы сбить
 * проверки направления движения и скэффолда Vulcan.
 */
@Mixin(ClientPlayerEntity.class)
public class VulcanSprintMixin {

    private static int tickCounter;

    @Inject(method = "tick", at = @At("TAIL"))
    private void necrozd$vulcanScaffold(CallbackInfo ci) {
        if (!DisablerModule.vulcanScaffold) return;
        ClientPlayerEntity self = (ClientPlayerEntity) (Object) this;
        if (self.networkHandler == null) return;

        tickCounter++;
        if (tickCounter % 20 != 0) return; // раз в секунду

        // Отправляем фейковые пакеты смены спринта
        self.networkHandler.sendPacket(new ClientCommandC2SPacket(
                self, ClientCommandC2SPacket.Mode.START_SPRINTING));
        self.networkHandler.sendPacket(new ClientCommandC2SPacket(
                self, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
    }
}