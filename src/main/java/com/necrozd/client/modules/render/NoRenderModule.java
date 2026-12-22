package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;

/** Disables selected obstructive first-person and camera effects. */
public final class NoRenderModule extends Module {

    public NoRenderModule() {
        super("no_render", "No Render", "Без эффектов",
                "Hides first-person fire, dense fog, nausea/blindness visuals and camera shake.",
                "Убирает огонь от первого лица, густой туман, визуальные эффекты тошноты/слепоты и тряску.",
                ModuleCategory.RENDER, false);
        add(new BooleanSetting("fire", "First-person fire", "Огонь от первого лица",
                "Hide the fire overlay while burning.", "Скрывать огонь на экране при горении.", true));
        add(new BooleanSetting("camera_shake", "Damage/explosion shake", "Тряска от урона/взрыва",
                "Disable the vanilla hurt-camera tilt.", "Отключать наклон камеры при уроне.", true));
        add(new BooleanSetting("fog", "Dense fog", "Густой туман",
                "Reduce world fog, including effect-driven fog.", "Уменьшать туман мира, включая туман от эффектов.", true));
        add(new BooleanSetting("nausea", "Nausea", "Тошнота",
                "Hide nausea distortion while retaining the status effect.",
                "Убирать искажение от тошноты, сохраняя сам эффект.", true));
        add(new BooleanSetting("blindness", "Blindness", "Слепота",
                "Hide blindness-related render effects while retaining the status effect.",
                "Убирать визуальные эффекты слепоты, сохраняя сам эффект.", true));
        add(new BooleanSetting("water", "Water Overlay", "Водный оверлей",
                "Hide the underwater screen overlay.", "Скрывать водный оверлей.", false));
        add(new BooleanSetting("particles", "Particles", "Частицы",
                "Hide world particles.", "Скрывать частицы мира.", false));
        add(new BooleanSetting("overlays", "Screen Overlays", "Экранные оверлеи",
                "Hide all first-person screen overlays.", "Скрывать все экранные оверлеи от первого лица.", false));
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return;
        // Rendering changes are handled by lightweight mixins; no state to mutate here.
    }
}
