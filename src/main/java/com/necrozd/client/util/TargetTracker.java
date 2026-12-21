package com.necrozd.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/** Single shared target slot owned by the unified KillAura combat module. */
public final class TargetTracker {
    private static volatile LivingEntity target;

    private TargetTracker() {}

    public static void set(Entity entity) {
        target = entity instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    /** Legacy source-compatible alias used by the aura lifecycle. */
    public static void clearAura() {
        clear();
    }

    public static LivingEntity get() {
        LivingEntity current = target;
        if (current == null) return null;
        MinecraftClient client = MinecraftClient.getInstance();
        if (!current.isAlive() || (client != null && client.world != null
                && current.getWorld() != client.world)) {
            target = null;
            return null;
        }
        return current;
    }

    public static void clear() {
        target = null;
    }
}
