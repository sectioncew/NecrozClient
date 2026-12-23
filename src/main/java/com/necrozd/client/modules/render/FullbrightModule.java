package com.necrozd.client.modules.render;

import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import org.lwjgl.glfw.GLFW;

/**
 * Client-side night vision. A server-provided effect is never overwritten or removed.
 * Duration stays above the vanilla flicker threshold (200 ticks).
 */
public final class FullbrightModule extends Module {

    private static final int REFRESH_BELOW_TICKS = 240;

    private final KeySetting key = add(new KeySetting(
            "key", "Toggle Key", "Клавиша переключения",
            "Key to toggle this module.", "Клавиша для переключения модуля.",
            GLFW.GLFW_KEY_F9
    ));

    private final NumberSetting duration = add(NumberSetting.ofInt(
            "duration", "Effect duration", "Длительность",
            "Refresh window in seconds. Kept above 20s to avoid vanilla flicker.",
            "Окно обновления в секундах. Не ниже 20с, чтобы не было мерцания.", 30, 20, 60, "s"));

    private boolean appliedByUs;

    public FullbrightModule() {
        super("fullbright", "Fullbright", "Полная яркость",
                "Applies night vision for better visibility in dark areas.",
                "Накладывает ночное зрение для видимости в темноте.",
                ModuleCategory.RENDER, false);
    }

    @Override
    public void onEnable() {
        appliedByUs = false;
    }

    @Override
    public void onDisable() {
        remove(MinecraftClient.getInstance());
    }

    @Override
    public void onShutdown() {
        remove(MinecraftClient.getInstance());
    }

    /** Called on disconnect so a stale flag never removes a new world's effect. */
    public void onWorldChange() {
        appliedByUs = false;
    }

    private void remove(MinecraftClient client) {
        if (appliedByUs && client != null && client.player != null) {
            client.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }
        appliedByUs = false;
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return;
        ClientPlayerEntity player = client.player;
        if (player == null) {
            return;
        }
        int ticks = duration.getInt() * 20;
        StatusEffectInstance current = player.getStatusEffect(StatusEffects.NIGHT_VISION);

        if (current == null) {
            player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.NIGHT_VISION, ticks, 0, false, false, false));
            appliedByUs = true;
        } else if (appliedByUs && current.getDuration() < REFRESH_BELOW_TICKS) {
            player.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.NIGHT_VISION, ticks, 0, false, false, false));
        }
    }
}
