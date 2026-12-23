package com.necrozd.client.gui.component;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.gui.GuiRenderPipeline;
import com.necrozd.client.util.Easing;
import net.minecraft.client.gui.DrawContext;

public final class BooleanComponent extends SettingComponent {

    private static final int HEIGHT = 20;
    private static final int SWITCH_WIDTH = 36;
    private static final int SWITCH_HEIGHT = 14;

    private final BooleanSetting value;
    private float progress;
    private float hoverProgress;
    private float pressProgress;

    public BooleanComponent(BooleanSetting setting) {
        super(setting);
        this.value = setting;
        this.progress = setting.get() ? 1.0F : 0.0F;
    }

    @Override
    public int height() {
        return HEIGHT;
    }

    @Override
    public void render(DrawContext context, int x, int y, int width,
                       double mouseX, double mouseY, float delta, float alpha) {
        progress = GuiRenderPipeline.approach(progress, value.get() ? 1.0F : 0.0F, delta, 22.0F);
        boolean hovered = GuiRenderPipeline.inside(mouseX, mouseY, x, y, width, HEIGHT);
        hoverProgress = GuiRenderPipeline.approach(hoverProgress, hovered ? 1.0F : 0.0F, delta, 12.0F);
        pressProgress = GuiRenderPipeline.approach(pressProgress, 0.0F, delta, 20.0F);

        float easedProgress = Easing.easeOutCubic(progress);
        float easedHover = Easing.easeOutQuad(hoverProgress);

        String label = GuiRenderPipeline.truncate(value.getName(), width - SWITCH_WIDTH - 14);
        int labelColor = GuiRenderPipeline.lerpColor(GuiRenderPipeline.TEXT_DIM, GuiRenderPipeline.TEXT, easedHover);
        GuiRenderPipeline.text(context, label, x + 6, y + 5, GuiRenderPipeline.scaleAlpha(labelColor, alpha));

        int switchX = x + width - SWITCH_WIDTH - 6;
        int switchY = y + (HEIGHT - SWITCH_HEIGHT) / 2;

        // Track with subtle gradient
        int trackOff = GuiRenderPipeline.TRACK;
        int trackOn = GuiRenderPipeline.ACCENT_FROM;
        int trackBg = GuiRenderPipeline.lerpColor(trackOff, trackOn, easedProgress);
        GuiRenderPipeline.roundRect(context, switchX, switchY, SWITCH_WIDTH, SWITCH_HEIGHT, SWITCH_HEIGHT / 2,
                GuiRenderPipeline.scaleAlpha(trackBg, alpha));

        // Track border
        int borderColor = GuiRenderPipeline.lerpColor(GuiRenderPipeline.TRACK, GuiRenderPipeline.ACCENT_TO, easedProgress * 0.5f + easedHover * 0.3f);
        GuiRenderPipeline.roundBorder(context, switchX, switchY, SWITCH_WIDTH, SWITCH_HEIGHT, SWITCH_HEIGHT / 2,
                GuiRenderPipeline.scaleAlpha(borderColor, Math.round(alpha * 0.6f)));

        // Inner glow when enabled
        if (easedProgress > 0.1f) {
            int glowAlpha = Math.round(alpha * 0.15f * easedProgress);
            GuiRenderPipeline.roundRect(context, switchX + 1, switchY + 1, SWITCH_WIDTH - 2, SWITCH_HEIGHT - 2, SWITCH_HEIGHT / 2 - 1,
                    GuiRenderPipeline.withAlpha(GuiRenderPipeline.ACCENT_TO, glowAlpha));
        }

        // Knob with smooth animation
        float knobTravel = SWITCH_WIDTH - SWITCH_HEIGHT - 2;
        int knobX = switchX + 1 + Math.round(knobTravel * easedProgress);
        int knobY = switchY + 1;
        int knobSize = SWITCH_HEIGHT - 2;

        // Knob shadow
        GuiRenderPipeline.roundRect(context, knobX + 1, knobY + 1, knobSize, knobSize, knobSize / 2,
                GuiRenderPipeline.withAlpha(0x000000, Math.round(alpha * 0.3f * easedHover)));

        // Knob body
        int knobColor = GuiRenderPipeline.lerpColor(0xFFE0E0E8, 0xFFFFFFFF, easedProgress);
        GuiRenderPipeline.roundRect(context, knobX, knobY, knobSize, knobSize, knobSize / 2,
                GuiRenderPipeline.scaleAlpha(knobColor, alpha));

        // Knob accent ring when enabled
        if (easedProgress > 0.3f) {
            int ringAlpha = Math.round(alpha * 0.4f * easedProgress);
            GuiRenderPipeline.roundBorder(context, knobX, knobY, knobSize, knobSize, knobSize / 2,
                    GuiRenderPipeline.withAlpha(GuiRenderPipeline.ACCENT_FROM, ringAlpha));
        }

        // Press feedback
        if (pressProgress > 0.01f) {
            float pressEase = Easing.easeOutQuad(pressProgress);
            int pressSize = Math.round(knobSize * (1.0f + 0.15f * pressEase));
            int pressX = knobX - Math.round((pressSize - knobSize) / 2f);
            int pressY = knobY - Math.round((pressSize - knobSize) / 2f);
            GuiRenderPipeline.roundBorder(context, pressX, pressY, pressSize, pressSize, pressSize / 2,
                    GuiRenderPipeline.withAlpha(GuiRenderPipeline.ACCENT_FROM, Math.round(alpha * 0.5f * (1.0f - pressEase))));
        }
    }

    @Override
    public boolean mouseClicked(int x, int y, int width, double mouseX, double mouseY, int button) {
        if (!GuiRenderPipeline.inside(mouseX, mouseY, x, y, width, HEIGHT)) {
            return false;
        }
        pressProgress = 1.0F;
        value.toggle();
        return true;
    }

    @Override
    public boolean mouseReleased() {
        pressProgress = 0.0F;
        return false;
    }
}
