package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;

/** Zeroes the vanilla damage tilt option; optionally disables view bobbing. Restores both. */
public final class NoHurtCamModule extends Module {

    private final BooleanSetting disableBobbing = add(new BooleanSetting(
            "disable_bobbing", "Disable view bobbing", "Отключить покачивание",
            "Also turns off the walking camera bob.",
            "Дополнительно выключает покачивание камеры при ходьбе.", false));

    private double originalTilt = Double.NaN;
    private boolean bobbingChanged;
    private boolean originalBobbing;

    public NoHurtCamModule() {
        super("no_hurt_cam", "No Hurt Cam", "Без тряски",
                "Disables camera shake when taking damage.",
                "Убирает тряску камеры при получении урона.",
                ModuleCategory.RENDER, false);
    }

    @Override
    public void onEnable() {
        originalTilt = Double.NaN;
        bobbingChanged = false;
    }

    @Override
    public void onDisable() {
        restore();
    }

    @Override
    public void onShutdown() {
        restore();
    }

    private void restore() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.options == null) {
            return;
        }
        if (!Double.isNaN(originalTilt)) {
            client.options.getDamageTiltStrength().setValue(originalTilt);
        }
        if (bobbingChanged) {
            client.options.getBobView().setValue(originalBobbing);
        }
        originalTilt = Double.NaN;
        bobbingChanged = false;
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return;
        if (client.options == null) {
            return;
        }
        double tilt = client.options.getDamageTiltStrength().getValue();
        if (Double.isNaN(originalTilt)) {
            originalTilt = tilt;
        }
        if (tilt != 0.0D) {
            client.options.getDamageTiltStrength().setValue(0.0D);
        }

        boolean bobbing = client.options.getBobView().getValue();
        if (disableBobbing.get()) {
            if (!bobbingChanged) {
                originalBobbing = bobbing;
                bobbingChanged = true;
            }
            if (bobbing) {
                client.options.getBobView().setValue(false);
            }
        } else if (bobbingChanged) {
            client.options.getBobView().setValue(originalBobbing);
            bobbingChanged = false;
        }
    }
}
