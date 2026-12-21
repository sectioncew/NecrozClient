package com.necrozd.client.modules.combat;

import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.math.Box;

/** Grounded attack critical timing with collision-checked packet and mini-jump modes. */
public final class CriticalsModule extends Module {
    private final ModeSetting mode = add(new ModeSetting("mode", "Mode", "Режим",
            "Packet sends a short airborne movement pair; MiniJump uses a collision-checked jump.",
            "Packet отправляет короткую последовательность движения; MiniJump проверяет место над головой.",
            0, "Packet", "MiniJump"));

    public CriticalsModule() {
        super("criticals", "Criticals", "Критические удары",
                "Prepares grounded attacks for critical-hit conditions.",
                "Подготавливает атаки с земли для критического удара.",
                ModuleCategory.COMBAT, false);
    }

    /** Invoked immediately before the vanilla attack packet is sent. */
    public static void onAttack(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || client.getNetworkHandler() == null) return;
        Module module = com.necrozd.client.NecrozDLCClient.MODULES.byId("criticals");
        if (!(module instanceof CriticalsModule criticals) || !criticals.isEnabled()) return;
        ClientPlayerEntity player = client.player;
        if (!player.isOnGround() || player.isTouchingWater() || player.isSubmergedInWater()
                || player.isClimbing() || player.hasVehicle() || player.isFallFlying()) return;

        if (criticals.mode.is("MiniJump")) {
            Box headroom = player.getBoundingBox().offset(0.0D, 0.42D, 0.0D);
            if (client.world.isSpaceEmpty(player, headroom)) player.jump();
            return;
        }

        // Do not attempt packet criticals when the player cannot safely rise by the small offset.
        Box packetSpace = player.getBoundingBox().offset(0.0D, 0.0625D, 0.0D);
        if (!client.world.isSpaceEmpty(player, packetSpace)) return;

        boolean sprinting = player.isSprinting();
        if (sprinting) {
            client.getNetworkHandler().sendPacket(
                    new ClientCommandC2SPacket(player, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
        }
        double x = player.getX(), y = player.getY(), z = player.getZ();
        client.getNetworkHandler().sendPacket(
                new PlayerMoveC2SPacket.PositionAndOnGround(x, y + 0.0625D, z, false, player.horizontalCollision));
        client.getNetworkHandler().sendPacket(
                new PlayerMoveC2SPacket.PositionAndOnGround(x, y, z, false, player.horizontalCollision));
        if (sprinting) {
            client.getNetworkHandler().sendPacket(
                    new ClientCommandC2SPacket(player, ClientCommandC2SPacket.Mode.START_SPRINTING));
        }
    }
}
