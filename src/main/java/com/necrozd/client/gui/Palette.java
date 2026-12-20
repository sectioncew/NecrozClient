package com.necrozd.client.gui;

public final class Palette {
    public static final int BG_TOP = 0xFF08080D;
    public static final int BG_BOTTOM = 0xFF0D0D14;
    public static final int BG = 0xFF0A0A10;
    public static final int VOID = 0xFF000000;

    public static final int PANEL_BG = 0xFF14141C;
    public static final int PANEL_HEADER = 0xFF1A1A24;
    public static final int PLATE = 0xFF1A1A24;

    public static final int TEXT = 0xFFF0F0F8;
    public static final int TEXT_DIM = 0xFFA0A0B0;
    public static final int TEXT_FAINT = 0xFF606070;

    public static final int ACCENT_FROM = 0xFF7B2CBF;
    public static final int ACCENT_TO = 0xFF3A86FF;
    public static final int ACCENT_A = 0xFF7B2CBF;
    public static final int ACCENT_B = 0xFF3A86FF;

    public static final int BORDER = 0xFF2A2A3F;
    public static final int BORDER_HI = 0xFF3A3A5F;

    public static final int GOOD = 0xFF4ADE80;
    public static final int WARN = 0xFFFACC15;
    public static final int BAD = 0xFFF87171;

    public static final int GRAPHITE = 0xFF1A1A2E;
    public static final int SILVER = 0xFFC0C0D0;
    public static final int STEEL = 0xFF6E6E7C;

    private Palette() {}

    public static int accent(float progress) {
        return RenderUtil.lerpColor(ACCENT_FROM, ACCENT_TO, progress);
    }

    public static int alpha(int color, int alpha) {
        return RenderUtil.withAlpha(color, alpha);
    }

    public static int mix(int color1, int color2, float progress) {
        return RenderUtil.lerpColor(color1, color2, progress);
    }

    public static int gray(int value) {
        int v = Math.max(0, Math.min(255, value));
        return 0xFF000000 | (v << 16) | (v << 8) | v;
    }
}