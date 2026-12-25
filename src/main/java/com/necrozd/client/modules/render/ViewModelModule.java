package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Arm;

/** Hand-aware first-person transforms. All render-facing values are tick snapshots. */
public final class ViewModelModule extends Module {
    private static volatile boolean active;
    private static volatile float offsetX;
    private static volatile float offsetY;
    private static volatile float scale = 1.0F;
    private static volatile float leftX;
    private static volatile float leftY;
    private static volatile float leftScale = 1.0F;
    private static volatile float rightX;
    private static volatile float rightY;
    private static volatile float rightScale = 1.0F;
    private static volatile float swingModifier = 1.0F;
    private static volatile float swayX;
    private static volatile float swayY;
    private static volatile boolean noEatWobble;
    private static volatile boolean freezeHandSway;
    private static volatile int pose;
    private static volatile int swayTick;

    // Legacy IDs are intentionally unchanged for config compatibility.
    private final NumberSetting x = add(NumberSetting.ofDouble("x", "Horizontal", "Горизонталь",
            "Moves both hands horizontally.", "Смещение обеих рук по горизонтали.", 0.0, -0.5, 0.5, 0.01, ""));
    private final NumberSetting y = add(NumberSetting.ofDouble("y", "Vertical", "Вертикаль",
            "Moves both hands vertically.", "Смещение обеих рук по вертикали.", 0.0, -0.5, 0.5, 0.01, ""));
    private final NumberSetting size = add(NumberSetting.ofDouble("scale", "Scale", "Масштаб",
            "Scale of held item models.", "Масштаб моделей предметов.", 1.0, 0.6, 1.5, 0.01, "x"));
    private final BooleanSetting swaySetting = add(new BooleanSetting("sway", "Sway", "Покачивание",
            "Add subtle tick-driven hand motion.", "Добавить лёгкое покачивание рук.", true));

    private final NumberSetting leftXSetting = add(NumberSetting.ofDouble("left_x", "Left X", "Левая X",
            "Additional left-hand horizontal offset.", "Дополнительное смещение левой руки по X.", 0.0, -0.5, 0.5, 0.01, ""));
    private final NumberSetting leftYSetting = add(NumberSetting.ofDouble("left_y", "Left Y", "Левая Y",
            "Additional left-hand vertical offset.", "Дополнительное смещение левой руки по Y.", 0.0, -0.5, 0.5, 0.01, ""));
    private final NumberSetting leftScaleSetting = add(NumberSetting.ofDouble("left_scale", "Left Scale", "Масштаб левой",
            "Left-hand model scale.", "Масштаб левой руки.", 1.0, 0.6, 1.5, 0.01, "x"));
    private final NumberSetting rightXSetting = add(NumberSetting.ofDouble("right_x", "Right X", "Правая X",
            "Additional right-hand horizontal offset.", "Дополнительное смещение правой руки по X.", 0.0, -0.5, 0.5, 0.01, ""));
    private final NumberSetting rightYSetting = add(NumberSetting.ofDouble("right_y", "Right Y", "Правая Y",
            "Additional right-hand vertical offset.", "Дополнительное смещение правой руки по Y.", 0.0, -0.5, 0.5, 0.01, ""));
    private final NumberSetting rightScaleSetting = add(NumberSetting.ofDouble("right_scale", "Right Scale", "Масштаб правой",
            "Right-hand model scale.", "Масштаб правой руки.", 1.0, 0.6, 1.5, 0.01, "x"));
    private final NumberSetting swingSetting = add(NumberSetting.ofDouble("swing_modifier", "Swing Modifier", "Модификатор замаха",
            "Scales the additional swing response.", "Масштабирует дополнительную реакцию на замах.", 1.0, 0.0, 2.0, 0.05, "x"));
    private final ModeSetting poseSetting = add(new ModeSetting("hmi_pose", "HMI Pose", "HMI-поза",
            "Select a compact first-person pose.", "Выбор компактной позы рук.", 0,
            "Vanilla", "HMI", "Reverse"));
    private final BooleanSetting noEatSetting = add(new BooleanSetting("no_eat_wobble", "No Eat Wobble", "Без покачивания еды",
            "Disable vanilla eat and drink hand wobble.", "Отключить покачивание руки при еде и питье.", false));
    private final BooleanSetting freezeSwaySetting = add(new BooleanSetting("freeze_hand_sway", "Freeze Hand Sway", "Заморозить движение руки",
            "Freeze vanilla swing offset animation.", "Заморозить стандартное смещение при замахе.", false));

    public ViewModelModule() {
        super("view_model", "View Model", "View Model",
                "Independent first-person hand transforms.", "Раздельная настройка положения рук.",
                ModuleCategory.RENDER, false);
    }

    @Override public void onEnable() { sync(); }
    @Override public void onDisable() { reset(); }
    @Override public void onShutdown() { reset(); }
    @Override public void onWorldChange() { reset(); }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) {
            active = false;
            swayX = swayY = 0.0F;
            return;
        }
        sync();
        if (swaySetting.get()) {
            swayTick = (swayTick + 1) & 4095;
            double phase = swayTick * 0.025D;
            swayX = (float) Math.sin(phase) * 0.006F;
            swayY = (float) Math.cos(phase * 1.2857142857D) * 0.008F;
        } else {
            swayX = swayY = 0.0F;
        }
    }

    private void sync() {
        active = isEnabled();
        offsetX = (float) x.get();
        offsetY = (float) y.get();
        scale = Math.max(0.1F, (float) size.get());
        leftX = (float) leftXSetting.get();
        leftY = (float) leftYSetting.get();
        leftScale = Math.max(0.1F, (float) leftScaleSetting.get());
        rightX = (float) rightXSetting.get();
        rightY = (float) rightYSetting.get();
        rightScale = Math.max(0.1F, (float) rightScaleSetting.get());
        swingModifier = (float) swingSetting.get();
        pose = poseSetting.getIndex();
        noEatWobble = noEatSetting.get();
        freezeHandSway = freezeSwaySetting.get();
    }

    private void reset() {
        active = false;
        swayX = swayY = 0.0F;
        swayTick = 0;
        noEatWobble = false;
        freezeHandSway = false;
    }

    public static boolean isActive() { return active; }
    public static boolean noEatWobble() { return active && noEatWobble; }
    public static boolean freezeHandSway() { return active && freezeHandSway; }

    public static float offsetX() { return offsetX + swayX; }
    public static float offsetY() { return offsetY + swayY; }
    public static float scale() { return scale; }

    public static float offsetX(Arm arm) {
        return offsetX + (arm == Arm.LEFT ? leftX : rightX) + swayX;
    }
    public static float offsetY(Arm arm) {
        return offsetY + (arm == Arm.LEFT ? leftY : rightY) + swayY;
    }
    public static float scale(Arm arm) {
        return scale * (arm == Arm.LEFT ? leftScale : rightScale);
    }
    public static float swingModifier() { return swingModifier; }
    public static int pose() { return pose; }
}
