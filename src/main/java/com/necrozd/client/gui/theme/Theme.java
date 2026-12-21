package com.necrozd.client.gui.theme;

public enum Theme {
    MIDNIGHT("midnight", "Crimson Spider Lily", 0xFF0D0E12, 215, 0xFFE11D48, 0xFFFF2A55, 0xFFFF2A55, 0xFFF5F0F2, 0xFF9A8B91, 0xFF5A454C, 0xFF1E171B),
    TOKYO_GHOUL("tokyo_ghoul", "Tokyo Ghoul", 0xFF101114, 226, 0xFFB5122B, 0xFFFF334F, 0xFFE11D48, 0xFFF4F1F3, 0xFFB6AEB2, 0xFF686168, 0xFF2A252B),\n    OLED("oled", "OLED Black", 0xFF000000, 235, 0xFFFFFFFF, 0xFFCCCCCC, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFAAAAAA, 0xFF666666, 0xFF1A1A1A),
    CRIMSON("crimson", "Crimson", 0xFF0D0508, 220, 0xFFE63946, 0xFFFF6B9D, 0xFFFF4757, 0xFFFFF0F3, 0xFFC08090, 0xFF805060, 0xFF2A1218),
    EMERALD("emerald", "Emerald", 0xFF05100A, 220, 0xFF00B894, 0xFF55EFC4, 0xFF26DE81, 0xFFF0FFF5, 0xFF80C0A0, 0xFF508060, 0xFF122A1E),
    SOLAR("solar", "Solar", 0xFF100A05, 220, 0xFFFF9F43, 0xFFFFD32A, 0xFFFFA502, 0xFFFFF8F0, 0xFFC0A080, 0xFF806050, 0xFF2A1E12),
    NEON("neon", "Neon", 0xFF050510, 200, 0xFF00F5FF, 0xFFFF00E5, 0xFF00D4FF, 0xFFF0FFFF, 0xFF80C0D0, 0xFF508090, 0xFF122A30),
    ARCTIC("arctic", "Arctic", 0xFF0A0F14, 215, 0xFF74B9FF, 0xFFA29BFE, 0xFF81ECEC, 0xFFF0F8FF, 0xFF90A0C0, 0xFF607080, 0xFF1A2030),
    ROSE("rose", "Rose", 0xFF100810, 215, 0xFFFF6B9D, 0xFFFFA8C5, 0xFFFF85A2, 0xFFFFF0F5, 0xFFC090A0, 0xFF806070, 0xFF2A1820),
    AMETHYST("amethyst", "Amethyst", 0xFF0D0814, 220, 0xFF9B59B6, 0xFFE056FD, 0xFFB33771, 0xFFF8F0FF, 0xFFA080C0, 0xFF705080, 0xFF201828),
    OCEAN("ocean", "Ocean", 0xFF050A14, 220, 0xFF0984E3, 0xFF00CEC9, 0xFF0ABDE3, 0xFFF0F8FF, 0xFF80A0C0, 0xFF507080, 0xFF122028);

    public final String id, name;
    public final int panelBg, panelBgAlpha, accentFrom, accentTo, enabledBar, text, textDim, textFaint, border;

    Theme(String id, String name, int panelBg, int panelBgAlpha, int accentFrom, int accentTo, int enabledBar, int text, int textDim, int textFaint, int border) {
        this.id = id; this.name = name; this.panelBg = panelBg; this.panelBgAlpha = panelBgAlpha;
        this.accentFrom = accentFrom; this.accentTo = accentTo; this.enabledBar = enabledBar;
        this.text = text; this.textDim = textDim;
        this.textFaint = textFaint; this.border = border;
    }

    public int accent(float t) {
        float k = Math.max(0, Math.min(1, t));
        int a1 = (accentFrom >>> 24) & 0xFF, r1 = (accentFrom >> 16) & 0xFF, g1 = (accentFrom >> 8) & 0xFF, b1 = accentFrom & 0xFF;
        int a2 = (accentTo >>> 24) & 0xFF, r2 = (accentTo >> 16) & 0xFF, g2 = (accentTo >> 8) & 0xFF, b2 = accentTo & 0xFF;
        return ((int)(a1 + (a2 - a1) * k) << 24) | ((int)(r1 + (r2 - r1) * k) << 16) | ((int)(g1 + (g2 - g1) * k) << 8) | (int)(b1 + (b2 - b1) * k);
    }

    public static Theme byId(String id) {
        if (id == null) return MIDNIGHT;
        for (Theme t : values()) if (t.id.equalsIgnoreCase(id)) return t;
        return MIDNIGHT;
    }
}
