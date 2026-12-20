package com.necrozd.client.gui;

import com.necrozd.client.core.Module;
import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.util.Easing;
import net.minecraft.client.gui.DrawContext;

/**
 * One row in the module list. The row itself toggles the module; the arrow on
 * the right (or a right click) opens the settings inspector.
 */
public final class ModuleButton {

    private static final int ROW_HEIGHT = 26;
    private static final int ARROW_ZONE = 26;

    private final Module module;

    private float hover;
    private float enabled;
    private float selectedProgress;
    private float pressProgress;

    private int lastX;
    private int lastY;
    private int lastWidth;

    public ModuleButton(Module module) {
        this.module = module;
        this.enabled = module.isEnabled() ? 1.0F : 0.0F;
    }

    public Module module() {
        return module;
    }

    public int height() {
        return ROW_HEIGHT;
    }

    /** Drops the cached hitbox so rows scrolled out of view cannot be clicked. */
    public void clearHitbox() {
        lastX = Integer.MIN_VALUE;
        lastY = Integer.MIN_VALUE;
        lastWidth = 0;
    }

    public boolean contains(double mouseX, double mouseY) {
        return lastWidth > 0 && RenderUtil.inside(mouseX, mouseY, lastX, lastY, lastWidth, ROW_HEIGHT);
    }

    /** True when the cursor is over the small settings chevron. */
    public boolean settingsContains(double mouseX, double mouseY) {
        return RenderUtil.inside(mouseX, mouseY,
                lastX + lastWidth - ARROW_ZONE, lastY, ARROW_ZONE, ROW_HEIGHT);
    }

    public void render(DrawContext context, int x, int y, int width,
                       double mouseX, double mouseY, float delta, boolean selected) {
        lastX = x;
        lastY = y;
        lastWidth = width;

        boolean hovered = RenderUtil.inside(mouseX, mouseY, x, y, width, ROW_HEIGHT);
        hover = RenderUtil.approach(hover, hovered ? 1.0F : 0.0F, delta, 14.0F);
        enabled = RenderUtil.approach(enabled, module.isEnabled() ? 1.0F : 0.0F, delta, 10.0F);
        selectedProgress = RenderUtil.approach(selectedProgress, selected ? 1.0F : 0.0F, delta, 12.0F);
        pressProgress = RenderUtil.approach(pressProgress, 0.0F, delta, 20.0F);

        float easedHover = Easing.easeOutQuad(hover);
        float easedEnabled = Easing.easeOutCubic(enabled);
        float easedSelected = Easing.easeOutCubic(selectedProgress);
        float easedPress = Easing.easeOutQuad(pressProgress);

        Theme theme = ThemeManager.current();

        // Background with layered gradients
        float highlight = Math.max(easedHover * 0.08f, easedSelected * 0.14f) + easedEnabled * 0.06f;
        int top = RenderUtil.withAlpha(RenderUtil.lerpColor(theme.panelBg, theme.accentFrom, highlight + 0.015f), 235);
        int bottom = RenderUtil.withAlpha(RenderUtil.lerpColor(theme.panelBg, 0xFF000000, 0.45f), 240);
        RenderUtil.roundGradient(context, x, y, width, ROW_HEIGHT, 8, top, bottom);

        // Selected glow overlay
        if (easedSelected > 0.01f) {
            int selAlpha = Math.round(30 * easedSelected);
            RenderUtil.roundRect(context, x + 1, y + 1, width - 2, ROW_HEIGHT - 2, 7,
                    RenderUtil.withAlpha(theme.accentFrom, selAlpha));
        }

        // Enabled indicator bar (left side)
        if (easedEnabled > 0.01f) {
            float barProgress = Easing.easeOutBack(easedEnabled);
            int barH = Math.max(6, Math.round((ROW_HEIGHT - 10) * barProgress));
            int barY = y + (ROW_HEIGHT - barH) / 2;
            RenderUtil.roundRect(context, x + 3, barY, 3, barH, 1,
                    RenderUtil.withAlpha(theme.accentFrom, Math.round(235 * easedEnabled)));
            RenderUtil.roundRect(context, x + 3, barY, 3, barH, 1,
                    RenderUtil.withAlpha(theme.accentTo, Math.round(90 * easedEnabled)));
        }

        // Border
        int borderAlpha = selected ? 210 : Math.round(85 + 85 * Math.max(easedHover, easedEnabled));
        int borderColor = selected ? theme.accentFrom :
                RenderUtil.lerpColor(theme.border, theme.accentFrom, easedHover * 0.3f);
        RenderUtil.roundBorder(context, x, y, width, ROW_HEIGHT, 8,
                RenderUtil.withAlpha(borderColor, borderAlpha));

        // Press feedback ring
        if (easedPress > 0.01f) {
            int pressAlpha = Math.round(150 * 0.5f * (1.0f - easedPress));
            int pressSize = Math.round(5 * easedPress);
            RenderUtil.roundBorder(context, x - pressSize, y - pressSize,
                    width + pressSize * 2, ROW_HEIGHT + pressSize * 2, 8 + pressSize,
                    RenderUtil.withAlpha(theme.accentFrom, pressAlpha));
        }

        // Name text with smooth color transition
        int nameColor = RenderUtil.lerpColor(theme.textDim, theme.text, Math.max(easedHover, easedEnabled));
        if (easedEnabled > 0.5f) {
            nameColor = RenderUtil.lerpColor(nameColor, theme.accentTo, 0.25f);
        }
        if (easedSelected > 0.3f) {
            nameColor = RenderUtil.lerpColor(nameColor, theme.accentFrom, 0.45f * easedSelected);
        }
        String name = RenderUtil.truncate(module.getName(), width - 40);
        RenderUtil.text(context, name, x + 14, y + (ROW_HEIGHT - 8) / 2, nameColor, false);

        // Status indicator (right side)
        int indicatorSize = 6;
        int indicatorX = x + width - 22;
        int indicatorY = y + (ROW_HEIGHT - indicatorSize) / 2;
        int indicatorColor = RenderUtil.lerpColor(theme.textFaint, theme.accentFrom, easedEnabled);
        int indicatorAlpha = 150 + Math.round(90 * easedEnabled);
        RenderUtil.roundRect(context, indicatorX, indicatorY, indicatorSize, indicatorSize, indicatorSize / 2,
                RenderUtil.withAlpha(indicatorColor, indicatorAlpha));

        // Settings chevron
        int chevronColor = selected ? theme.accentFrom :
                RenderUtil.lerpColor(theme.textFaint, theme.accentFrom, Math.max(easedHover, easedSelected * 0.7f));
        RenderUtil.text(context, "›", x + width - 14, y + (ROW_HEIGHT - 8) / 2, chevronColor, false);
    }

    public void onPress() {
        pressProgress = 1.0F;
    }
}
