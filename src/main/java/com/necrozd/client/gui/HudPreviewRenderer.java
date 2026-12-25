package com.necrozd.client.gui;

import com.necrozd.client.core.Module;
import com.necrozd.client.gui.theme.Theme;
import net.minecraft.client.gui.DrawContext;

/** Lightweight, deterministic HUD mock previews for the ClickGUI side panel. */
public final class HudPreviewRenderer {
    private static final int TEXT = 0xFFF4F1F3;
    private static final int MUTED = 0xFF918B93;
    private static final int ROW = 0xD91A1D26;
    private static final String[] ARRAY_LABELS = {"KillAura", "Velocity", "Sprint"};

    private HudPreviewRenderer() { }

    public static void render(DrawContext ctx, Module module, int x, int y, int width, int height,
                              float alpha, Theme theme) {
        if (module == null || width < 140 || height < 110) return;
        GuiRenderPipeline.roundRect(ctx, x, y, width, height, 10, alphaColor(0xE00D0E12, alpha));
        GuiRenderPipeline.roundBorder(ctx, x, y, width, height, 10, ClickGuiScreen.alpha(0x28FFFFFF, alpha));
        GuiRenderPipeline.text(ctx, "LIVE HUD PREVIEW", x + 12, y + 12,
                ClickGuiScreen.alpha(MUTED, alpha));
        GuiRenderPipeline.text(ctx, GuiRenderPipeline.truncate(module.getEnglishName(), width - 24),
                x + 12, y + 29, ClickGuiScreen.alpha(TEXT, alpha));
        int px = x + 12;
        int py = y + 54;
        int pw = width - 24;
        String id = module.getId();
        if ("target_hud".equals(id)) {
            target(ctx, px, py, pw, alpha, theme);
        } else if ("array_list".equals(id)) {
            arrayList(ctx, px, py, pw, alpha, theme);
        } else if ("potion_hud".equals(id)) {
            potions(ctx, px, py, pw, alpha, theme);
        } else if ("keystrokes".equals(id) || "keystrokes_module".equals(id)) {
            keystrokes(ctx, px, py, pw, alpha, theme);
        } else {
            watermark(ctx, px, py, pw, alpha, theme);
        }
        GuiRenderPipeline.text(ctx, "Values update with module settings",
                x + 12, y + height - 18, ClickGuiScreen.alpha(MUTED, alpha * 0.8F));
    }

    private static int alphaColor(int color, float progress) {
        float clamped = Math.max(0.0F, Math.min(1.0F, progress));
        return GuiRenderPipeline.withAlpha(color, Math.round(((color >>> 24) & 255) * clamped));
    }

    private static void target(DrawContext ctx, int x, int y, int width, float alpha, Theme theme) {
        GuiRenderPipeline.roundRect(ctx, x, y, width, 66, 8, ClickGuiScreen.alpha(ROW, alpha));
        GuiRenderPipeline.roundRect(ctx, x + 8, y + 9, 28, 28, 6, ClickGuiScreen.alpha(theme.accentFrom, alpha));
        GuiRenderPipeline.text(ctx, "N", x + 18, y + 19, ClickGuiScreen.alpha(TEXT, alpha));
        GuiRenderPipeline.text(ctx, "Target Preview", x + 44, y + 10, ClickGuiScreen.alpha(TEXT, alpha));
        GuiRenderPipeline.text(ctx, "4.2m", x + width - 36, y + 10, ClickGuiScreen.alpha(MUTED, alpha));
        GuiRenderPipeline.roundRect(ctx, x + 44, y + 29, width - 54, 5, 2, ClickGuiScreen.alpha(0xFF343843, alpha));
        GuiRenderPipeline.roundRect(ctx, x + 44, y + 29, Math.max(1, (width - 54) * 3 / 4), 5, 2,
                ClickGuiScreen.alpha(theme.accentTo, alpha));
        GuiRenderPipeline.text(ctx, "15 / 20 HP", x + 44, y + 40, ClickGuiScreen.alpha(MUTED, alpha));
    }

    private static void arrayList(DrawContext ctx, int x, int y, int width, float alpha, Theme theme) {
        for (int i = 0; i < ARRAY_LABELS.length; i++) {
            int rowY = y + i * 22;
            GuiRenderPipeline.roundRect(ctx, x, rowY, width, 18, 5, ClickGuiScreen.alpha(ROW, alpha));
            GuiRenderPipeline.text(ctx, ARRAY_LABELS[i], x + 8, rowY + 5, ClickGuiScreen.alpha(TEXT, alpha));
            GuiRenderPipeline.roundRect(ctx, x + width - 3, rowY + 3, 2, 12, 1,
                    ClickGuiScreen.alpha(theme.accentTo, alpha));
        }
    }

    private static void potions(DrawContext ctx, int x, int y, int width, float alpha, Theme theme) {
        potionRow(ctx, x, y, width, "Speed II", "1:24", theme.accentFrom, alpha);
        potionRow(ctx, x, y + 22, width, "Strength", "0:48", theme.accentTo, alpha);
        potionRow(ctx, x, y + 44, width, "Fire Resistance", "2:10", 0xFFFFA34A, alpha);
    }

    private static void potionRow(DrawContext ctx, int x, int y, int width, String name, String time,
                                  int color, float alpha) {
        GuiRenderPipeline.roundRect(ctx, x, y, width, 18, 5, ClickGuiScreen.alpha(ROW, alpha));
        GuiRenderPipeline.roundRect(ctx, x + 5, y + 4, 3, 10, 1, ClickGuiScreen.alpha(color, alpha));
        GuiRenderPipeline.text(ctx, name, x + 14, y + 5, ClickGuiScreen.alpha(TEXT, alpha));
        GuiRenderPipeline.text(ctx, time, x + width - 34, y + 5, ClickGuiScreen.alpha(MUTED, alpha));
    }

    private static void keystrokes(DrawContext ctx, int x, int y, int width, float alpha, Theme theme) {
        int key = 24;
        int gap = 4;
        int start = x + (width - (key * 3 + gap * 2)) / 2;
        keyCell(ctx, start + key + gap, y, key, "W", alpha, theme);
        keyCell(ctx, start, y + key + gap, key, "A", alpha, theme);
        keyCell(ctx, start + key + gap, y + key + gap, key, "S", alpha, theme);
        keyCell(ctx, start + (key + gap) * 2, y + key + gap, key, "D", alpha, theme);
        GuiRenderPipeline.roundRect(ctx, start, y + 2 * (key + gap), key * 3 + gap * 2, 14, 5,
                ClickGuiScreen.alpha(ROW, alpha));
        GuiRenderPipeline.text(ctx, "SPACE", start + key + gap + 1, y + 2 * (key + gap) + 4,
                ClickGuiScreen.alpha(TEXT, alpha));
    }

    private static void keyCell(DrawContext ctx, int x, int y, int size, String label,
                                float alpha, Theme theme) {
        GuiRenderPipeline.roundRect(ctx, x, y, size, size, 5, ClickGuiScreen.alpha(ROW, alpha));
        GuiRenderPipeline.roundBorder(ctx, x, y, size, size, 5, ClickGuiScreen.alpha(theme.accentTo, alpha * 0.6F));
        GuiRenderPipeline.text(ctx, label, x + 8, y + 8, ClickGuiScreen.alpha(TEXT, alpha));
    }

    private static void watermark(DrawContext ctx, int x, int y, int width, float alpha, Theme theme) {
        GuiRenderPipeline.roundRect(ctx, x, y, width, 42, 7, ClickGuiScreen.alpha(ROW, alpha));
        GuiRenderPipeline.roundRect(ctx, x + 8, y + 9, 22, 22, 6, ClickGuiScreen.alpha(theme.accentFrom, alpha));
        GuiRenderPipeline.text(ctx, "N", x + 15, y + 16, ClickGuiScreen.alpha(TEXT, alpha));
        GuiRenderPipeline.text(ctx, "NECROZCLIENT", x + 38, y + 10, ClickGuiScreen.alpha(TEXT, alpha));
        GuiRenderPipeline.text(ctx, "FPS  Ping  TPS", x + 38, y + 25, ClickGuiScreen.alpha(MUTED, alpha));
    }
}
