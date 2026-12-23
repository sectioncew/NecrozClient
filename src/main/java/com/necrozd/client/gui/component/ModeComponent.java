package com.necrozd.client.gui.component;

import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.gui.GuiRenderPipeline;
import com.necrozd.client.util.Easing;
import net.minecraft.client.gui.DrawContext;

public final class ModeComponent extends SettingComponent {

    private static final int HEIGHT = 20;
    private static final int BOX_WIDTH = 80;
    private static final int ARROW_SIZE = 14;

    private int boxWidth(int width) {
        return Math.min(Math.max(1, width - 12), Math.max(BOX_WIDTH, GuiRenderPipeline.width(value.get()) + ARROW_SIZE * 2 + 12));
    }

    private final ModeSetting value;
    private float flash;
    private float hoverProgress;
    private float pressProgressLeft;
    private float pressProgressRight;

    public ModeComponent(ModeSetting setting) {
        super(setting);
        this.value = setting;
    }

    @Override
    public int height() {
        return HEIGHT;
    }

    @Override
    public void render(DrawContext context, int x, int y, int width,
                       double mouseX, double mouseY, float delta, float alpha) {
        flash = GuiRenderPipeline.approach(flash, 0.0F, delta, 8.0F);
        pressProgressLeft = GuiRenderPipeline.approach(pressProgressLeft, 0.0F, delta, 18.0F);
        pressProgressRight = GuiRenderPipeline.approach(pressProgressRight, 0.0F, delta, 18.0F);

        int actualBoxWidth = boxWidth(width);
        String label = GuiRenderPipeline.truncate(value.getName(), width - actualBoxWidth - 14);
        GuiRenderPipeline.text(context, label, x + 6, y + 4, GuiRenderPipeline.scaleAlpha(GuiRenderPipeline.TEXT_DIM, alpha));

        int boxX = x + width - actualBoxWidth - 6;
        int boxY = y + (HEIGHT - 18) / 2;
        int boxH = 18;

        boolean hoveredLeft = GuiRenderPipeline.inside(mouseX, mouseY, boxX, boxY, ARROW_SIZE, boxH);
        boolean hoveredRight = GuiRenderPipeline.inside(mouseX, mouseY, boxX + actualBoxWidth - ARROW_SIZE, boxY, ARROW_SIZE, boxH);
        boolean hoveredCenter = GuiRenderPipeline.inside(mouseX, mouseY, boxX + ARROW_SIZE, boxY, actualBoxWidth - ARROW_SIZE * 2, boxH);

        hoverProgress = GuiRenderPipeline.approach(hoverProgress, (hoveredLeft || hoveredRight || hoveredCenter) ? 1.0F : 0.0F, delta, 10.0F);
        float easedHover = Easing.easeOutQuad(hoverProgress);
        float easedFlash = Easing.easeOutCubic(flash);

        // Background
        int bgColor = GuiRenderPipeline.lerpColor(GuiRenderPipeline.ROW_BG, GuiRenderPipeline.ACCENT_FROM,
                (easedHover * 0.2f) + (easedFlash * 0.3f));
        GuiRenderPipeline.roundRect(context, boxX, boxY, actualBoxWidth, boxH, 6,
                GuiRenderPipeline.scaleAlpha(bgColor, alpha));

        // Border
        int borderColor = GuiRenderPipeline.lerpColor(GuiRenderPipeline.TRACK, GuiRenderPipeline.ACCENT_TO,
                easedHover * 0.5f + easedFlash * 0.4f);
        GuiRenderPipeline.roundBorder(context, boxX, boxY, actualBoxWidth, boxH, 6,
                GuiRenderPipeline.withAlpha(borderColor, Math.round(alpha * 0.7f)));

        // Left arrow
        int leftColor = GuiRenderPipeline.lerpColor(GuiRenderPipeline.TEXT_DIM, GuiRenderPipeline.ACCENT_TO,
                Easing.clamp01(easedHover + pressProgressLeft));
        int leftAlpha = Math.round(alpha * Easing.clamp01(0.6f + 0.4f * (hoveredLeft ? 1.0f : 0.0f) + pressProgressLeft));
        float leftScale = 1.0f - pressProgressLeft * 0.1f;
        int leftW = Math.round(ARROW_SIZE * leftScale);
        int leftH = Math.round(boxH * leftScale);
        int leftX = boxX + (ARROW_SIZE - leftW) / 2;
        int leftY = boxY + (boxH - leftH) / 2;
        GuiRenderPipeline.text(context, "<", leftX + leftW / 2 - 2, leftY + leftH / 2 - 4,
                GuiRenderPipeline.withAlpha(leftColor, leftAlpha));

        // Right arrow
        int rightColor = GuiRenderPipeline.lerpColor(GuiRenderPipeline.TEXT_DIM, GuiRenderPipeline.ACCENT_TO,
                Easing.clamp01(easedHover + pressProgressRight));
        int rightAlpha = Math.round(alpha * Easing.clamp01(0.6f + 0.4f * (hoveredRight ? 1.0f : 0.0f) + pressProgressRight));
        float rightScale = 1.0f - pressProgressRight * 0.1f;
        int rightW = Math.round(ARROW_SIZE * rightScale);
        int rightH = Math.round(boxH * rightScale);
        int rightX = boxX + actualBoxWidth - ARROW_SIZE + (ARROW_SIZE - rightW) / 2;
        int rightY = boxY + (boxH - rightH) / 2;
        GuiRenderPipeline.text(context, ">", rightX + rightW / 2 - 2, rightY + rightH / 2 - 4,
                GuiRenderPipeline.withAlpha(rightColor, rightAlpha));

        // Center value
        String mode = value.get();
        int textColor = GuiRenderPipeline.lerpColor(GuiRenderPipeline.TEXT, GuiRenderPipeline.ACCENT_TO, easedHover * 0.3f);
        int textX = boxX + ARROW_SIZE + (actualBoxWidth - ARROW_SIZE * 2 - GuiRenderPipeline.width(mode)) / 2;
        GuiRenderPipeline.text(context, mode, textX, boxY + boxH / 2 - 4,
                GuiRenderPipeline.scaleAlpha(textColor, alpha));

        // Flash effect on value change
        if (easedFlash > 0.01f) {
            int flashAlpha = Math.round(alpha * 0.3f * (1.0f - easedFlash));
            GuiRenderPipeline.roundBorder(context, boxX + 1, boxY + 1, actualBoxWidth - 2, boxH - 2, 5,
                    GuiRenderPipeline.withAlpha(GuiRenderPipeline.ACCENT_TO, flashAlpha));
        }
    }

    @Override
    public boolean mouseClicked(int x, int y, int width, double mouseX, double mouseY, int button) {
        int actualBoxWidth = boxWidth(width);
        int boxX = x + width - actualBoxWidth - 6;
        int boxY = y + (HEIGHT - 18) / 2;
        int boxH = 18;
        int arrowSize = ARROW_SIZE;

        if (!GuiRenderPipeline.inside(mouseX, mouseY, boxX, boxY, actualBoxWidth, boxH)) {
            return false;
        }

        boolean backwards = button == 1 || mouseX < boxX + actualBoxWidth / 2.0D;

        if (backwards) {
            pressProgressLeft = 1.0F;
        } else {
            pressProgressRight = 1.0F;
        }

        value.cycle(backwards ? -1 : 1);
        flash = 1.0F;
        return true;
    }
}
