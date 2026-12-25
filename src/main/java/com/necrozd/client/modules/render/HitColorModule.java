package com.necrozd.client.modules.render;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

/** Tick-sampled damage flash. Rendering consumes only primitive ARGB snapshots. */
public final class HitColorModule extends Module {
    private static volatile boolean active;
    private static volatile int color = 0xFFFF5050;
    private static volatile int fadeTicks = 10;
    private static volatile int remainingTicks;
    private static float lastHealth = -1.0F;
    private static int lastHurtTime;

    private final NumberSetting red = add(NumberSetting.ofInt("red", "Red", "Красный",
            "Red channel of the damage tint.", "Красный канал цвета урона.", 255, 0, 255, ""));
    private final NumberSetting green = add(NumberSetting.ofInt("green", "Green", "Зелёный",
            "Green channel of the damage tint.", "Зелёный канал цвета урона.", 80, 0, 255, ""));
    private final NumberSetting blue = add(NumberSetting.ofInt("blue", "Blue", "Синий",
            "Blue channel of the damage tint.", "Синий канал цвета урона.", 80, 0, 255, ""));
    private final NumberSetting duration = add(NumberSetting.ofInt("fade_ticks", "Fade Ticks", "Затухание",
            "Damage tint duration in ticks.", "Длительность затухания в тиках.", 10, 1, 30, "t"));

    public HitColorModule() {
        super("hit_color", "Hit Color", "Цвет попадания",
                "Briefly tints ESP colors when an entity takes damage.",
                "Кратковременно меняет цвет ESP при получении урона.",
                ModuleCategory.RENDER, false);
    }

    @Override public void onEnable() { sync(); }
    @Override public void onDisable() { reset(); }
    @Override public void onShutdown() { reset(); }
    @Override public void onWorldChange() { reset(); }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) {
            reset();
            return;
        }
        sync();
        float health = client.player.getHealth();
        int hurtTime = client.player.hurtTime;
        if (lastHealth >= 0.0F && (health < lastHealth || hurtTime > lastHurtTime)) {
            remainingTicks = fadeTicks;
        } else if (remainingTicks > 0) {
            remainingTicks--;
        }
        lastHealth = health;
        lastHurtTime = hurtTime;
    }

    private void sync() {
        active = isEnabled();
        fadeTicks = Math.max(1, duration.getInt());
        color = 0xFF000000 | (red.getInt() << 16) | (green.getInt() << 8) | blue.getInt();
    }

    private static void reset() {
        active = false;
        remainingTicks = 0;
        lastHealth = -1.0F;
        lastHurtTime = 0;
    }

    /** Returns the base color unchanged unless the module is active and damage is recent. */
    public static int apply(Entity entity, int baseArgb) {
        if (!active || !(entity instanceof LivingEntity living)) return baseArgb;
        int ticks = living.hurtTime;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && entity == client.player && remainingTicks > ticks) {
            ticks = remainingTicks;
        }
        if (ticks <= 0) return baseArgb;
        float amount = Math.min(1.0F, ticks / (float) fadeTicks);
        int a = blend((baseArgb >>> 24) & 0xFF, 255, amount);
        int r = blend((baseArgb >>> 16) & 0xFF, (color >>> 16) & 0xFF, amount);
        int g = blend((baseArgb >>> 8) & 0xFF, (color >>> 8) & 0xFF, amount);
        int b = blend(baseArgb & 0xFF, color & 0xFF, amount);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int blend(int from, int to, float amount) {
        return (int) (from + (to - from) * amount + 0.5F);
    }
}
