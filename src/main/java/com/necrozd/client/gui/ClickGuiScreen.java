package com.necrozd.client.gui;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.ConfigManager;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.core.Setting;
import com.necrozd.client.util.Easing;
import com.necrozd.client.util.HudDraw;
import com.necrozd.client.util.LiquidGlass;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.Window;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Dark-violet liquid glass ClickGUI: 5 columns + search, no header/logo. */
public final class ClickGuiScreen extends Screen {

    private static final int PANEL_WIDTH = 132;
    private static final int PANEL_GAP = 8;
    private static final int PANEL_TOP = 18;
    private static final int PANEL_BOTTOM_GAP = 42;
    private static final int HEADER_HEIGHT = 24;
    private static final int MODULE_HEIGHT = 18;
    private static final int MODULE_GAP = 2;

    private static final ModuleCategory[] COLUMNS = {
            ModuleCategory.COMBAT,
            ModuleCategory.MOVEMENT,
            ModuleCategory.RENDER,
            ModuleCategory.PLAYER,
            ModuleCategory.MISC
    };

    private final Map<Module, ModuleEntry> entries = new HashMap<>();
    private final Map<ModuleCategory, Float> scroll = new EnumMap<>(ModuleCategory.class);
    private final Map<ModuleCategory, Float> targetScroll = new EnumMap<>(ModuleCategory.class);
    private final Map<ModuleCategory, ColumnLayout> layouts = new EnumMap<>(ModuleCategory.class);

    private String search = "";
    private boolean searchFocused;
    private boolean binding;
    private Module bindModule;
    private int searchX, searchY, searchWidth = 240, searchHeight = 20;
    private long lastFrame;
    private long openTime;
    private long closeTime;
    private boolean closing;

    public ClickGuiScreen() {
        super(Text.literal("ClickGUI"));
    }

    @Override
    protected void init() {
        super.init();
        openTime = Util.getMeasuringTimeMs();
        closeTime = 0L;
        closing = false;
        lastFrame = 0L;
        searchFocused = false;
        binding = false;
        bindModule = null;
        rebuildLayouts();
    }

    private void rebuildLayouts() {
        for (ModuleCategory category : COLUMNS) {
            List<Module> modules = new ArrayList<>();
            if (category == ModuleCategory.RENDER) {
                modules.addAll(NecrozDLCClient.MODULES.byCategory(ModuleCategory.RENDER));
                modules.addAll(NecrozDLCClient.MODULES.byCategory(ModuleCategory.HUD));
            } else {
                modules.addAll(NecrozDLCClient.MODULES.byCategory(category));
            }
            modules.sort(Comparator.comparing(m -> m.getEnglishName().toLowerCase(Locale.ROOT)));

            List<ModuleEntry> visible = new ArrayList<>();
            String q = search.trim().toLowerCase(Locale.ROOT);
            for (Module m : modules) {
                if (q.isEmpty()
                        || m.getEnglishName().toLowerCase(Locale.ROOT).contains(q)
                        || m.getId().contains(q)) {
                    visible.add(entries.computeIfAbsent(m, ModuleEntry::new));
                }
            }
            layouts.computeIfAbsent(category, k -> new ColumnLayout()).entries = visible;
        }
    }

    private static float approach(float current, float target, float delta, float speed) {
        return current + (target - current) * Math.min(1f, speed * delta);
    }

    private static int withAlpha(int color, float alpha) {
        return LiquidGlass.withAlpha(color, alpha);
    }

    private String columnTitle(ModuleCategory category) {
        return category == ModuleCategory.RENDER ? "Visuals" : category.englishName();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (HudDraw.font() == null) return;

        long now = Util.getMeasuringTimeMs();
        float fd = lastFrame == 0L ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;

        float opening;
        if (closing) {
            opening = 1f - Easing.easeOutCubic(Math.min(1f, (now - closeTime) / 170f));
            if (opening <= 0.001f) {
                if (client != null) client.setScreen(null);
                return;
            }
        } else {
            opening = Easing.easeOutCubic(Math.min(1f, (now - openTime) / 170f));
        }

        ctx.fill(0, 0, width, height, withAlpha(LiquidGlass.OVERLAY, 0.55f * opening));

        int total = Math.min(width - 16, COLUMNS.length * PANEL_WIDTH + (COLUMNS.length - 1) * PANEL_GAP);
        int gap = PANEL_GAP;
        int cw = PANEL_WIDTH;
        if (total < COLUMNS.length * PANEL_WIDTH + (COLUMNS.length - 1) * PANEL_GAP) {
            gap = Math.max(4, Math.min(PANEL_GAP, (width - 16) / 40));
            cw = Math.max(64, (width - 16 - gap * (COLUMNS.length - 1)) / COLUMNS.length);
            total = cw * COLUMNS.length + gap * (COLUMNS.length - 1);
        }

        int sx = (width - total) / 2;
        int py = PANEL_TOP;
        int ph = Math.max(70, height - PANEL_TOP - PANEL_BOTTOM_GAP);
        int by = py + HEADER_HEIGHT;
        int bh = ph - HEADER_HEIGHT - 4;

        int i = 0;
        for (ModuleCategory cat : COLUMNS) {
            int x = sx + i++ * (cw + gap);
            renderColumn(ctx, cat, x, py, cw, ph, by, bh, mouseX, mouseY, fd, opening);
        }
        renderFooter(ctx, opening);
    }

    private void renderColumn(DrawContext ctx, ModuleCategory cat, int x, int y, int w, int h,
                              int bodyY, int bodyH, int mx, int my, float delta, float opening) {
        ColumnLayout layout = layouts.computeIfAbsent(cat, k -> new ColumnLayout());
        HudDraw.panel(ctx, x, y, w, h, Math.round(82 * opening));

        String title = columnTitle(cat);
        int tw = HudDraw.textWidth(title);
        HudDraw.text(ctx, title, x + (w - tw) / 2, y + 7, withAlpha(LiquidGlass.TEXT, opening), false);

        int contentH = 4;
        for (ModuleEntry e : layout.entries) {
            e.expansion = approach(e.expansion, e.expanded ? 1f : 0f, delta, 11f);
            contentH += e.height(w) + MODULE_GAP;
        }
        contentH -= MODULE_GAP;

        float maxScroll = Math.max(0, contentH - bodyH);
        float target = targetScroll.getOrDefault(cat, 0f);
        target = Math.max(0f, Math.min(maxScroll, target));
        targetScroll.put(cat, target);
        float offset = approach(scroll.getOrDefault(cat, 0f), target, delta, 18f);
        if (Math.abs(offset - target) < 0.1f) offset = target;
        scroll.put(cat, offset);

        enableScissor(x + 1, bodyY, w - 2, bodyH);
        try {
            int rowY = bodyY + 2 - Math.round(offset);
            for (ModuleEntry e : layout.entries) {
                e.x = x + 5;
                e.y = rowY;
                e.w = w - 10;
                e.h = e.height(w);
                if (rowY + e.h >= bodyY && rowY <= bodyY + bodyH) {
                    renderEntry(ctx, e, mx, my, delta, opening);
                }
                rowY += e.h + MODULE_GAP;
            }
        } finally {
            RenderSystem.disableScissor();
        }

        layout.contentHeight = contentH;
        layout.bodyY = bodyY;
        layout.bodyH = bodyH;
        layout.x = x;
        layout.w = w;
    }

    private void renderEntry(DrawContext ctx, ModuleEntry e, int mx, int my, float delta, float opening) {
        Module m = e.module;
        boolean hov = RenderUtil.inside(mx, my, e.x, e.y, e.w, MODULE_HEIGHT);
        float hot = approach(e.hover, hov ? 1f : 0f, delta, 15f);
        e.hover = hot;

        if (m.isEnabled() || hot > 0.01f) {
            int alpha = Math.round((m.isEnabled() ? 70 : 22 + hot * 38) * opening);
            RenderUtil.roundRect(ctx, e.x, e.y, e.w, MODULE_HEIGHT, 5,
                    withAlpha(m.isEnabled() ? LiquidGlass.ACCENT : 0xFFFFFFFF, alpha / 255f));
        }

        String bindText = binding && bindModule == m ? "..." : "";
        KeySetting key = m.keybindSetting();
        if (!binding && key != null && !key.isNone() && hov) bindText = key.getKeyName();

        boolean hasSettings = false;
        for (Setting s : m.getSettings()) {
            if (!(s instanceof KeySetting)) { hasSettings = true; break; }
        }

        int rw = bindText.isEmpty()
                ? (hasSettings ? HudDraw.textWidth("...") : 0)
                : HudDraw.textWidth(bindText);
        String name = HudDraw.trim(m.getEnglishName(), e.w - 12 - rw);
        HudDraw.text(ctx, name, e.x + 6, e.y + 5,
                withAlpha(m.isEnabled() ? 0xFFFFFFFF : LiquidGlass.TEXT, opening), false);

        if (!bindText.isEmpty()) {
            HudDraw.text(ctx, bindText, e.x + e.w - rw - 5, e.y + 5,
                    withAlpha(LiquidGlass.ACCENT_2, opening), false);
        } else if (hasSettings) {
            HudDraw.text(ctx, "...", e.x + e.w - 13, e.y + 5,
                    withAlpha(LiquidGlass.TEXT_DIM, opening), false);
        }

        float settingsAlpha = e.expansion * opening;
        if (settingsAlpha <= 0.01f) return;

        int sy = e.y + MODULE_HEIGHT;
        for (Setting s : m.getSettings()) {
            if (s instanceof KeySetting) continue;
            if (s instanceof BooleanSetting b) {
                drawBoolean(ctx, e, b, sy, settingsAlpha);
                sy += 18;
            } else if (s instanceof ModeSetting mo) {
                sy += drawMode(ctx, e, mo, sy, settingsAlpha);
            } else if (s instanceof NumberSetting n) {
                drawNumber(ctx, e, n, sy, settingsAlpha);
                sy += 26;
            }
        }
    }

    private void drawBoolean(DrawContext ctx, ModuleEntry e, BooleanSetting s, int y, float alpha) {
        int x = e.x + 6;
        int w = e.w - 12;
        HudDraw.text(ctx, HudDraw.trim(s.getName(), w - 26), x, y + 4,
                withAlpha(LiquidGlass.TEXT_DIM, alpha), false);
        int tx = e.x + e.w - 24;
        int ty = y + 4;
        RenderUtil.roundRect(ctx, tx, ty, 16, 9, 4,
                withAlpha(s.get() ? LiquidGlass.ACCENT : 0xFF424653, alpha));
        RenderUtil.roundRect(ctx, tx + (s.get() ? 8 : 1), ty + 1, 7, 7, 3,
                withAlpha(0xFFFFFFFF, alpha));
    }

    private int drawMode(DrawContext ctx, ModuleEntry e, ModeSetting s, int y, float alpha) {
        int x = e.x + 6;
        int maxW = e.w - 12;
        HudDraw.text(ctx, HudDraw.trim(s.getName(), maxW), x, y + 1,
                withAlpha(LiquidGlass.TEXT_DIM, alpha), false);
        int chipY = y + 11;
        int cx = x;
        int lines = 1;
        for (String v : s.getModes()) {
            int cw = Math.min(maxW, Math.max(20, HudDraw.textWidth(v) + 10));
            if (cx + cw > x + maxW && cx > x) {
                cx = x;
                chipY += 13;
                lines++;
            }
            boolean sel = s.get().equals(v);
            RenderUtil.roundRect(ctx, cx, chipY, cw, 11, 3,
                    withAlpha(sel ? LiquidGlass.ACCENT : 0xFF252A34, alpha));
            HudDraw.text(ctx, HudDraw.trim(v, cw - 6), cx + 4, chipY + 2,
                    withAlpha(sel ? 0xFFFFFFFF : LiquidGlass.TEXT_DIM, alpha), false);
            cx += cw + 3;
        }
        return 12 + lines * 13 + 2;
    }

    private void drawNumber(DrawContext ctx, ModuleEntry e, NumberSetting s, int y, float alpha) {
        int x = e.x + 6;
        int w = e.w - 12;
        String val = s.format();
        int vw = HudDraw.textWidth(val);
        HudDraw.text(ctx, HudDraw.trim(s.getName(), w - vw - 8), x, y + 1,
                withAlpha(LiquidGlass.TEXT_DIM, alpha), false);
        HudDraw.text(ctx, val, e.x + e.w - 6 - vw, y + 1,
                withAlpha(LiquidGlass.TEXT, alpha), false);
        int ty = y + 16;
        RenderUtil.roundRect(ctx, x, ty, w, 3, 1, withAlpha(0xFF363B46, alpha));
        int fill = Math.round((float) s.getFraction() * w);
        if (fill > 0) RenderUtil.roundRect(ctx, x, ty, fill, 3, 1, withAlpha(LiquidGlass.ACCENT, alpha));
        RenderUtil.roundRect(ctx, x + fill - 2, ty - 2, 5, 5, 3, withAlpha(0xFFFFFFFF, alpha));
    }

    private void renderFooter(DrawContext ctx, float opening) {
        searchWidth = Math.min(240, Math.max(150, width - 30));
        searchX = (width - searchWidth) / 2;
        searchY = height - 34;
        HudDraw.panel(ctx, searchX, searchY, searchWidth, searchHeight, Math.round(82 * opening));
        if (searchFocused) {
            RenderUtil.roundBorder(ctx, searchX, searchY, searchWidth, searchHeight, 8,
                    withAlpha(LiquidGlass.ACCENT_2, opening * 0.8f));
        }
        String shown = search.isEmpty() ? "Search" : search;
        HudDraw.text(ctx, HudDraw.trim(shown, searchWidth - 16), searchX + 8, searchY + 6,
                withAlpha(search.isEmpty() ? LiquidGlass.TEXT_FAINT : LiquidGlass.TEXT, opening), false);
        if (searchFocused && (System.currentTimeMillis() / 350) % 2 == 0) {
            int cx = searchX + 8 + HudDraw.textWidth(shown) + 1;
            if (cx < searchX + searchWidth - 4) {
                ctx.fill(cx, searchY + 5, cx + 1, searchY + 15, 0xFFFFFFFF);
            }
        }
    }

    private static void enableScissor(int x, int y, int w, int h) {
        MinecraftClient client = MinecraftClient.getInstance();
        Window window = client.getWindow();
        double scale = window.getScaleFactor();
        int left = (int) Math.floor(x * scale);
        int top = window.getFramebufferHeight() - (int) Math.ceil((y + h) * scale);
        int right = (int) Math.ceil((x + w) * scale);
        int bottom = window.getFramebufferHeight() - (int) Math.floor(y * scale);
        RenderSystem.enableScissor(left, top, Math.max(0, right - left), Math.max(0, bottom - top));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (closing) return true;
        if (RenderUtil.inside(mx, my, searchX, searchY, searchWidth, searchHeight)) {
            searchFocused = true;
            return true;
        }
        searchFocused = false;

        for (ModuleCategory cat : COLUMNS) {
            ColumnLayout layout = layouts.get(cat);
            if (layout == null) continue;
            if (!RenderUtil.inside(mx, my, layout.x, layout.bodyY, layout.w, layout.bodyH)) continue;
            for (ModuleEntry e : layout.entries) {
                if (!RenderUtil.inside(mx, my, e.x, e.y, e.w, e.h)) continue;
                if (button == 2) { bindModule = e.module; binding = true; return true; }
                if (button == 1) { e.expanded = !e.expanded; return true; }
                if (my < e.y + MODULE_HEIGHT) { e.module.toggle(); return true; }

                int sy = e.y + MODULE_HEIGHT;
                for (Setting s : e.module.getSettings()) {
                    if (s instanceof KeySetting) continue;
                    if (s instanceof BooleanSetting b) {
                        if (RenderUtil.inside(mx, my, e.x, sy, e.w, 18)) { b.toggle(); return true; }
                        sy += 18;
                    } else if (s instanceof ModeSetting mo) {
                        int mh = modeHeight(e, mo);
                        if (RenderUtil.inside(mx, my, e.x + 4, sy, e.w - 8, mh)) {
                            int cx = e.x + 10;
                            int cy = sy + 11;
                            for (String v : mo.getModes()) {
                                int cw = Math.min(e.w - 20, Math.max(20, HudDraw.textWidth(v) + 10));
                                if (cx + cw > e.x + e.w - 6 && cx > e.x + 10) {
                                    cx = e.x + 10;
                                    cy += 13;
                                }
                                if (RenderUtil.inside(mx, my, cx, cy, cw, 11)) { mo.set(v); return true; }
                                cx += cw + 3;
                            }
                            mo.cycle(1);
                            return true;
                        }
                        sy += mh;
                    } else if (s instanceof NumberSetting n) {
                        if (RenderUtil.inside(mx, my, e.x + 6, sy + 14, e.w - 12, 10)) {
                            double frac = (mx - (e.x + 6)) / (double) (e.w - 12);
                            n.setFraction(Math.max(0, Math.min(1, frac)));
                            return true;
                        }
                        sy += 26;
                    }
                }
                return true;
            }
        }
        return true;
    }

    private int modeHeight(ModuleEntry e, ModeSetting mo) {
        int maxW = e.w - 12;
        int cursor = 0;
        int lines = 1;
        for (String v : mo.getModes()) {
            int cw = Math.min(maxW, Math.max(20, HudDraw.textWidth(v) + 10));
            if (cursor + cw > maxW && cursor > 0) { cursor = 0; lines++; }
            cursor += cw + 3;
        }
        return 12 + lines * 13 + 2;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double hAmt, double vAmt) {
        for (ModuleCategory cat : COLUMNS) {
            ColumnLayout layout = layouts.get(cat);
            if (layout == null) continue;
            if (RenderUtil.inside(mx, my, layout.x, layout.bodyY, layout.w, layout.bodyH)) {
                float max = Math.max(0, layout.contentHeight - layout.bodyH);
                float cur = targetScroll.getOrDefault(cat, 0f);
                targetScroll.put(cat, Math.max(0f, Math.min(max, cur - (float) vAmt * 18f)));
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (searchFocused && !binding && chr >= 32 && chr != 127 && search.length() < 32) {
            search += chr;
            rebuildLayouts();
            return true;
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (closing) return true;
        if (binding) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                binding = false;
                bindModule = null;
                return true;
            }
            if (bindModule != null && keyCode != GLFW.GLFW_KEY_UNKNOWN) {
                KeySetting key = bindModule.keybindSetting();
                if (key != null) {
                    key.setKeyCode(keyCode);
                    NecrozDLCClient.rebuildModuleKeyBindings();
                }
            }
            binding = false;
            bindModule = null;
            return true;
        }
        if (searchFocused) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER) {
                searchFocused = false;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
                search = search.substring(0, search.length() - 1);
                rebuildLayouts();
                return true;
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            requestClose();
            return true;
        }
        return true;
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        return true;
    }

    public void requestClose() {
        if (closing) return;
        ConfigManager.flush(true);
        closing = true;
        closeTime = Util.getMeasuringTimeMs();
        binding = false;
        bindModule = null;
        searchFocused = false;
    }

    @Override
    public void removed() {
        ConfigManager.flush(true);
        super.removed();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static final class ModuleEntry {
        final Module module;
        boolean expanded;
        float expansion;
        float hover;
        int x, y, w, h;

        ModuleEntry(Module module) {
            this.module = module;
        }

        int height(int panelWidth) {
            int full = MODULE_HEIGHT;
            if (expanded || expansion > 0.001f) {
                for (Setting s : module.getSettings()) {
                    if (s instanceof KeySetting) continue;
                    if (s instanceof BooleanSetting) {
                        full += 18;
                    } else if (s instanceof NumberSetting) {
                        full += 26;
                    } else if (s instanceof ModeSetting mo) {
                        int maxW = panelWidth - 20;
                        int used = 0;
                        int lines = 1;
                        for (String v : mo.getModes()) {
                            int cw = Math.min(maxW, Math.max(20, HudDraw.textWidth(v) + 10));
                            if (used + cw > maxW && used > 0) { used = 0; lines++; }
                            used += cw + 3;
                        }
                        full += 12 + lines * 13 + 2;
                    }
                }
            }
            return MODULE_HEIGHT + Math.round((full - MODULE_HEIGHT) * Easing.easeOutCubic(expansion));
        }
    }

    private static final class ColumnLayout {
        List<ModuleEntry> entries = new ArrayList<>();
        int contentHeight, bodyY, bodyH, x, w;
    }
}