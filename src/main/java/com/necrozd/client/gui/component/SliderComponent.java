package com.necrozd.client.gui.component;

import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.gui.GuiRenderPipeline;
import com.necrozd.client.util.Easing;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

public final class SliderComponent extends SettingComponent {

    private static final int HEIGHT = 22;
    private static final int TRACK_HEIGHT = 4;
    private static final int PADDING = 6;

    private final NumberSetting value;
    private float display;
    private boolean dragging;
    private float hoverProgress;
    private float dragProgress;

    public SliderComponent(NumberSetting setting) {
        super(setting);
        this.value = setting;
        this.display = (float) setting.getFraction();
    }

    @Override
    public int height() {
        return HEIGHT;
    }

    private int trackX(int x, int width) {
        return x + PADDING;
    }

    private int trackWidth(int width) {
        return Math.max(4, width - PADDING * 2);
    }

    @Override
    public void render(DrawContext context, int x, int y, int width,
                       double mouseX, double mouseY, float delta, float alpha) {
        display = GuiRenderPipeline.approach(display, (float) value.getFraction(), delta, dragging ? 48.0F : 24.0F);

        boolean hovered = GuiRenderPipeline.inside(mouseX, mouseY, x, y, width, HEIGHT);
        hoverProgress = GuiRenderPipeline.approach(hoverProgress, (hovered || dragging) ? 1.0F : 0.0F, delta, 10.0F);
        dragProgress = GuiRenderPipeline.approach(dragProgress, dragging ? 1.0F : 0.0F, delta, 15.0F);

        float easedHover = Easing.easeOutQuad(hoverProgress);
        float easedDrag = Easing.easeOutCubic(dragProgress);
        float easedDisplay = Easing.easeOutCubic(display);

        String label = GuiRenderPipeline.truncate(value.getName(), width - 44);
        int labelColor = GuiRenderPipeline.lerpColor(GuiRenderPipeline.TEXT_DIM, GuiRenderPipeline.TEXT, easedHover);
        GuiRenderPipeline.text(context, label, x + PADDING, y + 1, GuiRenderPipeline.scaleAlpha(labelColor, alpha));

        String shown = value.format();
        int valueColor = dragging ? GuiRenderPipeline.ACCENT_TO : GuiRenderPipeline.lerpColor(GuiRenderPipeline.TEXT, GuiRenderPipeline.ACCENT_TO, easedHover * 0.5f);
        GuiRenderPipeline.text(context, shown, x + width - PADDING - GuiRenderPipeline.width(shown), y + 1,
                GuiRenderPipeline.scaleAlpha(valueColor, alpha));

        int trackX = trackX(x, width);
        int trackW = trackWidth(width);
        int trackY = y + HEIGHT - 8;

        // Track background
        GuiRenderPipeline.roundRect(context, trackX, trackY, trackW, TRACK_HEIGHT, 2,
                GuiRenderPipeline.scaleAlpha(GuiRenderPipeline.TRACK, alpha));

        // Track border
        int borderAlpha = Math.round(alpha * (0.3f + 0.4f * easedHover));
        GuiRenderPipeline.roundBorder(context, trackX, trackY, trackW, TRACK_HEIGHT, 2,
                GuiRenderPipeline.withAlpha(GuiRenderPipeline.ACCENT_FROM, borderAlpha));

        // Filled portion with gradient
        int filled = Math.max(0, Math.round(easedDisplay * trackW));
        if (filled > 0) {
            GuiRenderPipeline.roundGradient(context, trackX, trackY, filled, TRACK_HEIGHT, 2,
                    GuiRenderPipeline.scaleAlpha(GuiRenderPipeline.ACCENT_FROM, alpha),
                    GuiRenderPipeline.scaleAlpha(GuiRenderPipeline.ACCENT_TO, alpha));

            // Subtle highlight on top of filled portion
            if (filled > 4) {
                com.necrozd.client.util.GuiRenderPipeline.rect(context, trackX + 1, trackY + 1, filled - 2, 1,
                        GuiRenderPipeline.withAlpha(0xFFFFFF, Math.round(alpha * 0.15f)));
            }
        }

        // Handle
        int handleRadius = 5;
        int handleX = trackX + Math.round(easedDisplay * Math.max(0, trackW - handleRadius * 2));
        int handleY = trackY + TRACK_HEIGHT / 2 - handleRadius;

        // Handle shadow
        GuiRenderPipeline.roundRect(context, handleX + 1, handleY + 1, handleRadius * 2, handleRadius * 2, handleRadius,
                GuiRenderPipeline.withAlpha(0x000000, Math.round(alpha * 0.25f * (0.5f + 0.5f * easedHover))));

        // Handle body
        int handleColor = GuiRenderPipeline.lerpColor(0xFFE8E8F0, 0xFFFFFFFF, easedDrag);
        GuiRenderPipeline.roundRect(context, handleX, handleY, handleRadius * 2, handleRadius * 2, handleRadius,
                GuiRenderPipeline.scaleAlpha(handleColor, alpha));

        // Handle accent ring
        int ringAlpha = Math.round(alpha * (0.4f + 0.6f * easedDrag));
        GuiRenderPipeline.roundBorder(context, handleX, handleY, handleRadius * 2, handleRadius * 2, handleRadius,
                GuiRenderPipeline.withAlpha(GuiRenderPipeline.ACCENT_FROM, ringAlpha));

        // Handle center dot
        int dotSize = 4;
        int dotX = handleX + handleRadius - dotSize / 2;
        int dotY = handleY + handleRadius - dotSize / 2;
        GuiRenderPipeline.roundRect(context, dotX, dotY, dotSize, dotSize, 1,
                GuiRenderPipeline.withAlpha(GuiRenderPipeline.ACCENT_TO, Math.round(alpha * 0.7f)));

        // Drag glow
        if (easedDrag > 0.1f) {
            int glowSize = handleRadius * 2 + Math.round(8 * easedDrag);
            int glowX = handleX + handleRadius - glowSize / 2;
            int glowY = handleY + handleRadius - glowSize / 2;
            int glowAlpha = Math.round(alpha * 0.15f * (1.0f - easedDrag));
            GuiRenderPipeline.roundBorder(context, glowX, glowY, glowSize, glowSize, glowSize / 2,
                    GuiRenderPipeline.withAlpha(GuiRenderPipeline.ACCENT_TO, glowAlpha));
        }
    }

    private void apply(int x, int width, double mouseX) {
        int trackX = trackX(x, width);
        int trackWidth = trackWidth(width);
        double fraction = (mouseX - trackX) / (double) trackWidth;
        fraction = Math.max(0.0D, Math.min(1.0D, fraction));
        double span = value.getMax() - value.getMin();
        double raw = value.getMin() + fraction * span;
        double step = value.getStep() * (Screen.hasShiftDown() ? 0.1D : 1.0D);
        if (step > 0.0D) {
            raw = value.getMin() + Math.round((raw - value.getMin()) / step) * step;
        }
        value.set(raw);
    }

    @Override
    public boolean mouseClicked(int x, int y, int width, double mouseX, double mouseY, int button) {
        int trackY = y + HEIGHT - 8;
        if (!GuiRenderPipeline.inside(mouseX, mouseY, x, trackY, width, 12)) {
            return false;
        }
        if (Screen.hasAltDown()) {
            value.reset();
            return true;
        }
        dragging = true;
        apply(x, width, mouseX);
        return true;
    }

    @Override
    public boolean mouseDragged(int x, int y, int width, double mouseX, double mouseY) {
        if (!dragging) {
            return false;
        }
        apply(x, width, mouseX);
        return true;
    }

    @Override
    public boolean mouseReleased() {
        if (!dragging) {
            return false;
        }
        dragging = false;
        return true;
    }
}
