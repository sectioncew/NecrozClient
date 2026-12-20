package com.necrozd.client.gui;

import com.necrozd.client.gui.theme.ThemeManager;

/**
 * Legacy compatibility shim. The source of truth is {@link com.necrozd.client.gui.theme.Theme}.
 */
public final class Theme {

    public static final com.necrozd.client.gui.theme.Theme MIDNIGHT =
            com.necrozd.client.gui.theme.Theme.MIDNIGHT;

    private Theme() {}

    // Legacy static colors used by old screens.
    public static final int TEXT = 0xFFF0F0F8;
    public static final int TEXT_DIM = 0xFFA0A0B0;
    public static final int TEXT_FAINT = 0xFF606070;
    public static final int GOOD = 0xFF4ADE80;
    public static final int WARN = 0xFFFACC15;
    public static final int BAD = 0xFFF87171;
    public static final int BORDER = 0xFF2A2A3F;
    public static final int BORDER_HI = 0xFF3A3A5F;
    public static final int GRAPHITE = 0xFF1A1A2E;
    public static final int SILVER = 0xFFC0C0D0;
    public static final int STEEL = 0xFF6E6E7C;
    public static final int VOID = 0xFF000000;
    public static final int PLATE = 0xFF1A1A24;
    public static final int PANEL_BG = 0xFF14141C;
    public static final int TRACK = 0xFF2A2A3F;
    public static final int ROW_BG = 0xFF14141C;

    public static com.necrozd.client.gui.theme.Theme current() {
        return ThemeManager.current();
    }
}
