package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

/** Center-anchored crosshair. Uses only primitive DrawContext fills in the HUD hot path. */
public final class CrosshairModule extends Module {
    private static final int COLOR = 0xFFE7DDE4;
    private static final int OUTLINE = 0xB9000000;

    private final NumberSetting size = add(NumberSetting.ofInt(
            "size", "Length", "Длина", "Length of each crosshair arm.", "Длина каждой линии прицела.",
            5, 2, 12, "px"));
    private final NumberSetting gap = add(NumberSetting.ofInt(
            "gap", "Gap", "Зазор", "Distance from the center.", "Расстояние от центра.",
            3, 0, 10, "px"));
    private final NumberSetting thickness = add(NumberSetting.ofInt(
            "thickness", "Thickness", "Толщина", "Crosshair line thickness.", "Толщина линий прицела.",
            2, 1, 4, "px"));
    private final BooleanSetting dynamic = add(new BooleanSetting(
            "dynamic", "Dynamic Gap", "Динамический зазор",
            "Expands slightly while moving.", "Немного увеличивает зазор при движении.", true));
    private final BooleanSetting centerDot = add(new BooleanSetting(
            "center_dot", "Center Dot", "Центральная точка",
            "Draw a small center dot.", "Рисовать точку в центре.", false));

    public CrosshairModule() {
        super("crosshair", "Crosshair", "Прицел",
                "Minimal center-anchored dynamic crosshair.",
                "Минималистичный динамический прицел по центру экрана.",
                ModuleCategory.HUD, false);
    }

    @Override
    public void onRender(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null || context == null) return;

        int arm = size.getInt();
        int line = thickness.getInt();
        int spacing = gap.getInt();
        if (dynamic.get()) {
            double speed = client.player.getVelocity().horizontalLength();
            spacing += Math.min(4, (int) (speed * 22.0D));
        }

        int cx = context.getScaledWindowWidth() / 2;
        int cy = context.getScaledWindowHeight() / 2;
        int half = line / 2;
        int color = COLOR;

        // A one-pixel dark underlay keeps the reticle readable over bright scenes.
        fillCross(context, cx, cy, arm, spacing, line, OUTLINE, half, 1);
        fillCross(context, cx, cy, arm, spacing, line, color, half, 0);
        if (centerDot.get()) {
            context.fill(cx - 1, cy - 1, cx + 2, cy + 2, OUTLINE);
            context.fill(cx, cy, cx + 1, cy + 1, color);
        }
    }

    private static void fillCross(DrawContext context, int cx, int cy, int arm, int gap,
                                  int thickness, int color, int half, int expand) {
        int start = gap + expand;
        int end = gap + arm + expand;
        int t = thickness + expand * 2;
        context.fill(cx - end, cy - half - expand, cx - start, cy - half - expand + t, color);
        context.fill(cx + start, cy - half - expand, cx + end, cy - half - expand + t, color);
        context.fill(cx - half - expand, cy - end, cx - half - expand + t, cy - start, color);
        context.fill(cx - half - expand, cy + start, cx - half - expand + t, cy + end, color);
    }
}
