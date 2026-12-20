package com.necrozd.client.gui;

import com.necrozd.client.core.Lang;
import com.necrozd.client.util.Easing;
import com.necrozd.client.util.LiquidGlass;
import com.necrozd.client.util.RenderUtil;
import com.necrozd.client.util.Starfield;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;

/** Custom dark-violet liquid glass title screen. */
public final class NecrozTitleScreen extends Screen {

    private static final int BTN_W = 220;
    private static final int BTN_H = 28;
    private static final int BTN_GAP = 7;

    private final Starfield stars = new Starfield();
    private final List<MenuEntry> entries = new ArrayList<>();

    private float openProgress;
    private float time;
    private long lastMs;
    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;

    private static final class MenuEntry {
        final String label;
        final Runnable action;
        float hover;
        int x;
        int y;
        int width;
        int height;

        MenuEntry(String label, Runnable action) {
            this.label = label;
            this.action = action;
        }

        boolean contains(double mx, double my) {
            return RenderUtil.inside(mx, my, x, y, width, height);
        }
    }

    public NecrozTitleScreen() {
        super(Text.literal("necroclient"));
    }

    @Override
    protected void init() {
        super.init();
        entries.clear();
        entries.add(new MenuEntry(Lang.get("Singleplayer", "Одиночная игра"),
                () -> { if (this.client != null) this.client.setScreen(new SelectWorldScreen(this)); }));
        entries.add(new MenuEntry(Lang.get("Multiplayer", "Сетевая игра"),
                () -> { if (this.client != null) this.client.setScreen(new MultiplayerScreen(this)); }));
        entries.add(new MenuEntry(Lang.get("Options", "Настройки"),
                () -> { if (this.client != null) this.client.setScreen(new OptionsScreen(this, this.client.options)); }));
        entries.add(new MenuEntry(Lang.get("Quit", "Выход"),
                () -> { if (this.client != null) this.client.scheduleStop(); }));

        openProgress = 0f;
        lastMs = 0L;
        layout();
    }

    private void layout() {
        int padding = 14;
        int headerH = 96;
        int buttonW = Math.min(BTN_W, Math.max(140, this.width - 40));
        int totalH = padding * 2 + headerH + 14 + entries.size() * BTN_H
                + Math.max(0, entries.size() - 1) * BTN_GAP;

        this.panelW = Math.min(280, this.width - 24);
        this.panelH = Math.min(totalH, this.height - 24);
        this.panelX = (this.width - panelW) / 2;
        this.panelY = Math.max(12, (this.height - panelH) / 2);

        int cx = this.width / 2;
        int by = this.panelY + padding + headerH + 14;
        for (MenuEntry e : entries) {
            e.width = buttonW;
            e.height = BTN_H;
            e.x = cx - buttonW / 2;
            e.y = by;
            by += BTN_H + BTN_GAP;
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long now = Util.getMeasuringTimeMs();
        float step = lastMs == 0L ? 0.016f : Math.min(0.05f, (now - lastMs) / 1000f);
        lastMs = now;

        openProgress = Easing.smoothApproach(openProgress, 1f, step * 5.0f);
        time += step;
        layout();

        int w = this.width;
        int h = this.height;

        ctx.fillGradient(0, 0, w, h, 0xFF09040F, 0xFF030107);

        float drift = (float) Math.sin(time * 0.4f) * 0.5f + 0.5f;
        ctx.fillGradient(w / 2 - w / 3, 0, w / 2 + w / 3, h / 2,
                LiquidGlass.withAlpha(LiquidGlass.ACCENT, 0.08f + 0.04f * drift), 0x00000000);
        ctx.fillGradient(0, h / 2, w / 2, h,
                0x00000000, LiquidGlass.withAlpha(LiquidGlass.ACCENT_2, 0.06f + 0.03f * (1f - drift)));

        stars.render(ctx, w, h, step, LiquidGlass.ACCENT_2);

        float open = Easing.easeOutCubic(openProgress);
        int slide = Math.round((1f - open) * 14f);

        LiquidGlass.panel(ctx, panelX, panelY + slide, panelW, panelH, 14, 0.82f * open);

        int cx = w / 2;
        int logoY = panelY + slide + 38;
        LiquidGlass.drawLogo(ctx, cx, logoY, 48, open);

        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        if (tr != null) {
            String brand = "necroclient";
            float scale = 2.0f;
            float brandW = tr.getWidth(brand) * scale;
            float brandX = cx - brandW / 2f;
            float brandY = panelY + slide + 66;
            LiquidGlass.drawSlantedBrand(ctx, tr, brand, brandX, brandY,
                    LiquidGlass.TEXT, open, scale);

            String sub = "Happy New Year";
            float subScale = 0.85f;
            float subW = tr.getWidth(sub) * subScale;
            LiquidGlass.drawSlantedBrand(ctx, tr, sub, cx - subW / 2f + 12, brandY + 16,
                    LiquidGlass.ACCENT_2, open * 0.9f, subScale);
        }

        for (MenuEntry e : entries) {
            boolean hovered = e.contains(mouseX, mouseY) && open > 0.5f;
            e.hover = Easing.smoothApproach(e.hover, hovered ? 1f : 0f, step * 11f);
            renderButton(ctx, e, open, slide);
        }

        if (tr != null) {
            String footer = "NecrozDLC  |  2026  |  Not affiliated with Mojang";
            int fw = tr.getWidth(footer);
            ctx.drawText(tr, footer, (w - fw) / 2, h - 16,
                    LiquidGlass.withAlpha(LiquidGlass.TEXT_FAINT, open * 0.6f), false);
        }
    }

    private void renderButton(DrawContext ctx, MenuEntry e, float open, int slide) {
        float hover = Easing.easeOutCubic(e.hover);
        int x = e.x;
        int y = e.y + slide;
        int w = e.width;
        int h = e.height;

        if (hover > 0.01f) {
            RenderUtil.shadow(ctx, x - 2, y - 2, w + 4, h + 4, 10, 6,
                    LiquidGlass.withAlpha(LiquidGlass.ACCENT, 0.16f * hover * open));
        }

        LiquidGlass.panel(ctx, x, y, w, h, 10, open * (0.78f + 0.12f * hover));

        if (hover > 0.01f) {
            RenderUtil.roundedOutline(ctx, x, y, w, h, 10, 1,
                    LiquidGlass.withAlpha(LiquidGlass.ACCENT_2, 0.75f * hover * open));
            RenderUtil.rectGradientH(ctx, x + 10, y + h - 2, w - 20, 1,
                    LiquidGlass.withAlpha(LiquidGlass.ACCENT, 0.0f),
                    LiquidGlass.withAlpha(LiquidGlass.ACCENT_2, 0.8f * hover * open));
        }

        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        if (tr != null) {
            int tw = tr.getWidth(e.label);
            int tx = x + (w - tw) / 2;
            int ty = y + (h - tr.fontHeight) / 2;
            int color = LiquidGlass.withAlpha(
                    Easing.mixColor(LiquidGlass.TEXT_DIM, LiquidGlass.TEXT, hover), open);
            ctx.drawText(tr, e.label, tx, ty, color, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && openProgress > 0.5f) {
            for (MenuEntry e : entries) {
                if (e.contains(mouseX, mouseY)) {
                    e.action.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // Background is drawn in render().
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}