package com.necrozd.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;

/**
 * Coordinates automated inventory and item-use actions on the client tick.
 * A single action owner may reserve a tick; multi-packet slot transactions
 * remain atomic from the modules' perspective after acquiring the reservation.
 */
public final class InventoryActionGuard {
    private static ClientPlayerEntity lastPlayer;
    private static ClientWorld lastWorld;
    private static int lastActionAge = Integer.MIN_VALUE;

    private InventoryActionGuard() {
    }

    /**
     * Reserves the current player tick for one inventory transaction or item use.
     * Eating, drinking and drawing a bow always take precedence over automation.
     */
    public static boolean tryAcquire(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || client.interactionManager == null) {
            return false;
        }
        ClientPlayerEntity player = client.player;
        if (player.isUsingItem() || player.isDead() || player.isRemoved()) {
            return false;
        }
        if (lastPlayer != player || lastWorld != client.world) {
            lastPlayer = player;
            lastWorld = client.world;
            lastActionAge = Integer.MIN_VALUE;
        }
        if (lastActionAge == player.age) {
            return false;
        }
        lastActionAge = player.age;
        return true;
    }

    /** Clears reservations after disconnects or world transitions. */
    public static void reset() {
        lastPlayer = null;
        lastWorld = null;
        lastActionAge = Integer.MIN_VALUE;
    }
}
