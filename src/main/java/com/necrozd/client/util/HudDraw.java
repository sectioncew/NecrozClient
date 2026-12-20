package com.necrozd.client.util;

import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

public final class HudDraw {
    private static boolean captureArmed;
    private static boolean captured;
    private static int capturedX, capturedY, capturedWidth, capturedHeight;

    private HudDraw() {}

    public static void armWidgetCapture() { captureArmed = true; captured = false; }
    public static void disarmWidgetCapture() { captureArmed = false; }

    public static void captureWidget(int x, int y, int width, int height) {
        if (!captureArmed || captured) return;
        capturedX = x; capturedY = y;
        capturedWidth = Math.max(1, width);
        capturedHeight = Math.max(1, height);
        captured = true;
    }

    public static boolean hasCapturedWidget() { return captured; }
    public static int capturedX() { return capturedX; }
    public static int capturedY() { return capturedY; }
    public static int capturedWidth() { return capturedWidth; }
    public static int capturedHeight() { return capturedHeight; }

    public static TextRenderer font() { return MinecraftClient.getInstance().textRenderer; }
    public static int textWidth(String text) { return font().getWidth(text); }
    public static int textHeight() { return font().fontHeight; }

    public static String trim(String value, int maxWidth) {
        if (value == null || value.isEmpty() || maxWidth <= 0) return "";
        if (textWidth(value) <= maxWidth) return value;
        String dots = "...";
        int dotsWidth = textWidth(dots);
        if (maxWidth <= dotsWidth) return "";
        StringBuilder sb = new StringBuilder();
        int cursor = 0;
        for (int i = 0; i < value.length(); i++) {
            int cw = textWidth(String.valueOf(value.charAt(i)));
            if (cursor + cw + dotsWidth > maxWidth) break;
            sb.append(value.charAt(i));
            cursor += cw;
        }
        return sb.append(dots).toString();
    }

    public static int alpha(int argb, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (argb & 0xFFFFFF);
    }

    public static int blend(int from, int to, float ratio) {
        return Easing.mixColor(from, to, ratio);
    }

    public static int text(DrawContext context, String value, int x, int y, int color, boolean shadow) {
        return context.drawText(font(), value, x, y, color, shadow);
    }

    public static float fitScale(double requested, int widgetWidth, int widgetHeight,
                                 int screenWidth, int screenHeight) {
        float maxX = Math.max(0.05F, (screenWidth - 8.0F) / Math.max(1, widgetWidth));
        float maxY = Math.max(0.05F, (screenHeight - 8.0F) / Math.max(1, widgetHeight));
        return Math.max(0.05F, Math.min((float) requested, Math.min(maxX, maxY)));
    }

    public static void pushScale(DrawContext context, int x, int y, float scale) {
        var matrices = context.getMatrices();
        matrices.push();
        matrices.translate(x, y, 0.0D);
        matrices.scale(scale, scale, 1.0F);
        matrices.translate(-x, -y, 0.0D);
    }

    public static void popScale(DrawContext context) {
        context.getMatrices().pop();
    }

    public static void panel(DrawContext context, int x, int y, int width, int height, int opacityPercent) {
        if (width < 3 || height < 3) return;
        captureWidget(x, y, width, height);
        float alpha = Math.max(0f, Math.min(1f, opacityPercent / 100f));
        if (alpha <= 0.01f) return;
        int radius = Math.min(8, Math.min(width, height) / 2);
        Theme theme = ThemeManager.current();
        int fillAlpha = Math.round(alpha * theme.panelBgAlpha / 255.0F * 255.0F);
        com.necrozd.client.util.RenderUtil.roundedRect(context, x, y, width, height, radius,
                alpha(theme.panelBg, fillAlpha));
        com.necrozd.client.util.RenderUtil.roundedOutline(context, x, y, width, height, radius, 1,
                alpha(0xFFFFFFFF, Math.round(alpha * 22.0F)));
        if (height > 8) {
            com.necrozd.client.util.RenderUtil.roundedRect(context, x + 1, y + 3, 2, height - 6, 1,
                    alpha(theme.accentFrom, Math.round(alpha * 190.0F)));
        }
        if (width > 12) {
            context.fill(x + radius, y + 1, x + width - radius, y + 2,
                    alpha(0xFFFFFFFF, Math.round(alpha * 12.0F)));
        }
    }

    public static void accentEdge(DrawContext context, int x, int y, int height) {
        if (height < 6) return;
        context.fillGradient(x + 1, y + 2, x + 3, y + height - 2,
                LiquidGlass.ACCENT, LiquidGlass.withAlpha(LiquidGlass.ACCENT, 0.10f));
    }

    public static void separator(DrawContext context, int x, int y, int height) {
        context.fill(x, y + 2, x + 1, y + height - 2,
                LiquidGlass.withAlpha(LiquidGlass.BORDER, 0.55f));
    }

    public static void gradientText(DrawContext context, String value, int x, int y,
                                    int from, int to, boolean shadow) {
        gradientText(context, value, x, y, from, to, shadow, 255);
    }

    public static void gradientText(DrawContext context, String value, int x, int y,
                                    int from, int to, boolean shadow, int alpha) {
        if (value == null || value.isEmpty() || alpha <= 0) return;
        TextRenderer tr = font();
        if (shadow) {
            context.drawText(tr, value, x + 1, y + 1, alpha(0x000000, Math.min(alpha, 110)), false);
        }
        int last = Math.max(1, value.length() - 1);
        for (int i = 0; i < value.length(); i++) {
            int px = x + tr.getWidth(value.substring(0, i));
            int color = blend(from, to, i / (float) last);
            if (alpha < 255) color = alpha(color, alpha);
            context.drawText(tr, value.substring(i, i + 1), px, y, color, false);
        }
    }

    public static int chipWidth(String label, String value) {
        int width = 6;
        if (label != null && !label.isEmpty()) width += textWidth(label) + 3;
        return width + textWidth(value) + 1;
    }

    public static int chip(DrawContext context, int x, int y, int height,
                           String label, String value, int valueColor, boolean shadow) {
        int width = chipWidth(label, value);
        context.fill(x, y + 1, x + width, y + height - 1,
                LiquidGlass.withAlpha(LiquidGlass.ACCENT, 0.14f));
        context.fill(x, y + 1, x + 1, y + height - 1,
                LiquidGlass.withAlpha(LiquidGlass.ACCENT, 0.72f));
        int cursor = x + 3;
        int textY = y + (height - 8) / 2;
        if (label != null && !label.isEmpty()) {
            text(context, label, cursor, textY, LiquidGlass.TEXT_DIM, shadow);
            cursor += textWidth(label) + 3;
        }
        text(context, value, cursor, textY, valueColor, shadow);
        return width;
    }

    public static void bar(DrawContext context, int x, int y, int width, int height,
                           double fraction, int color, int background) {
        context.fill(x, y, x + width, y + height, background);
        int filled = (int) Math.round(Math.max(0.0D, Math.min(1.0D, fraction)) * (width - 2));
        if (filled > 0) context.fill(x + 1, y + 1, x + 1 + filled, y + height - 1, color);
    }

    public static void logo(DrawContext context, int x, int y, int size) {
        if (size < 8) return;
        LiquidGlass.drawLogo(context, x + size / 2f, y + size / 2f, size, 1.0f);
    }

    public static void outline(DrawContext context, int x, int y, int width, int height, int color) {
        context.fill(x, y, x + width, y + 1, color);
        context.fill(x, y + height - 1, x + width, y + height, color);
        context.fill(x, y + 1, x + 1, y + height - 1, color);
        context.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    public static int anchorX(double normalized, int width, int screenWidth) {
        int value = (int) Math.round(normalized * screenWidth);
        return Math.max(2, Math.min(Math.max(2, screenWidth - width - 2), value));
    }

    public static int anchorY(double normalized, int height, int screenHeight) {
        int value = (int) Math.round(normalized * screenHeight);
        return Math.max(2, Math.min(Math.max(2, screenHeight - height - 2), value));
    }
}