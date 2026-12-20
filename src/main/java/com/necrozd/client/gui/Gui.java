package com.necrozd.client.gui;

import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.util.HudDraw;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Gui {

    private static final Map<String, String> ELLIPSIS_CACHE = new HashMap<>();
    private static final Map<String, List<String>> WRAP_CACHE = new HashMap<>();

    private static String wrapKey;
    private static List<String> wrapValue;

    private Gui() {}

    public static boolean inside(double mx, double my, int x, int y, int width, int height) {
        return mx >= x && mx < x + width && my >= y && my < y + height;
    }

    public static void dim(DrawContext context, int width, int height) {
        context.fillGradient(0, 0, width, height, 0xC8070710, 0xD805050A);
    }

    public static String ellipsize(String text, int maxWidth) {
        if (text == null) return "";
        if (HudDraw.textWidth(text) <= maxWidth) return text;
        String key = maxWidth + "|" + text;
        String cached = ELLIPSIS_CACHE.get(key);
        if (cached != null) return cached;
        String suffix = "..";
        int budget = Math.max(0, maxWidth - HudDraw.textWidth(suffix));
        int end = text.length();
        while (end > 0 && HudDraw.textWidth(text.substring(0, end)) > budget) end--;
        String result = text.substring(0, end) + suffix;
        if (ELLIPSIS_CACHE.size() > 512) ELLIPSIS_CACHE.clear();
        ELLIPSIS_CACHE.put(key, result);
        return result;
    }

    public static List<String> wrap(String text, int maxWidth) {
        if (text == null || text.isEmpty()) return List.of();
        String key = maxWidth + "|" + text;
        if (key.equals(wrapKey) && wrapValue != null) return wrapValue;
        List<String> cached = WRAP_CACHE.get(key);
        if (cached == null) {
            List<String> lines = new ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String word : text.split(" ")) {
                String candidate = line.length() == 0 ? word : line + " " + word;
                if (HudDraw.textWidth(candidate) > maxWidth && line.length() > 0) {
                    lines.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                } else {
                    line.setLength(0);
                    line.append(candidate);
                }
            }
            if (line.length() > 0) lines.add(line.toString());
            cached = List.copyOf(lines);
            if (WRAP_CACHE.size() > 256) WRAP_CACHE.clear();
            WRAP_CACHE.put(key, cached);
        }
        wrapKey = key;
        wrapValue = cached;
        return cached;
    }

    public static void pill(DrawContext context, int x, int y, float progress, Theme theme) {
        float t = Math.max(0.0F, Math.min(1.0F, progress));
        int off = 0xFF26262E;
        int background = HudDraw.blend(off, theme.accentFrom, t);
        context.fill(x + 1, y, x + 17, y + 9, background);
        context.fill(x, y + 1, x + 18, y + 8, background);
        context.fill(x + 1, y, x + 17, y + 1, HudDraw.alpha(0xFFFFFFFF, 18));
        int knobX = x + 1 + Math.round(9 * t);
        int knob = HudDraw.blend(0xFF6B6B76, 0xFFFFFFFF, t);
        context.fill(knobX + 1, y + 1, knobX + 7, y + 8, knob);
        context.fill(knobX, y + 2, knobX + 8, y + 7, knob);
    }

    public static void slider(DrawContext context, int x, int y, int width, double fraction, Theme theme, boolean active) {
        float f = (float) Math.max(0.0D, Math.min(1.0D, fraction));
        context.fill(x, y + 3, x + width, y + 5, HudDraw.alpha(theme.border, 230));
        int filled = Math.round(f * width);
        if (filled > 0) {
            context.fillGradient(x, y + 3, x + filled, y + 5, theme.accentFrom, theme.accentTo);
        }
        int handleX = x + Math.round(f * (width - 3));
        int handle = active ? 0xFFFFFFFF : HudDraw.blend(theme.accentFrom, 0xFFFFFFFF, 0.35F);
        context.fill(handleX, y, handleX + 3, y + 8, handle);
    }

    public static void scrollbar(DrawContext context, int x, int y, int height, int totalRows, int visibleRows, int offset, Theme theme) {
        if (totalRows <= visibleRows || visibleRows <= 0) return;
        context.fill(x, y, x + 2, y + height, HudDraw.alpha(theme.border, 160));
        int thumbHeight = Math.max(8, (int) ((float) visibleRows / totalRows * height));
        int travel = height - thumbHeight;
        int maxOffset = Math.max(1, totalRows - visibleRows);
        int thumbY = y + (int) ((float) offset / maxOffset * travel);
        context.fill(x, thumbY, x + 2, thumbY + thumbHeight, HudDraw.alpha(theme.accentFrom, 200));
    }

    public static void button(DrawContext context, int x, int y, int width, int height, String label, Theme theme, boolean hovered, boolean active) {
        HudDraw.panel(context, x, y, width, height, hovered ? 96 : 78);
        if (active) {
            context.fill(x + 1, y + 1, x + width - 1, y + height - 1, HudDraw.alpha(theme.accentFrom, 46));
        }
        if (hovered) {
            context.fill(x + 1, y + height - 2, x + width - 1, y + height - 1, HudDraw.alpha(theme.accentTo, 190));
        }
        int textX = x + (width - HudDraw.textWidth(label)) / 2;
        HudDraw.text(context, label, textX, y + (height - 8) / 2, active || hovered ? theme.text : theme.textDim, false);
    }

    public static void swatch(DrawContext context, int x, int y, int size, int color, boolean selected, boolean hovered) {
        context.fill(x, y, x + size, y + size, color);
        if (selected) {
            context.fill(x - 1, y - 1, x + size + 1, y, 0xFFFFFFFF);
            context.fill(x - 1, y + size, x + size + 1, y + size + 1, 0xFFFFFFFF);
            context.fill(x - 1, y, x, y + size, 0xFFFFFFFF);
            context.fill(x + size, y, x + size + 1, y + size, 0xFFFFFFFF);
        } else if (hovered) {
            context.fill(x, y, x + size, y + 1, HudDraw.alpha(0xFFFFFFFF, 120));
        }
    }

    public static void caret(DrawContext context, int x, int y, int height, Theme theme) {
        if ((Util.getMeasuringTimeMs() / 500L) % 2L == 0L) {
            context.fill(x, y, x + 1, y + height, theme.accentFrom);
        }
    }

    public static void tooltip(DrawContext context, int mouseX, int mouseY, int viewWidth, int viewHeight, String title, String body, Theme theme) {
        List<String> lines = wrap(body, 150);
        int width = HudDraw.textWidth(title);
        for (String line : lines) {
            width = Math.max(width, HudDraw.textWidth(line));
        }
        width = Math.min(160, width + 10);
        int height = 14 + lines.size() * 9 + (lines.isEmpty() ? -4 : 2);

        int x = Math.min(mouseX + 10, Math.max(2, viewWidth - width - 2));
        int y = Math.min(mouseY + 10, Math.max(2, viewHeight - height - 2));

        HudDraw.panel(context, x, y, width, height, 96);
        HudDraw.accentEdge(context, x, y, height);

        HudDraw.text(context, ellipsize(title, width - 12), x + 6, y + 4, theme.accentFrom, false);
        int lineY = y + 14;
        for (String line : lines) {
            HudDraw.text(context, line, x + 6, lineY, theme.textDim, false);
            lineY += 9;
        }
    }
}
