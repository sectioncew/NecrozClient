package com.necrozd.client.gui;

import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.util.Easing;
import com.necrozd.client.util.RenderUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Фасад над util.RenderUtil для GUI-кода (ClickGuiScreen, Panel, ModuleButton,
 * BooleanComponent, ModeComponent, SliderComponent, TitleScreenMixin).
 *
 * ВАЖНО: класс называется RenderUtil, поэтому мы НЕ импортируем
 * com.necrozd.client.util.RenderUtil (это запрещено Java), а обращаемся к нему
 * по полному имени.
 */
public final class GuiRenderPipeline {

    private GuiRenderPipeline() {}

    // ===== Константы цвета (обновляются refreshTheme) =====
    public static int TEXT = 0xFFF5F5FA;
    public static int TEXT_DIM = 0xFF9A9AAE;
    public static int TRACK = 0xFF2A2A3F;
    public static int ROW_BG = 0xFF1E1E2E;
    public static int ACCENT_FROM = 0xFF6D5DFB;
    public static int ACCENT_TO = 0xFF4A90E2;

    private static String lastThemeId = null;

    public static void refreshTheme() {
        Theme t = ThemeManager.current();
        if (t == null) return;
        TEXT = t.text;
        TEXT_DIM = t.textDim;
        TRACK = t.border;
        ROW_BG = t.panelBg;
        ACCENT_FROM = t.accentFrom;
        ACCENT_TO = t.accentTo;
        lastThemeId = t.id;
    }

    private static void syncTheme() {
        Theme t = ThemeManager.current();
        if (t != null && !t.id.equals(lastThemeId)) refreshTheme();
    }

    // ===== Цвета / альфа =====
    public static int accent(float t) {
        syncTheme();
        return Easing.mixColor(ACCENT_FROM, ACCENT_TO, t);
    }

    public static int scaleAlpha(int argb, float alpha) {
        int a = Math.round(((argb >>> 24) & 0xFF) * Easing.clamp01(alpha));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    public static void rect(DrawContext ctx, int x, int y, int width, int height, int color) {
        if (ctx == null || width <= 0 || height <= 0) return;
        RenderUtil.rect(ctx, x, y, width, height, color);
    }

    public static void roundedOutline(DrawContext ctx, int x, int y, int width, int height,
                                      int radius, int thickness, int color) {
        if (ctx == null || width <= 0 || height <= 0 || thickness <= 0) return;
        com.necrozd.client.util.RenderUtil.roundedOutline(ctx, x, y, width, height,
                Math.max(0, radius), thickness, color);
    }

    public static int withAlpha(int argb, int alpha) {
        return ((alpha & 0xFF) << 24) | (argb & 0x00FFFFFF);
    }

    public static int lerpColor(int a, int b, float t) {
        return Easing.mixColor(a, b, t);
    }

    public static float easeOutCubic(float t) {
        return Easing.easeOutCubic(t);
    }

    public static float approach(float cur, float target, float deltaSeconds, float speed) {
        return cur + (target - cur) * Math.min(1f, speed * deltaSeconds);
    }

    // ===== Текст =====
    public static TextRenderer font() {
        return MinecraftClient.getInstance().textRenderer;
    }

    public static int width(String s) {
        return font().getWidth(s);
    }

    public static void text(DrawContext ctx, String s, int x, int y, int color) {
        ctx.drawText(font(), s, x, y, color, false);
    }

    public static void text(DrawContext ctx, String s, int x, int y, int color, boolean shadow) {
        ctx.drawText(font(), s, x, y, color, shadow);
    }

    public static String truncate(String s, int maxWidth) {
        if (s == null || maxWidth <= 0) return "";
        if (width(s) <= maxWidth) return s;
        String dots = "...";
        int dotsW = width(dots);
        StringBuilder sb = new StringBuilder();
        int cur = 0;
        for (int i = 0; i < s.length(); i++) {
            int cw = width(String.valueOf(s.charAt(i)));
            if (cur + cw + dotsW > maxWidth) break;
            sb.append(s.charAt(i));
            cur += cw;
        }
        return sb + dots;
    }

    // ===== Геометрия =====
    public static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ===== Примитивы (делегаты в util.RenderUtil по FQN) =====
    public static void roundRect(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        if (ctx == null || w <= 0 || h <= 0) return;
        if ((w >= 360 || h >= 300) && RoundedShader.draw(ctx, x, y, w, h, r, color, 0, 0)) return;
        com.necrozd.client.util.RenderUtil.roundedRect(ctx, x, y, w, h, r, color);
    }

    public static void roundBorder(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        if (ctx == null || w <= 0 || h <= 0) return;
        if ((w >= 360 || h >= 300) && RoundedShader.draw(ctx, x, y, w, h, r, 0, color, 1)) return;
        com.necrozd.client.util.RenderUtil.roundedOutline(ctx, x, y, w, h, r, 1, color);
    }

    public static void roundGradient(DrawContext ctx, int x, int y, int w, int h, int r,
                                     int top, int bottom) {
        roundGradient4(ctx, x, y, w, h, r, top, top, bottom, bottom);
    }

    public static void roundGradient4(DrawContext ctx, int x, int y, int w, int h, int r,
                                      int topLeft, int topRight, int bottomLeft, int bottomRight) {
        if (ctx == null || w <= 0 || h <= 0) return;
        if ((w >= 360 || h >= 300)
                && RoundedShader.drawFourCorner(ctx, x, y, w, h, r, topLeft, topRight, bottomLeft, bottomRight)) return;
        int fallbackTop = Easing.mixColor(topLeft, topRight, 0.5F);
        int fallbackBottom = Easing.mixColor(bottomLeft, bottomRight, 0.5F);
        com.necrozd.client.util.RenderUtil.roundedRectGradient(ctx, x, y, w, h, r, fallbackTop, fallbackBottom);
    }

    public static void hairline(DrawContext ctx, int x, int y, int w, int from, int to) {
        com.necrozd.client.util.RenderUtil.rectGradientH(ctx, x, y, w, 1, from, to);
    }

    public static void glowBar(DrawContext ctx, int x, int y, int w, int color, float intensity) {
        if (w <= 0 || intensity <= 0f) return;
        int baseA = (int) (255 * Easing.clamp01(intensity));
        int h = 4;
        int outerA = Math.min(255, (int) (baseA * 0.25f));
        int midA = Math.min(255, (int) (baseA * 0.55f));
        com.necrozd.client.util.RenderUtil.roundedRect(ctx, x, y, w, h, 2, withAlpha(color, outerA));
        com.necrozd.client.util.RenderUtil.roundedRect(ctx, x + 1, y + 1, w - 2, h - 2, 1, withAlpha(color, midA));
        com.necrozd.client.util.RenderUtil.rect(ctx, x + 2, y + 1, w - 4, 1, withAlpha(color, baseA));
    }

    // ===== Стеклянные панели =====
    public static void glass(DrawContext ctx, int x, int y, int w, int h, int r) {
        glassPanel(ctx, x, y, w, h, r, 220);
    }

    public static void glassPanel(DrawContext ctx, int x, int y, int w, int h, int r, int opacityPercent) {
        syncTheme();
        int a = Math.min(255, Math.max(0, opacityPercent));
        int top = (a << 24) | (ROW_BG & 0x00FFFFFF);
        int bot = ((int) (a * 0.75f) << 24) | (Easing.mixColor(ROW_BG, 0x000000, 0.4f) & 0x00FFFFFF);
        roundGradient(ctx, x, y, w, h, r, top, bot);
        int border = (Math.min(255, a + 20) << 24) | (TRACK & 0x00FFFFFF);
        roundBorder(ctx, x, y, w, h, r, border);

        // Thin inner highlight and a neon hairline: this is what separates glass from a flat box.
        if (h > 6 && w > 8) {
            com.necrozd.client.util.RenderUtil.rect(ctx, x + Math.max(1, r), y + 1,
                    Math.max(0, w - Math.max(2, r * 2)), 1, withAlpha(0xFFFFFF, 12));
            com.necrozd.client.util.RenderUtil.rect(ctx, x + Math.max(2, r), y + h - 2,
                    Math.max(0, w - Math.max(4, r * 2)), 1,
                    withAlpha(ACCENT_FROM, Math.min(90, a / 3)));
        }
    }

    /** Soft drop shadow. Delegates to the primitive renderer instead of silently doing nothing. */
    public static void shadow(DrawContext ctx, int x, int y, int width, int height,
                              int radius, int softness, int color) {
        if (ctx == null || width <= 0 || height <= 0) return;
        if ((width >= 360 || height >= 300)
                && RoundedShader.drawShadow(ctx, x, y, width, height, radius, color, softness)) return;
        com.necrozd.client.util.RenderUtil.shadow(ctx, x, y, width, height, radius, softness, color);
    }

    // ===== Ripple =====
    private static final class Ripple {
        final int x, y, color, maxRadius;
        final long born;
        Ripple(int x, int y, int color, int maxRadius) {
            this.x = x; this.y = y; this.color = color;
            this.maxRadius = maxRadius;
            this.born = System.nanoTime();
        }
    }

    private static final List<Ripple> RIPPLES = new ArrayList<>();
    private static final long RIPPLE_NS = 400_000_000L;

    public static void spawnRipple(int x, int y, int color, int maxRadius) {
        if (RIPPLES.size() > 24) RIPPLES.remove(0);
        RIPPLES.add(new Ripple(x, y, color, maxRadius));
    }

    public static void renderRipples(DrawContext ctx) {
        long now = System.nanoTime();
        Iterator<Ripple> it = RIPPLES.iterator();
        while (it.hasNext()) {
            Ripple r = it.next();
            long age = now - r.born;
            if (age >= RIPPLE_NS) { it.remove(); continue; }
            float t = (float) age / RIPPLE_NS;
            int radius = (int) (r.maxRadius * Easing.easeOutCubic(t));
            int alpha = (int) (180 * (1f - t));
            int c = (alpha << 24) | (r.color & 0x00FFFFFF);
            com.necrozd.client.util.RenderUtil.circleOutline(ctx, r.x, r.y, radius, 2, c);
        }
    }

    // ===== Анимации по ключу =====
    private static final Map<String, Float> ANIM = new HashMap<>();
    private static final Map<String, Long> ANIM_TIME = new HashMap<>();

    /**
     * Per-key easing. The previous version shared one timestamp for every animation,
     * so only the first call each frame advanced and all other bars/rows appeared frozen.
     */
    public static float animate(String key, float target, float speed) {
        long now = System.nanoTime();
        Long previous = ANIM_TIME.get(key);
        ANIM_TIME.put(key, now);
        float delta = previous == null ? 0.016f
                : Math.min(0.1f, (now - previous) / 1_000_000_000f);
        if (delta <= 0f) delta = 0.001f;
        float cur = ANIM.getOrDefault(key, 0f);
        float next = cur + (target - cur) * Math.min(1f, speed * delta);
        if (Math.abs(next - target) < 0.0005f) next = target;
        ANIM.put(key, next);
        return next;
    }

    // ===== Scissor =====
    public static void scissor(DrawContext ctx, int x, int y, int w, int h) {
        ctx.enableScissor(x, y, x + w, y + h);
    }

    public static void endScissor(DrawContext ctx) {
        ctx.disableScissor();
    }

    /** Clears transient UI animation state when the GUI is force-closed or Panic is activated. */
    public static void clearTransientState() {
        RIPPLES.clear();
        ANIM.clear();
        ANIM_TIME.clear();
    }
}