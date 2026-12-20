package com.necrozd.client.modules.hud;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.ClientPreferences;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.util.Easing;
import com.necrozd.client.util.HudDraw;
import com.necrozd.client.util.RenderUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/**
 * Keystrokes HUD: a compact glass block above the Hotbar with animated key
 * caps, a wide space bar and Shift/Ctrl rows.
 */
public final class KeystrokesModule extends Module {

    private static final int KEY = 20;
    private static final int GAP = 3;
    private static final int PAD = 5;
    private static final int BAR_HEIGHT = 15;

    private final BooleanSetting showSneak = add(new BooleanSetting(
            "show_sneak", "Show Sneak", "Приседание",
            "Show Shift key.", "Показывать клавишу приседания.", true));

    private final BooleanSetting showSprint = add(new BooleanSetting(
            "show_sprint", "Show Sprint", "Бег",
            "Show Ctrl key.", "Показывать клавишу бега.", true));

    private final BooleanSetting showJump = add(new BooleanSetting(
            "show_jump", "Show Jump", "Прыжок",
            "Show Space key.", "Показывать клавишу прыжка.", true));

    private final KeySetting key = add(new KeySetting(
            "key", "Toggle Key", "Клавиша переключения",
            "Key to toggle this module.", "Клавиша для переключения модуля.",
            GLFW.GLFW_KEY_F10
    ));

    private final Map<String, Float> press = new HashMap<>();
    private long lastFrameNs;

    public KeystrokesModule() {
        super("keystrokes", "Keystrokes", "Клавиши",
                "Shows movement key presses.", "Показывает нажатые клавиши движения.",
                ModuleCategory.HUD, false);
    }

    @Override
    public void onRender(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null || mc.options == null) return;

        Theme theme = ThemeManager.current();

        KeyBinding forward = mc.options.forwardKey;
        KeyBinding left = mc.options.leftKey;
        KeyBinding right = mc.options.rightKey;
        KeyBinding back = mc.options.backKey;
        KeyBinding jump = mc.options.jumpKey;
        KeyBinding sneak = mc.options.sneakKey;
        KeyBinding sprint = mc.options.sprintKey;
        KeyBinding attack = mc.options.attackKey;
        KeyBinding use = mc.options.useKey;

        int screenW = ctx.getScaledWindowWidth();
        int screenH = ctx.getScaledWindowHeight();

        int gridW = KEY * 3 + GAP * 2;
        int panelW = gridW + PAD * 2;
        int bodyH = KEY * 2 + GAP + BAR_HEIGHT + GAP
                + (showJump.get() ? BAR_HEIGHT + GAP : 0)
                + (showSneak.get() ? BAR_HEIGHT + GAP : 0)
                + (showSprint.get() ? BAR_HEIGHT + GAP : 0);
        int panelH = bodyH + PAD * 2;

        ClientPreferences prefs = ClientPreferences.get();
        float widgetScale = HudDraw.fitScale(prefs.hudScale("keystrokes"), panelW, panelH, screenW, screenH);
        int scaledWidth = Math.max(1, Math.round(panelW * widgetScale));
        int scaledHeight = Math.max(1, Math.round(panelH * widgetScale));
        int defaultX = 8;
        int defaultY = screenH - scaledHeight - 8;
        int x = prefs.hudX("keystrokes", defaultX, screenW, scaledWidth);
        int y = prefs.hudY("keystrokes", defaultY, screenH, scaledHeight);

        HudDraw.captureWidget(x, y, scaledWidth, scaledHeight);
        HudDraw.pushScale(ctx, x, y, widgetScale);
        HudDraw.panel(ctx, x, y, panelW, panelH, 76);

        long now = System.nanoTime();
        float delta = lastFrameNs == 0L ? 0.016f : Math.min(0.1f, (now - lastFrameNs) / 1_000_000_000.0f);
        lastFrameNs = now;
        int rowY = y + PAD;

        drawKey(ctx, x + PAD + KEY + GAP, rowY, KEY, KEY, "W",
                forward.isPressed(), theme, delta);
        rowY += KEY + GAP;

        drawKey(ctx, x + PAD, rowY, KEY, KEY, "A", left.isPressed(), theme, delta);
        drawKey(ctx, x + PAD + KEY + GAP, rowY, KEY, KEY, "S", back.isPressed(), theme, delta);
        drawKey(ctx, x + PAD + (KEY + GAP) * 2, rowY, KEY, KEY, "D", right.isPressed(), theme, delta);
        rowY += KEY + GAP;

        int mouseKeyW = (gridW - GAP) / 2;
        drawKey(ctx, x + PAD, rowY, mouseKeyW, BAR_HEIGHT, "LMB", attack.isPressed(), theme, delta);
        drawKey(ctx, x + PAD + mouseKeyW + GAP, rowY, mouseKeyW, BAR_HEIGHT,
                "RMB", use.isPressed(), theme, delta);
        rowY += BAR_HEIGHT + GAP;

        if (showJump.get()) {
            drawKey(ctx, x + PAD, rowY, gridW, BAR_HEIGHT, "SPACE", jump.isPressed(), theme, delta);
            rowY += BAR_HEIGHT + GAP;
        }
        if (showSneak.get()) {
            drawKey(ctx, x + PAD, rowY, gridW, BAR_HEIGHT, "SHIFT", sneak.isPressed(), theme, delta);
            rowY += BAR_HEIGHT + GAP;
        }
        if (showSprint.get()) {
            drawKey(ctx, x + PAD, rowY, gridW, BAR_HEIGHT, "CTRL", sprint.isPressed(), theme, delta);
        }
        HudDraw.popScale(ctx);
    }

    private void drawKey(DrawContext ctx, int x, int y, int width, int height, String label,
                         boolean pressed, Theme theme, float delta) {
        float current = press.getOrDefault(label, pressed ? 1f : 0f);
        float progress = Easing.smoothApproach(current, pressed ? 1f : 0f, delta * 18f);
        press.put(label, progress);

        int background = Easing.mixColor(
                RenderUtil.withAlpha(0xFF12121F, 225),
                theme.accentFrom, progress);
        int border = Easing.mixColor(
                RenderUtil.withAlpha(theme.border, 190),
                RenderUtil.withAlpha(0xFFFFFFFF, 230), progress);

        if (progress > 0.04f) {
            RenderUtil.roundedRect(ctx, x - 1, y - 1, width + 2, height + 2, 6,
                    RenderUtil.withAlpha(theme.accentFrom, Math.round(55 * progress)));
        }
        RenderUtil.roundedRectGradient(ctx, x, y, width, height, 5, background,
                Easing.mixColor(background, 0xFF000000, 0.28f));
        RenderUtil.roundedOutline(ctx, x, y, width, height, 5, 1, border);

        int highlight = Math.round(14 + progress * 70);
        RenderUtil.rect(ctx, x + 4, y + 1, Math.max(0, width - 8), 1,
                RenderUtil.withAlpha(0xFFFFFF, highlight));

        String text = HudDraw.trim(label, width - 6);
        int textX = x + (width - HudDraw.textWidth(text)) / 2;
        int textY = y + (height - HudDraw.textHeight()) / 2 + 1;
        int textColor = Easing.mixColor(
                RenderUtil.withAlpha(theme.text, 225),
                RenderUtil.withAlpha(0xFFFFFFFF, 255), progress);
        HudDraw.text(ctx, text, textX, textY, textColor, false);
    }
    @Override
    public void onDisable() {
        press.clear();
        lastFrameNs = 0L;
    }

}
