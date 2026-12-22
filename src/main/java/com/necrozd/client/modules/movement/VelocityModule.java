package com.necrozd.client.modules.movement;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;

/** Applies either a post-hit jump reset or percentage-based client velocity scaling. */
public final class VelocityModule extends Module {

    public static volatile boolean velocityEnabled;
    public static volatile double horizontalPercent = 1.0D;
    public static volatile double verticalPercent = 1.0D;
    public static volatile boolean jumpReset;

    private final ModeSetting mode = add(new ModeSetting(
            "mode", "Mode", "Режим", "Knockback handling mode.", "Режим обработки отбрасывания.",
            0, "Percent", "JumpReset"));
    private final NumberSetting horizontal = add(NumberSetting.ofInt(
            "horizontal", "Horizontal", "Горизонталь",
            "Horizontal velocity retained (0% = cancel, 100% = vanilla).",
            "Сохраняемая горизонтальная скорость (0% = убрать, 100% = ваниль).",
            80, 0, 100, "%"));
    private final NumberSetting vertical = add(NumberSetting.ofInt(
            "vertical", "Vertical", "Вертикаль",
            "Vertical velocity retained (0% = cancel, 100% = vanilla).",
            "Сохраняемая вертикальная скорость (0% = убрать, 100% = ваниль).",
            80, 0, 100, "%"));
    private final BooleanSetting groundedOnly = add(new BooleanSetting(
            "grounded_only", "Grounded Only", "Только на земле",
            "Jump only when the hit is received while grounded.",
            "Прыгать только если удар получен на земле.", true));

    public VelocityModule() {
        super("velocity", "Velocity", "Отдача",
                "Uses JumpReset or percentage-based knockback reduction.",
                "Использует JumpReset или процентное уменьшение отбрасывания.",
                ModuleCategory.MOVEMENT, false);
    }

    @Override
    public void onEnable() {
        velocityEnabled = true;
        sync();
    }

    @Override
    public void onDisable() {
        velocityEnabled = false;
        horizontalPercent = 1.0D;
        verticalPercent = 1.0D;
        jumpReset = false;
    }

    @Override
    public void onShutdown() {
        velocityEnabled = false;
        horizontalPercent = 1.0D;
        verticalPercent = 1.0D;
        jumpReset = false;
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return;
        sync();
    }

    private void sync() {
        horizontalPercent = horizontal.getInt() / 100.0D;
        verticalPercent = vertical.getInt() / 100.0D;
        jumpReset = mode.is("JumpReset");
    }

    public static void onVelocityApplied(PlayerEntity player) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!velocityEnabled || client == null || client.player == null || client.world == null
                || player != client.player) return;
        if (jumpReset) {
            // The vanilla velocity has already been applied by the packet handler.
            if (player.isOnGround()) player.jump();
            return;
        }
        var velocity = player.getVelocity();
        player.setVelocity(velocity.x * horizontalPercent,
                velocity.y * verticalPercent, velocity.z * horizontalPercent);
    }
}
