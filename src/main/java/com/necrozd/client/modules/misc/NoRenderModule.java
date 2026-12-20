package com.necrozd.client.modules.misc;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;

/** Render-filter options consumed by the client's overlay and camera mixin hooks. */
public final class NoRenderModule extends Module {

    private static volatile boolean hideHurtCam;
    private static volatile boolean hideFireOverlay;
    private static volatile boolean hideFog;
    private static volatile boolean hideStatusEffects;

    private final BooleanSetting hurtCam = add(new BooleanSetting(
            "hurt_cam", "Hurt Camera", "Тряска камеры",
            "Suppress the camera tilt caused by taking damage.",
            "Отключить наклон камеры при получении урона.", true));
    private final BooleanSetting fireOverlay = add(new BooleanSetting(
            "fire_overlay", "Fire Overlay", "Огонь на экране",
            "Hide the first-person fire overlay without changing fire damage.",
            "Скрыть огонь на экране, не отключая урон от огня.", true));
    private final BooleanSetting fog = add(new BooleanSetting(
            "fog", "Fog", "Туман",
            "Suppress dense world and status-effect fog.",
            "Отключить густой туман мира и эффектов.", false));
    private final BooleanSetting statusEffects = add(new BooleanSetting(
            "status_effects", "Nausea and Blindness", "Тошнота и слепота",
            "Hide nausea distortion and blindness darkening/fog.",
            "Скрыть искажение тошноты, затемнение и туман слепоты.", false));

    public NoRenderModule() {
        super("no_render", "No Render", "Без эффектов",
                "Hides selected first-person camera and screen effects.",
                "Отключает выбранные эффекты камеры и экрана.",
                ModuleCategory.MISC, false);
    }

    @Override
    public void onEnable() {
        sync();
    }

    @Override
    public void onTick(MinecraftClient client) {
        sync();
    }

    @Override
    public void onDisable() {
        hideHurtCam = false;
        hideFireOverlay = false;
        hideFog = false;
        hideStatusEffects = false;
    }

    @Override
    public void onShutdown() {
        onDisable();
    }

    private void sync() {
        boolean enabled = isEnabled();
        hideHurtCam = enabled && hurtCam.get();
        hideFireOverlay = enabled && fireOverlay.get();
        hideFog = enabled && fog.get();
        hideStatusEffects = enabled && statusEffects.get();
    }

    public static boolean suppressHurtCamera() {
        return hideHurtCam;
    }

    public static boolean suppressFireOverlay() {
        return hideFireOverlay;
    }

    public static boolean suppressFog() {
        return hideFog;
    }

    public static boolean suppressNauseaAndBlindness() {
        return hideStatusEffects;
    }
}
