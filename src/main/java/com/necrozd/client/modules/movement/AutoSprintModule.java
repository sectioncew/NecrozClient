package com.necrozd.client.modules.movement;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;

/** Requests ordinary vanilla sprint according to movement and safety options. */
public final class AutoSprintModule extends Module {

    private final BooleanSetting pauseOnUse = add(new BooleanSetting("pause_on_use",
            "Pause on Use", "Пауза при использовании",
            "Stops sprinting while using an item (eating, drinking, blocking).",
            "Останавливает бег при использовании предмета (еда, питьё, блок).", true));

    private final BooleanSetting onlyForward = add(new BooleanSetting("only_forward",
            "Only Forward", "Только вперёд",
            "Sprint only when moving forward; disable to sprint in any direction.",
            "Бежать только вперёд; отключите, чтобы бежать в любом направлении.", true));

    private final BooleanSetting allowInWater = add(new BooleanSetting("allow_in_water",
            "Allow in Water", "Разрешить в воде",
            "Allow sprinting while touching water.",
            "Разрешить бег при касании воды.", false));

    private final BooleanSetting pauseOnHunger = add(new BooleanSetting("pause_on_hunger",
            "Pause on Hunger", "Пауза при голоде",
            "Stop sprinting when the food level is too low to sprint.",
            "Останавливать бег, когда уровень сытости слишком низкий.", true));

    private final BooleanSetting pauseOnHurt = add(new BooleanSetting("pause_on_hurt",
            "Pause on Hurt", "Пауза после удара",
            "Stop sprinting while the player is taking damage.",
            "Останавливать бег при получении урона.", false));

    private boolean appliedSprint;
    private ClientPlayerEntity sprintOwner;

    public AutoSprintModule() {
        super("auto_sprint", "Auto Sprint", "Авто-бег",
                "Automatically sprints while moving, with configurable direction and safety checks.",
                "Автоматический бег с настройкой направления и условий остановки.",
                ModuleCategory.MOVEMENT, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) {
            appliedSprint = false;
            return;
        }
        ClientPlayerEntity player = client.player;
        if (player == null) {
            appliedSprint = false;
            return;
        }

        boolean movingForward = client.options.forwardKey.isPressed();
        boolean moving = movingForward || client.options.backKey.isPressed()
                || client.options.leftKey.isPressed() || client.options.rightKey.isPressed();
        boolean hasDirection = onlyForward.get() ? movingForward : moving;
        boolean lowHunger = pauseOnHunger.get() && player.getHungerManager().getFoodLevel() <= 6;
        boolean hurt = pauseOnHurt.get() && player.hurtTime > 0;
        boolean canSprint = hasDirection && !player.isSneaking()
                && !(pauseOnUse.get() && player.isUsingItem())
                && (allowInWater.get() || !player.isTouchingWater())
                && !player.horizontalCollision && !lowHunger && !hurt;

        if (canSprint && !player.isSprinting()) {
            player.setSprinting(true);
            sprintOwner = player;
            appliedSprint = true;
        } else if (!canSprint && appliedSprint) {
            player.setSprinting(false);
            sprintOwner = null;
            appliedSprint = false;
        }
    }

    @Override
    public void onWorldChange() {
        releaseOwnedSprint();
    }

    @Override
    public void onDisable() {
        releaseOwnedSprint();
    }

    private void releaseOwnedSprint() {
        // Keep the original player reference: onWorldChange may run after the
        // client has already switched to a new player/world instance.
        if (appliedSprint && sprintOwner != null && sprintOwner.isSprinting()) {
            sprintOwner.setSprinting(false);
        }
        sprintOwner = null;
        appliedSprint = false;
    }
}
