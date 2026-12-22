package com.necrozd.client.gui;

public final class Palette {
    public static final int BG_TOP = 0xFF090A0D;
    public static final int BG_BOTTOM = 0xFF101015;
    public static final int BG = 0xFF090A0D;
    public static final int VOID = 0xFF000000;

    public static final int PANEL_BG = 0xFF14161D;
    public static final int PANEL_HEADER = 0xFF1A1D26;
    public static final int PLATE = 0xFF1A1A24;

    public static final int TEXT = 0xFFF4F1F3;
    public static final int TEXT_DIM = 0xFFAAA1A8;
    public static final int TEXT_FAINT = 0xFF70666E;

    public static final int ACCENT_FROM = 0xFFE11D48;
    public static final int ACCENT_TO = 0xFFFF2A55;
    public static final int ACCENT_A = 0xFF8A0B2B;
    public static final int ACCENT_B = 0xFFB91C45;

    public static final int BORDER = 0xFF3A3037;
    public static final int BORDER_HI = 0xFF5A3944;

    public static final int GOOD = 0xFF4ADE80;
    public static final int WARN = 0xFFFACC15;
    public static final int BAD = 0xFFF87171;

    public static final int GRAPHITE = 0xFF0D0E12;
    public static final int SILVER = 0xFFD8D1D6;
    public static final int STEEL = 0xFF817780;

    private Palette() {}

    public static int accent(float progress) {
        return GuiRenderPipeline.lerpColor(ACCENT_FROM, ACCENT_TO, progress);
    }

    public static int alpha(int color, int alpha) {
        return GuiRenderPipeline.withAlpha(color, alpha);
    }

    public static int mix(int color1, int color2, float progress) {
        return GuiRenderPipeline.lerpColor(color1, color2, progress);
    }

    public static int gray(int value) {
        int v = Math.max(0, Math.min(255, value));
        return 0xFF000000 | (v << 16) | (v << 8) | v;
    }
}