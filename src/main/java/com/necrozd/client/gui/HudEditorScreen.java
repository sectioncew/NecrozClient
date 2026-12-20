package com.necrozd.client.gui;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.ClientPreferences;
import com.necrozd.client.core.ConfigManager;
import com.necrozd.client.core.Module;
import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.util.Easing;
import com.necrozd.client.util.HudDraw;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

/** Right-click HUD editor: position, scale and visibility per widget. */
public final class HudEditorScreen extends Screen {

    private static final String[] WIDGETS = {
            "hud", "coordinates", "array_list", "target_hud", "potion_hud", "keystrokes"
    };
    private static final String[] LABELS = {
            "Watermark", "Coordinates", "ArrayList", "Target HUD", "Potion HUD", "Keystrokes"
    };

    private String selected;
    private int panelX, panelY, panelW, panelH;
    private int sliderX, sliderY, sliderW, sliderH;
    private int resetX, resetY, resetW, resetH;
    private int toggleX, toggleY, toggleW, toggleH;
    private boolean dragging;
    private long openTime;

    public HudEditorScreen(String focusedId) {
        super(Text.literal("NECROZDLC — HUD Editor"));
        this.selected = focusedId != null ? focusedId : WIDGETS[0];
    }

    @Override
    protected void init() {
        super.init();
        panelW = Math.min(420, Math.max(300, this.width - 40));
        panelH = Math.min(330, Math.max(240, this.height - 40));
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;
        openTime = Util.getMeasuringTimeMs();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float open = Easing.easeOutCubic(Math.min(1f,
                (Util.getMeasuringTimeMs() - openTime) / 180f));
        Theme theme = ThemeManager.current();
        RenderUtil.refreshTheme();

        ctx.fill(0, 0, this.width, this.height,
                RenderUtil.withAlpha(0x000000, Math.round(130 * open)));
        RenderUtil.shadow(ctx, panelX + 2, panelY + 3, panelW, panelH, 12, 10,
                RenderUtil.withAlpha(0x000000, Math.round(150 * open)));
        RenderUtil.glassPanel(ctx, panelX, panelY, panelW, panelH, 10, Math.round(238 * open));

        HudDraw.gradientText(ctx, "HUD EDITOR", panelX + 16, panelY + 14,
                theme.accentFrom, theme.accentTo, false, Math.round(255 * open));
        RenderUtil.text(ctx, "Right-click a widget in chat to edit it", panelX + 16,
                panelY + 30, RenderUtil.withAlpha(theme.textFaint, Math.round(180 * open)));

        int listX = panelX + 14;
        int listY = panelY + 48;
        int listW = 132;
        int rowH = 26;
        for (int i = 0; i < WIDGETS.length; i++) {
            int ry = listY + i * (rowH + 3);
            boolean active = WIDGETS[i].equals(selected);
            boolean hover = RenderUtil.inside(mouseX, mouseY, listX, ry, listW, rowH);
            RenderUtil.roundRect(ctx, listX, ry, listW, rowH, 6,
                    RenderUtil.withAlpha(active ? theme.accentFrom : theme.panelBg,
                            Math.round((active ? 95 : hover ? 65 : 40) * open)));
            RenderUtil.roundBorder(ctx, listX, ry, listW, rowH, 6,
                    RenderUtil.withAlpha(active ? theme.accentTo : theme.border,
                            Math.round(140 * open)));
            RenderUtil.text(ctx, LABELS[i], listX + 9, ry + 8,
                    RenderUtil.withAlpha(active ? theme.text : theme.textDim, Math.round(230 * open)));
        }

        int sx = listX + listW + 18;
        int sy = listY + 6;
        int sw = panelW - (sx - panelX) - 18;
        RenderUtil.text(ctx, "Scale", sx, sy, RenderUtil.withAlpha(theme.text, Math.round(230 * open)));
        ClientPreferences prefs = ClientPreferences.get();
        double scale = prefs.hudScale(selected);
        RenderUtil.text(ctx, String.format(java.util.Locale.ROOT, "%.2fx", scale),
                sx + sw - RenderUtil.width(String.format(java.util.Locale.ROOT, "%.2fx", scale)),
                sy, RenderUtil.withAlpha(theme.accentTo, Math.round(230 * open)));

        sliderX = sx;
        sliderY = sy + 18;
        sliderW = sw;
        sliderH = 16;
        int trackY = sliderY + 6;
        RenderUtil.roundRect(ctx, sliderX, trackY, sliderW, 4, 2,
                RenderUtil.withAlpha(theme.border, Math.round(200 * open)));
        float fraction = (float) ((scale - 0.6D) / 1.2D);
        int fill = Math.round(Easing.clamp01(fraction) * sliderW);
        if (fill > 0) {
            RenderUtil.roundGradient(ctx, sliderX, trackY, fill, 4, 2,
                    RenderUtil.withAlpha(theme.accentFrom, Math.round(220 * open)),
                    RenderUtil.withAlpha(theme.accentTo, Math.round(220 * open)));
        }
        com.necrozd.client.util.RenderUtil.circle(ctx, sliderX + fill, trackY + 2, 5,
                RenderUtil.withAlpha(theme.text, Math.round(245 * open)));

        Module module = NecrozDLCClient.MODULES.byId(selected);
        boolean enabled = module != null && module.isEnabled();
        toggleX = sx;
        toggleY = sliderY + 34;
        toggleW = sw / 2 - 5;
        toggleH = 24;
        RenderUtil.roundRect(ctx, toggleX, toggleY, toggleW, toggleH, 6,
                RenderUtil.withAlpha(enabled ? theme.accentFrom : theme.panelBg,
                        Math.round(190 * open)));
        RenderUtil.roundBorder(ctx, toggleX, toggleY, toggleW, toggleH, 6,
                RenderUtil.withAlpha(theme.border, Math.round(150 * open)));
        RenderUtil.text(ctx, enabled ? "Enabled" : "Disabled",
                toggleX + (toggleW - RenderUtil.width(enabled ? "Enabled" : "Disabled")) / 2,
                toggleY + 7, RenderUtil.withAlpha(theme.text, Math.round(230 * open)));

        resetX = sx + toggleW + 10;
        resetY = toggleY;
        resetW = toggleW;
        resetH = toggleH;
        boolean resetHover = RenderUtil.inside(mouseX, mouseY, resetX, resetY, resetW, resetH);
        RenderUtil.roundRect(ctx, resetX, resetY, resetW, resetH, 6,
                RenderUtil.withAlpha(resetHover ? theme.accentTo : theme.panelBg,
                        Math.round(190 * open)));
        RenderUtil.roundBorder(ctx, resetX, resetY, resetW, resetH, 6,
                RenderUtil.withAlpha(theme.border, Math.round(150 * open)));
        RenderUtil.text(ctx, "Reset", resetX + (resetW - RenderUtil.width("Reset")) / 2,
                resetY + 7, RenderUtil.withAlpha(theme.text, Math.round(230 * open)));

        RenderUtil.text(ctx, "Drag slider to resize · LMB toggle · RMB chat to reopen",
                panelX + 16, panelY + panelH - 24,
                RenderUtil.withAlpha(theme.textFaint, Math.round(160 * open)));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return true;
        int listX = panelX + 14;
        int listY = panelY + 48;
        for (int i = 0; i < WIDGETS.length; i++) {
            int ry = listY + i * 29;
            if (RenderUtil.inside(mouseX, mouseY, listX, ry, 132, 26)) {
                selected = WIDGETS[i];
                return true;
            }
        }
        if (RenderUtil.inside(mouseX, mouseY, toggleX, toggleY, toggleW, toggleH)) {
            Module module = NecrozDLCClient.MODULES.byId(selected);
            if (module != null) module.toggle();
            return true;
        }
        if (RenderUtil.inside(mouseX, mouseY, resetX, resetY, resetW, resetH)) {
            ClientPreferences.get().resetHudPosition(selected);
            return true;
        }
        if (RenderUtil.inside(mouseX, mouseY, sliderX, sliderY - 2, sliderW, sliderH + 4)) {
            dragging = true;
            applySlider(mouseX);
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (dragging) applySlider(mouseX);
        return dragging;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging) {
            dragging = false;
            ClientPreferences.get().flush(true);
            ConfigManager.flush(true);
        }
        return false;
    }

    private void applySlider(double mouseX) {
        float fraction = Easing.clamp01((float) ((mouseX - sliderX) / Math.max(1, sliderW)));
        ClientPreferences.get().setHudScale(selected, 0.6D + fraction * 1.2D);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            ClientPreferences.get().flush(true);
            if (client != null) client.setScreen(null);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
