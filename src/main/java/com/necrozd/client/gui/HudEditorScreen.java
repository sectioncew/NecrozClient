package com.necrozd.client.gui;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.ClientPreferences;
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

public final class HudEditorScreen extends Screen {
    private static final String[] WIDGETS = {
            "hud", "coordinates", "array_list", "target_hud", "potion_hud", "keystrokes"
    };
    private static final String[] LABELS = {
            "Watermark", "Coordinates", "ArrayList", "Target HUD", "Potion HUD", "Keystrokes"
    };
    private static final int[] WIDTHS = {214, 142, 128, 218, 154, 88};
    private static final int[] HEIGHTS = {42, 20, 70, 62, 54, 94};

    private String selected;
    private int selectedIndex;
    private int panelX, panelY, panelW, panelH;
    private int listX, listY, listW;
    private int canvasX, canvasY, canvasW, canvasH;
    private int scaleX, scaleY, scaleW, scaleH;
    private int toggleX, toggleY, toggleW, toggleH;
    private int resetX, resetY, resetW, resetH;
    private int screenWidth, screenHeight;
    private float canvasScale;
    private int previewX, previewY, previewW, previewH;
    private boolean dragging;
    private float dragOffsetX, dragOffsetY;
    private boolean guideCenterX, guideCenterY;
    private boolean guideLeft, guideRight, guideTop, guideBottom;
    private boolean guideGridX, guideGridY;
    private int gridGuideX, gridGuideY;
    private long openTime;

    public HudEditorScreen(String focusedId) {
        super(Text.literal("NecrozClient HUD Editor"));
        selected = focusedId == null ? WIDGETS[0] : focusedId;
    }

    @Override
    protected void init() {
        super.init();
        panelW = Math.min(760, Math.max(300, width - 24));
        panelH = Math.min(470, Math.max(260, height - 24));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        listX = panelX + 14;
        listY = panelY + 58;
        listW = panelW < 520 ? 106 : 136;
        canvasX = listX + listW + 16;
        canvasY = panelY + 58;
        canvasW = Math.max(140, panelW - (canvasX - panelX) - 16);
        canvasH = panelH - 150;
        scaleX = canvasX;
        scaleY = canvasY + canvasH + 22;
        scaleW = canvasW;
        scaleH = 12;
        toggleX = canvasX;
        toggleY = panelY + panelH - 38;
        toggleW = 90;
        toggleH = 24;
        resetX = toggleX + toggleW + 8;
        resetY = toggleY;
        resetW = 90;
        resetH = 24;
        selectedIndex = findWidget(selected);
        selected = WIDGETS[selectedIndex];
        openTime = Util.getMeasuringTimeMs();
        dragging = false;
    }

    private static int findWidget(String id) {
        for (int i = 0; i < WIDGETS.length; i++) if (WIDGETS[i].equals(id)) return i;
        return 0;
    }

    private float widgetScale(int index, ClientPreferences prefs) {
        return HudDraw.fitScale(prefs.hudScale(WIDGETS[index]), WIDTHS[index], HEIGHTS[index],
                Math.max(1, screenWidth), Math.max(1, screenHeight));
    }

    private int widgetWidth(int index, ClientPreferences prefs) {
        return Math.max(1, Math.round(WIDTHS[index] * widgetScale(index, prefs)));
    }

    private int widgetHeight(int index, ClientPreferences prefs) {
        return Math.max(1, Math.round(HEIGHTS[index] * widgetScale(index, prefs)));
    }

    private int defaultX(int index, ClientPreferences prefs) {
        int w = widgetWidth(index, prefs);
        return switch (index) {
            case 0, 1, 5 -> index == 1 ? 3 : 8;
            case 2, 4 -> screenWidth - w - 8;
            case 3 -> (screenWidth - w) / 2;
            default -> screenWidth - w - 8;
        };
    }

    private int defaultY(int index, ClientPreferences prefs) {
        int h = widgetHeight(index, prefs);
        return switch (index) {
            case 0 -> 8;
            case 1 -> 29;
            case 2 -> 8;
            case 3 -> screenHeight - h - 38;
            case 4 -> (screenHeight - h) / 2;
            default -> screenHeight - h - 8;
        };
    }

    private int widgetX(int index, ClientPreferences prefs) {
        int w = widgetWidth(index, prefs);
        return prefs.hudX(WIDGETS[index], defaultX(index, prefs), screenWidth, w);
    }

    private int widgetY(int index, ClientPreferences prefs) {
        int h = widgetHeight(index, prefs);
        return prefs.hudY(WIDGETS[index], defaultY(index, prefs), screenHeight, h);
    }

    private void drawWidgetPreview(DrawContext ctx, int index, ClientPreferences prefs,
                                   int mouseX, int mouseY, Theme theme) {
        int actualX = widgetX(index, prefs);
        int actualY = widgetY(index, prefs);
        int actualW = widgetWidth(index, prefs);
        int actualH = widgetHeight(index, prefs);
        int x = previewX + Math.round(actualX * canvasScale);
        int y = previewY + Math.round(actualY * canvasScale);
        int w = Math.max(12, Math.round(actualW * canvasScale));
        int h = Math.max(10, Math.round(actualH * canvasScale));
        boolean active = index == selectedIndex;
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        int fill = active ? 0xD52A111B : 0xB814161D;
        GuiRenderPipeline.roundRect(ctx, x, y, w, h, 5, fill);
        GuiRenderPipeline.roundBorder(ctx, x, y, w, h, 5, active ? 0xFFFF2A55 : hover ? 0x66FFFFFF : 0x22FFFFFF);
        ctx.fill(x + 2, y + 3, x + 3, y + h - 3, active ? 0xFFFF2A55 : 0xFF8A243B);
        String label = switch (index) {
            case 0 -> "NECROZCLIENT  144 FPS";
            case 1 -> "XYZ  120 64 -240";
            case 2 -> "SPEED   1.2";
            case 3 -> "Player_Name  20 HP";
            case 4 -> "Speed II     0:42";
            default -> "W A S D";
        };
        int textX = x + 6;
        if (index == 3 && w > 80 && h > 30) {
            GuiRenderPipeline.roundRect(ctx, x + 6, y + 7, 18, 18, 4, 0xFF3A1822);
            GuiRenderPipeline.roundBorder(ctx, x + 6, y + 7, 18, 18, 4, 0x88FF2A55);
            GuiRenderPipeline.text(ctx, "P", x + 12, y + 12, 0xFFFFDCE5);
            textX = x + 29;
        }
        GuiRenderPipeline.text(ctx, GuiRenderPipeline.truncate(label, Math.max(8, x + w - 6 - textX)),
                textX, y + Math.max(3, (h - 8) / 2), active ? 0xFFF8EDF1 : 0xFFB5AEB4);
        if (index == 3 && w > 80 && h > 30) {
            GuiRenderPipeline.roundRect(ctx, x + 7, y + h - 11, w - 14, 3, 1, 0xFF343843);
            GuiRenderPipeline.roundRect(ctx, x + 7, y + h - 11, (w - 14) * 3 / 4, 3, 1, 0xFFE11D48);
        }
        if (active || hover) {
            GuiRenderPipeline.text(ctx, LABELS[index] + "  " + String.format(java.util.Locale.ROOT,
                    "%.2fx", prefs.hudScale(WIDGETS[index])), x, y - 11, active ? 0xFFFF2A55 : 0xFFD8D1D6);
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        float open = Easing.easeOutCubic(Math.min(1.0F,
                (Util.getMeasuringTimeMs() - openTime) / 180.0F));
        KawaseBlur.renderBackdrop(open);
        Theme theme = ThemeManager.current();
        ClientPreferences prefs = ClientPreferences.get();
        screenWidth = Math.max(1, ctx.getScaledWindowWidth());
        screenHeight = Math.max(1, ctx.getScaledWindowHeight());
        canvasScale = Math.min(canvasW / (float) screenWidth, canvasH / (float) screenHeight);
        canvasScale = Math.max(0.01F, canvasScale);

        ctx.fill(0, 0, width, height, 0x82000000);
        GuiRenderPipeline.shadow(ctx, panelX + 2, panelY + 3, panelW, panelH, 12, 10, 0x88000000);
        GuiRenderPipeline.roundRect(ctx, panelX, panelY, panelW, panelH, 12,
                alpha(theme.panelBg, Math.round(open * theme.panelBgAlpha)));
        GuiRenderPipeline.roundBorder(ctx, panelX, panelY, panelW, panelH, 12, 0x22FFFFFF);
        HudDraw.gradientText(ctx, "HUD EDITOR", panelX + 16, panelY + 15,
                theme.accentFrom, theme.accentTo, false, Math.round(255 * open));
        GuiRenderPipeline.text(ctx, "Drag widgets to position · Scroll to scale · Right-click to reset",
                panelX + 16, panelY + 32, alpha(theme.textFaint, Math.round(210 * open)));

        for (int i = 0; i < WIDGETS.length; i++) {
            int y = listY + i * 31;
            boolean active = i == selectedIndex;
            boolean hover = GuiRenderPipeline.inside(mouseX, mouseY, listX, y, listW, 27);
            GuiRenderPipeline.roundRect(ctx, listX, y, listW, 27, 6,
                    active ? 0xD53A1421 : hover ? 0xAA29232B : 0x6614161D);
            GuiRenderPipeline.roundBorder(ctx, listX, y, listW, 27, 6,
                    active ? 0x99FF2A55 : 0x22FFFFFF);
            GuiRenderPipeline.text(ctx, LABELS[i], listX + 9, y + 9,
                    active ? 0xFFF8EDF1 : 0xFF9A9299);
        }

        previewX = canvasX + Math.round((canvasW - screenWidth * canvasScale) / 2.0F);
        previewY = canvasY + Math.round((canvasH - screenHeight * canvasScale) / 2.0F);
        previewW = Math.max(1, Math.round(screenWidth * canvasScale));
        previewH = Math.max(1, Math.round(screenHeight * canvasScale));
        GuiRenderPipeline.roundRect(ctx, canvasX, canvasY, canvasW, canvasH, 8, 0xAA090A0D);
        GuiRenderPipeline.roundBorder(ctx, canvasX, canvasY, canvasW, canvasH, 8, 0x33FFFFFF);
        ctx.enableScissor(canvasX + 1, canvasY + 1, canvasX + canvasW - 1, canvasY + canvasH - 1);
        try {
            GuiRenderPipeline.roundRect(ctx, previewX, previewY, previewW, previewH, 4, 0xFF101218);
            for (int gx = 0; gx < 10; gx++) {
                int px = previewX + gx * previewW / 10;
                ctx.fill(px, previewY, px + 1, previewY + previewH, 0x0FFFFFFF);
            }
            for (int gy = 0; gy < 8; gy++) {
                int py = previewY + gy * previewH / 8;
                ctx.fill(previewX, py, previewX + previewW, py + 1, 0x0FFFFFFF);
            }
            for (int i = 0; i < WIDGETS.length; i++) {
                drawWidgetPreview(ctx, i, prefs, mouseX, mouseY, theme);
            }
            if (guideCenterX) ctx.fill(previewX + previewW / 2, previewY, previewX + previewW / 2 + 1,
                    previewY + previewH, 0xAAFF2A55);
            if (guideCenterY) ctx.fill(previewX, previewY + previewH / 2, previewX + previewW,
                    previewY + previewH / 2 + 1, 0xAAFF2A55);
            if (guideGridX) {
                int gx = previewX + Math.round(gridGuideX * canvasScale);
                ctx.fill(gx, previewY, gx + 1, previewY + previewH, 0x668A8A8A);
            }
            if (guideGridY) {
                int gy = previewY + Math.round(gridGuideY * canvasScale);
                ctx.fill(previewX, gy, previewX + previewW, gy + 1, 0x668A8A8A);
            }
            if (guideLeft || guideRight) {
                int gx = guideLeft ? previewX + Math.round(widgetX(selectedIndex, prefs) * canvasScale)
                        : previewX + Math.round((widgetX(selectedIndex, prefs) + widgetWidth(selectedIndex, prefs)) * canvasScale);
                ctx.fill(gx, previewY, gx + 1, previewY + previewH, 0xAAFF2A55);
            }
            if (guideTop || guideBottom) {
                int gy = guideTop ? previewY + Math.round(widgetY(selectedIndex, prefs) * canvasScale)
                        : previewY + Math.round((widgetY(selectedIndex, prefs) + widgetHeight(selectedIndex, prefs)) * canvasScale);
                ctx.fill(previewX, gy, previewX + previewW, gy + 1, 0xAAFF2A55);
            }
        } finally {
            ctx.disableScissor();
        }

        double scale = prefs.hudScale(selected);
        GuiRenderPipeline.text(ctx, "SCALE", scaleX, scaleY - 5, 0xFFB7AEB5);
        String scaleText = String.format(java.util.Locale.ROOT, "%.2fx", scale);
        GuiRenderPipeline.text(ctx, scaleText, scaleX + scaleW - GuiRenderPipeline.width(scaleText), scaleY - 5, 0xFFFF2A55);
        int trackY = scaleY + 10;
        GuiRenderPipeline.roundRect(ctx, scaleX, trackY, scaleW, 4, 2, 0xFF343843);
        int fill = Math.round((float) ((scale - 0.6D) / 1.2D) * scaleW);
        if (fill > 0) GuiRenderPipeline.roundRect(ctx, scaleX, trackY, fill, 4, 2, 0xFFE11D48);
        GuiRenderPipeline.roundRect(ctx, scaleX + fill - 4, trackY - 3, 8, 10, 4, 0xFFF4F1F3);

        Module module = NecrozDLCClient.MODULES.byId(selected);
        boolean enabled = module != null && module.isEnabled();
        GuiRenderPipeline.roundRect(ctx, toggleX, toggleY, toggleW, toggleH, 6,
                enabled ? 0xFF8A1734 : 0xFF242832);
        GuiRenderPipeline.roundBorder(ctx, toggleX, toggleY, toggleW, toggleH, 6, 0x33FFFFFF);
        GuiRenderPipeline.text(ctx, enabled ? "ENABLED" : "DISABLED", toggleX + 13, toggleY + 8, 0xFFF4F1F3);
        GuiRenderPipeline.roundRect(ctx, resetX, resetY, resetW, resetH, 6, 0xFF242832);
        GuiRenderPipeline.roundBorder(ctx, resetX, resetY, resetW, resetH, 6, 0x33FFFFFF);
        GuiRenderPipeline.text(ctx, "RESET ALL", resetX + 15, resetY + 8, 0xFFD8D1D6);
    }

    private static int alpha(int color, int value) {
        return (Math.max(0, Math.min(255, value)) << 24) | (color & 0x00FFFFFF);
    }

    private void applyScale(double mouseX) {
        float fraction = Easing.clamp01((float) ((mouseX - scaleX) / Math.max(1, scaleW)));
        ClientPreferences.get().setHudScale(selected, 0.6D + fraction * 1.2D);
    }

    private void applyDrag(double mouseX, double mouseY) {
        ClientPreferences prefs = ClientPreferences.get();
        int index = selectedIndex;
        int w = widgetWidth(index, prefs);
        int h = widgetHeight(index, prefs);
        int x = Math.round((float) ((mouseX - previewX) / canvasScale - dragOffsetX));
        int y = Math.round((float) ((mouseY - previewY) / canvasScale - dragOffsetY));
        x = Math.max(0, Math.min(Math.max(0, screenWidth - w), x));
        y = Math.max(0, Math.min(Math.max(0, screenHeight - h), y));
        guideCenterX = guideCenterY = guideLeft = guideRight = guideTop = guideBottom = false;
        guideGridX = guideGridY = false;
        int centerX = (screenWidth - w) / 2;
        int centerY = (screenHeight - h) / 2;
        if (Math.abs(x - centerX) <= 7) { x = centerX; guideCenterX = true; }
        else { x = Math.round(x / 8.0F) * 8; guideGridX = true; gridGuideX = x; }
        if (Math.abs(y - centerY) <= 7) { y = centerY; guideCenterY = true; }
        else { y = Math.round(y / 8.0F) * 8; guideGridY = true; gridGuideY = y; }
        for (int other = 0; other < WIDGETS.length; other++) {
            if (other == index) continue;
            int ox = widgetX(other, prefs), oy = widgetY(other, prefs);
            int ow = widgetWidth(other, prefs), oh = widgetHeight(other, prefs);
            if (Math.abs(x - ox) <= 6) { x = ox; guideLeft = true; }
            if (Math.abs(x - (ox + ow)) <= 6) { x = ox + ow; guideLeft = true; }
            if (Math.abs(x + w - ox) <= 6) { x = ox - w; guideRight = true; }
            if (Math.abs(x + w - (ox + ow)) <= 6) { x = ox + ow - w; guideRight = true; }
            if (Math.abs(y - oy) <= 6) { y = oy; guideTop = true; }
            if (Math.abs(y - (oy + oh)) <= 6) { y = oy + oh; guideTop = true; }
            if (Math.abs(y + h - oy) <= 6) { y = oy - h; guideBottom = true; }
            if (Math.abs(y + h - (oy + oh)) <= 6) { y = oy + oh - h; guideBottom = true; }
        }
        x = Math.max(0, Math.min(Math.max(0, screenWidth - w), x));
        y = Math.max(0, Math.min(Math.max(0, screenHeight - h), y));
        prefs.setHudPositionTransient(selected, x, y, screenWidth, screenHeight);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1) {
            for (int i = 0; i < WIDGETS.length; i++) {
                int x = previewX + Math.round(widgetX(i, ClientPreferences.get()) * canvasScale);
                int y = previewY + Math.round(widgetY(i, ClientPreferences.get()) * canvasScale);
                int w = Math.max(12, Math.round(widgetWidth(i, ClientPreferences.get()) * canvasScale));
                int h = Math.max(10, Math.round(widgetHeight(i, ClientPreferences.get()) * canvasScale));
                if (!GuiRenderPipeline.inside(mouseX, mouseY, x, y, w, h)) continue;
                selectedIndex = i;
                selected = WIDGETS[i];
                ClientPreferences.get().resetHudPosition(selected);
                return true;
            }
            if (GuiRenderPipeline.inside(mouseX, mouseY, canvasX, canvasY, canvasW, canvasH)) {
                ClientPreferences.get().resetHudPosition(selected);
            }
            return true;
        }
        if (button != 0) return true;
        for (int i = 0; i < WIDGETS.length; i++) {
            int x = previewX + Math.round(widgetX(i, ClientPreferences.get()) * canvasScale);
            int y = previewY + Math.round(widgetY(i, ClientPreferences.get()) * canvasScale);
            int w = Math.max(12, Math.round(widgetWidth(i, ClientPreferences.get()) * canvasScale));
            int h = Math.max(10, Math.round(widgetHeight(i, ClientPreferences.get()) * canvasScale));
            if (GuiRenderPipeline.inside(mouseX, mouseY, x, y, w, h)) {
                selectedIndex = i;
                selected = WIDGETS[i];
                dragging = true;
                dragOffsetX = (float) ((mouseX - previewX) / canvasScale - widgetX(i, ClientPreferences.get()));
                dragOffsetY = (float) ((mouseY - previewY) / canvasScale - widgetY(i, ClientPreferences.get()));
                return true;
            }
        }
        if (GuiRenderPipeline.inside(mouseX, mouseY, listX, listY, listW, WIDGETS.length * 31)) {
            int index = (int) ((mouseY - listY) / 31.0D);
            if (index >= 0 && index < WIDGETS.length) {
                selectedIndex = index;
                selected = WIDGETS[index];
                return true;
            }
        }
        if (GuiRenderPipeline.inside(mouseX, mouseY, toggleX, toggleY, toggleW, toggleH)) {
            Module module = NecrozDLCClient.MODULES.byId(selected);
            if (module != null) module.toggle();
            return true;
        }
        if (GuiRenderPipeline.inside(mouseX, mouseY, resetX, resetY, resetW, resetH)) {
            ClientPreferences.get().resetHudPositions();
            return true;
        }
        if (GuiRenderPipeline.inside(mouseX, mouseY, scaleX, scaleY - 4, scaleW, 20)) {
            applyScale(mouseX);
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragging) {
            applyDrag(mouseX, mouseY);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging) {
            dragging = false;
            ClientPreferences prefs = ClientPreferences.get();
            prefs.setHudPosition(selected, prefs.hudX(selected, 0, screenWidth),
                    prefs.hudY(selected, 0, screenHeight), screenWidth, screenHeight);
            guideCenterX = guideCenterY = guideLeft = guideRight = guideTop = guideBottom = false;
            guideGridX = guideGridY = false;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (GuiRenderPipeline.inside(mouseX, mouseY, canvasX, canvasY, canvasW, canvasH)) {
            double next = ClientPreferences.get().hudScale(selected) + (verticalAmount > 0 ? 0.05D : -0.05D);
            ClientPreferences.get().setHudScale(selected, Math.max(0.6D, Math.min(1.8D, next)));
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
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
