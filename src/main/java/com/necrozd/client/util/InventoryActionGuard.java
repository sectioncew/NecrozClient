package com.necrozd.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;

/**
 * Coordinates automated inventory and item-use actions on the client tick.
 * A single action owner may reserve a tick; multi-packet slot transactions
 * remain atomic from the modules' perspective after acquiring the reservation.
 */
public final class InventoryActionGuard {
    private static ClientPlayerEntity lastPlayer;
    private static ClientWorld lastWorld;
    private static int lastActionAge = Integer.MIN_VALUE;
    private static int blockedActionAge = Integer.MIN_VALUE;

    private InventoryActionGuard() {
    }

    /**
     * Reserves the current player tick for one inventory transaction or item use.
     * Eating, drinking and drawing a bow always take precedence over automation.
     */
    public static boolean tryAcquire(MinecraftClient client) {
        return tryAcquire(client, false);
    }

    public static boolean tryAcquire(MinecraftClient client, boolean allowWhileMoving) {
        if (client == null || client.player == null || client.world == null
                || client.interactionManager == null) {
            return false;
        }
        ClientPlayerEntity player = client.player;
        if (player.isUsingItem() || !player.isAlive()) return false;
        // Avoid racing user movement with automated slot/container transactions.
        if (!allowWhileMoving && (Math.abs(player.forwardSpeed) > 0.01F || Math.abs(player.sidewaysSpeed) > 0.01F)) return false;
        if (lastPlayer != player || lastWorld != client.world) {
            lastPlayer = player;
            lastWorld = client.world;
            lastActionAge = Integer.MIN_VALUE;
            blockedActionAge = Integer.MIN_VALUE;
        }
        if (lastActionAge == player.age || blockedActionAge == player.age) {
            return false;
        }
        lastActionAge = player.age;
        return true;
    }

    /** Marks user/combat packets that must take precedence over automation in this tick. */
    public static void recordPacket(Packet<?> packet) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || packet == null) return;
        if (!client.isOnThread()) {
            client.execute(() -> recordPacket(packet));
            return;
        }
        if (client.player == null || client.world == null) return;
        if (packet instanceof ClickSlotC2SPacket || packet instanceof PlayerInteractEntityC2SPacket) {
            blockedActionAge = client.player.age;
        }
    }

    /** Clears reservations after disconnects or world transitions. */
    public static void reset() {
        lastPlayer = null;
        lastWorld = null;
        lastActionAge = Integer.MIN_VALUE;
        blockedActionAge = Integer.MIN_VALUE;
    }
}
