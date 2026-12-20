package com.necrozd.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/**
 * Shared combat target. Smooth Aim and Auto Trigger keep separate slots so one
 * module cannot wipe the other. {@link #get()} prefers aim, then trigger, then aura.
 */
public final class TargetTracker {

    private static volatile LivingEntity aim;
    private static volatile LivingEntity trigger;
    private static volatile LivingEntity aura;

    private TargetTracker() {}

    public static void setAim(Entity entity) {
        aim = living(entity);
    }

    public static void clearAim() {
        aim = null;
    }

    public static void setTrigger(Entity entity) {
        trigger = living(entity);
    }

    public static void clearTrigger() {
        trigger = null;
    }

    /** Aura slot used by NeuroAura. */
    public static void set(Entity entity) {
        aura = living(entity);
    }

    public static void clearAura() {
        aura = null;
    }

    public static LivingEntity get() {
        LivingEntity aimed = alive(aim);
        if (aimed != null) return aimed;
        LivingEntity focused = alive(trigger);
        if (focused != null) return focused;
        return alive(aura);
    }

    public static void clear() {
        aim = null;
        trigger = null;
        aura = null;
    }

    private static LivingEntity living(Entity entity) {
        if (entity instanceof LivingEntity living && living.isAlive()) return living;
        return null;
    }

    private static LivingEntity alive(LivingEntity entity) {
        if (entity == null) return null;
        MinecraftClient client = MinecraftClient.getInstance();
        if (!entity.isAlive() || (client != null && client.world != null && entity.getWorld() != client.world)) {
            if (entity == aim) aim = null;
            if (entity == trigger) trigger = null;
            if (entity == aura) aura = null;
            return null;
        }
        return entity;
    }
}
