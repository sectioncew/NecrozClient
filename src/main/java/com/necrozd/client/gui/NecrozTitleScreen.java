package com.necrozd.client.gui;

import com.necrozd.client.util.Easing;
import com.necrozd.client.util.HudDraw;
import com.necrozd.client.util.RenderUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

/** Responsive dark-glass title screen with a red spider-lily identity. */
public final class NecrozTitleScreen extends Screen {
    private static final int PANEL = 0xD212141A;
    private static final int BORDER = 0x663B3037;
    private static final int RED = 0xFFDC143C;
    private static final int HOT = 0xFFFF2A55;
    private static final int TEXT = 0xFFF2EDF0;
    private static final int MUTED = 0xFF938B91;

    private final Entry[] entries = new Entry[5];
    private float open;
    private float time;
    private long lastMs;
    private SkinTextures sessionSkin;
    private int panelX, panelY, panelW, panelH;
    private int footerX, footerY;

    private static final class Entry {
        final String label;
        final Runnable action;
        float hover;
        int x, y, w, h;

        Entry(String label, Runnable action) {
            this.label = label;
            this.action = action;
        }

        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    public NecrozTitleScreen() {
        super(Text.literal("NecrozClient"));
    }

    @Override
    protected void init() {
        super.init();
        entries[0] = new Entry("Singleplayer", () -> {
            if (client != null) client.setScreen(new SelectWorldScreen(this));
        });
        entries[1] = new Entry("Multiplayer", () -> {
            if (client != null) client.setScreen(new MultiplayerScreen(this));
        });
        entries[2] = new Entry("Realms", () -> {
            if (client != null) client.setScreen(new RealmsMainScreen(this));
        });
        entries[3] = new Entry("Options", () -> {
            if (client != null) client.setScreen(new OptionsScreen(this, client.options));
        });
        entries[4] = new Entry("Quit", () -> {
            if (client != null) client.scheduleStop();
        });
        open = 0.0F;
        lastMs = 0L;
        sessionSkin = client == null ? null : client.getSkinProvider().getSkinTextures(client.getGameProfile());
        layout();
    }

    private void layout() {
        int compact = width < 520 || height < 360 ? 1 : 0;
        panelW = Math.min(compact == 1 ? 300 : 360, Math.max(220, width - 32));
        panelH = compact == 1 ? Math.min(330, height - 20) : Math.min(390, height - 32);
        panelX = Math.max(12, (width - panelW) / 2 - (compact == 1 ? 0 : Math.min(70, width / 12)));
        panelY = Math.max(10, (height - panelH) / 2);
        int buttonW = Math.min(panelW - 40, 300);
        int buttonH = compact == 1 ? 34 : 38;
        int gap = 8;
        int y = panelY + (compact == 1 ? 116 : 144);
        for (Entry entry : entries) {
            if (entry == null) continue;
            entry.w = buttonW;
            entry.h = buttonH;
            entry.x = panelX + (panelW - buttonW) / 2;
            entry.y = y;
            y += buttonH + gap;
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long now = Util.getMeasuringTimeMs();
        float step = lastMs == 0L ? 0.016F : Math.clamp((now - lastMs) / 1000.0F, 0.0F, 0.05F);
        lastMs = now;
        time += step;
        open = Easing.smoothApproach(open, 1.0F, step * 5.5F);
        layout();

        drawBackdrop(ctx, mouseX, mouseY);
        float appear = Easing.easeOutCubic(open);
        int slide = Math.round((1.0F - appear) * 18.0F);
        RenderUtil.roundedRect(ctx, panelX, panelY + slide, panelW, panelH, 12, PANEL);
        RenderUtil.roundedOutline(ctx, panelX, panelY + slide, panelW, panelH, 12, 1, BORDER);
        ctx.fill(panelX + 16, panelY + slide + 1, panelX + panelW - 16, panelY + slide + 2, 0x22FFFFFF);

        drawFlowerMark(ctx, panelX + 35, panelY + slide + 34, 1.0F);
        TextRenderer tr = client == null ? null : client.textRenderer;
        if (tr != null) {
            ctx.drawText(tr, "NECROZCLIENT", panelX + 60, panelY + slide + 18, TEXT, true);
            ctx.drawText(tr, "0.8.1  /  MINECRAFT 1.21.4 • FABRIC",
                    panelX + 60, panelY + slide + 32, MUTED, false);
            ctx.drawText(tr, "CLIENT INTERFACE", panelX + 22, panelY + slide + 65, RED, false);
            ctx.drawText(tr, "Choose where to begin", panelX + 22, panelY + slide + 80, TEXT, false);
        }

        for (Entry entry : entries) {
            if (entry == null) continue;
            boolean hovered = entry.contains(mouseX, mouseY) && appear > 0.45F;
            entry.hover = Easing.smoothApproach(entry.hover, hovered ? 1.0F : 0.0F, step * 12.0F);
            drawEntry(ctx, tr, entry, appear, slide);
        }

        drawSession(ctx, tr, appear);
        drawFooter(ctx, tr, appear, mouseX, mouseY);
    }

    private void drawBackdrop(DrawContext ctx, int mouseX, int mouseY) {
        ctx.fillGradient(0, 0, width, height, 0xFF090A0D, 0xFF08080B);
        float px = (mouseX - width * 0.5F) / Math.max(1.0F, width);
        float py = (mouseY - height * 0.5F) / Math.max(1.0F, height);
        int glowX = width / 2 + Math.round(px * 22.0F);
        int glowY = height + Math.round(py * 12.0F);
        for (int i = 8; i >= 1; i--) {
            int radiusX = width / 3 + i * 22;
            int top = Math.max(0, glowY - i * 15);
            ctx.fillGradient(Math.max(0, glowX - radiusX), top,
                    Math.min(width, glowX + radiusX), height,
                    0x00000000, ((5 + i * 2) << 24) | 0x00A20D2C);
        }
        for (int i = 0; i < 34; i++) {
            float phase = time * (0.25F + (i % 5) * 0.06F) + i * 2.17F;
            int x = Math.floorMod((int) (i * 97 + Math.sin(phase) * 24 + px * 18), Math.max(1, width));
            int y = Math.floorMod((int) (i * 53 - time * (5 + i % 4) + Math.cos(phase) * 12), Math.max(1, height));
            int color = i % 4 == 0 ? 0xA6FF2A55 : 0x668D263C;
            ctx.fill(x, y, x + 3, y + 3, color);
        }
        ctx.fill(0, height - 2, width, height, 0x442A0711);
    }

    private void drawEntry(DrawContext ctx, TextRenderer tr, Entry e, float appear, int slide) {
        float hover = Easing.easeOutCubic(e.hover);
        int x = e.x + Math.round(hover * 4.0F);
        int y = e.y + slide;
        int alpha = Math.round(appear * (0.78F + hover * 0.18F) * 255.0F);
        int bg = (alpha << 24) | 0x0012141A;
        RenderUtil.roundedRect(ctx, x, y, e.w, e.h, 8, bg);
        RenderUtil.roundedOutline(ctx, x, y, e.w, e.h, 8, 1,
                Easing.mixColor(BORDER, 0x88FF2A55, hover));
        if (hover > 0.02F) {
            RenderUtil.roundedRect(ctx, x + 1, y + 7, 3, e.h - 14, 1,
                    RenderUtil.withAlpha(HOT, Math.round(230.0F * hover * appear)));
        }
        if (tr != null) {
            int color = RenderUtil.withAlpha(Easing.mixColor(MUTED, TEXT, hover), Math.round(255 * appear));
            ctx.drawText(tr, e.label, x + 18, y + (e.h - tr.fontHeight) / 2, color, false);
            ctx.drawText(tr, "›", x + e.w - 20, y + (e.h - tr.fontHeight) / 2, RED, false);
        }
    }

    private void drawSession(DrawContext ctx, TextRenderer tr, float appear) {
        int w = Math.min(190, Math.max(128, width / 4));
        int x = width - w - 14;
        int y = 14;
        RenderUtil.roundedRect(ctx, x, y, w, 48, 8, 0xB812141A);
        RenderUtil.roundedOutline(ctx, x, y, w, 48, 8, 1, 0x553B3037);
        RenderUtil.roundedRect(ctx, x + 9, y + 9, 30, 30, 6, 0xFF2A111A);
        if (sessionSkin != null) PlayerSkinDrawer.draw(ctx, sessionSkin, x + 9, y + 9, 30);
        else drawFlowerMark(ctx, x + 24, y + 24, 0.42F);
        if (tr != null && client != null) {
            String name = client.getSession().getUsername();
            ctx.drawText(tr, HudDraw.trim(name, w - 54), x + 47, y + 12,
                    RenderUtil.withAlpha(TEXT, Math.round(appear * 255)), false);
            ctx.drawText(tr, "NECROZCLIENT • READY", x + 47, y + 27,
                    RenderUtil.withAlpha(0xFF70B98A, Math.round(appear * 220)), false);
        }
    }

    private void drawFooter(DrawContext ctx, TextRenderer tr, float appear, int mouseX, int mouseY) {
        if (tr == null) return;
        footerX = (width - 100) / 2;
        footerY = height - 38;
        for (int i = 0; i < 3; i++) {
            String glyph = switch (i) { case 0 -> "A"; case 1 -> "⚙"; default -> "×"; };
            int x = footerX + i * 36;
            boolean hovered = mouseX >= x && mouseX < x + 28 && mouseY >= footerY && mouseY < footerY + 24;
            RenderUtil.roundedRect(ctx, x, footerY, 28, 24, 6,
                    RenderUtil.withAlpha(hovered ? 0xFF3A1822 : 0xFF17151A, Math.round(appear * 230)));
            RenderUtil.roundedOutline(ctx, x, footerY, 28, 24, 6, 1,
                    RenderUtil.withAlpha(hovered ? HOT : BORDER, Math.round(appear * 255)));
            int color = RenderUtil.withAlpha(hovered ? TEXT : MUTED, Math.round(appear * 255));
            ctx.drawText(tr, glyph, x + (28 - tr.getWidth(glyph)) / 2,
                    footerY + (24 - tr.fontHeight) / 2, color, false);
        }
        int color = RenderUtil.withAlpha(MUTED, Math.round(appear * 190));
        ctx.drawText(tr, "NECROZ / 1.21.4", 14, height - 18, color, false);
    }

    private static void drawFlowerMark(DrawContext ctx, int cx, int cy, float scale) {
        int unit = Math.max(2, Math.round(3.0F * scale));
        for (int i = 0; i < 6; i++) {
            double a = -Math.PI / 2.0D + i * Math.PI / 3.0D;
            int x = cx + Math.round((float) Math.cos(a) * 7.0F * scale);
            int y = cy + Math.round((float) Math.sin(a) * 7.0F * scale);
            ctx.fill(x, y, x + unit * 2, y + unit, i % 2 == 0 ? HOT : RED);
        }
        ctx.fill(cx - unit, cy - unit, cx + unit * 2, cy + unit * 2, 0xFF4A0404);
        ctx.fill(cx, cy - unit * 2, cx + unit, cy - unit, 0xFFFF7184);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && open > 0.55F) {
            if (mouseY >= footerY && mouseY < footerY + 24) {
                for (int i = 0; i < 3; i++) {
                    int x = footerX + i * 36;
                    if (mouseX < x || mouseX >= x + 28) continue;
                    if (client != null) {
                        switch (i) {
                            case 0 -> client.setScreen(new LanguageOptionsScreen(
                                    this, client.options, client.getLanguageManager()));
                            case 1 -> client.setScreen(new OptionsScreen(this, client.options));
                            case 2 -> client.scheduleStop();
                            default -> {
                            }
                        }
                    }
                    return true;
                }
            }
            for (Entry entry : entries) {
                if (entry != null && entry.contains(mouseX, mouseY)) {
                    entry.action.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
