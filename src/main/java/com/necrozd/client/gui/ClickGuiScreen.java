package com.necrozd.client.gui;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.core.RangeSetting;
import com.necrozd.client.core.Setting;
import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.util.Easing;
import com.necrozd.client.util.HudDraw;
import com.necrozd.client.util.SpringAnimation;
import com.necrozd.client.util.CubicBezier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ClickGuiScreen extends Screen {
    private static final ModuleCategory[] CATEGORIES = ModuleCategory.values();
    private static final int PANEL_BG = 0xE00D0E12;
    private static final int CARD_BG = 0xE014161D;
    private static final int CARD_HOVER = 0xE01A1D26;
    private static final int BORDER = 0x18FFFFFF;
    private static final int ACCENT = 0xFFE11D48;
    private static final int ACCENT_BRIGHT = 0xFFFF2A55;
    private static final int TEXT = 0xFFF4F1F3;
    private static final int MUTED = 0xFF918B93;

    private final Map<Module, CardState> states = new HashMap<>();
    private final Map<ModuleCategory, Float> categoryHover = new EnumMap<>(ModuleCategory.class);
    private final List<Module> visible = new ArrayList<>();
    private ModuleCategory category = ModuleCategory.COMBAT;
    private String search = "";
    private boolean searchFocused;
    private boolean binding;
    private Module bindModule;
    private Module previewModule;
    private NumberSetting draggingSlider;
    private RangeSetting draggingRange;
    private boolean draggingRangeMax;
    private int panelX, panelY, panelW, panelH;
    private int sideX, sideY, sideW, sideH;
    private int searchX, searchY, searchW, searchH;
    private int themeX, editorX, actionY;
    private int contentX, contentY, contentW, contentH;
    private int scroll;
    private float scrollPosition;
    private float scrollVelocity;
    private int contentHeight;
    private float openProgress;
    private final SpringAnimation openSpring = new SpringAnimation(0.0F, 210.0F, 27.0F);
    private float indicatorY;
    private long lastFrameNs;
    private boolean closing;

    private static final class CardState {
        boolean expanded;
        float hover;
        float expansion;
        final SpringAnimation expansionSpring = new SpringAnimation(0.0F, 230.0F, 29.0F);
        final SpringAnimation toggleSpring = new SpringAnimation(0.0F, 260.0F, 30.0F);
        final SpringAnimation bindSpring = new SpringAnimation(0.0F, 180.0F, 24.0F);
        final Map<Setting, SpringAnimation> settingAnimations = new IdentityHashMap<>();
        final Map<Setting, SpringAnimation> secondaryAnimations = new IdentityHashMap<>();

        SpringAnimation animation(Setting setting, float initial) {
            return settingAnimations.computeIfAbsent(setting, key -> new SpringAnimation(initial, 250.0F, 29.0F));
        }

        SpringAnimation secondaryAnimation(Setting setting, float initial) {
            return secondaryAnimations.computeIfAbsent(setting, key -> new SpringAnimation(initial, 250.0F, 29.0F));
        }
        int x, y, w, h;
        int bindX, bindY, bindW, bindH;
        int toggleX, toggleY, toggleW, toggleH;
    }

    public ClickGuiScreen() {
        super(Text.literal("NecrozClient ClickGUI"));
    }

    @Override
    protected void init() {
        super.init();
        panelW = Math.min(820, Math.max(300, width - (width >= 1000 ? 360 : 24)));
        panelH = Math.min(560, Math.max(260, height - 24));
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        sideX = panelX + 12;
        sideY = panelY + 68;
        sideW = panelW < 460 ? 92 : 154;
        sideH = panelH - 82;
        searchH = 26;
        contentX = panelX + sideW + 24;
        searchX = contentX + 58;
        searchY = panelY + 18;
        themeX = panelX + panelW - 108;
        editorX = panelX + panelW - 40;
        searchW = Math.max(24, Math.min(270, themeX - searchX - 8));
        actionY = panelY + 18;
        contentY = panelY + 68;
        contentW = panelW - sideW - 38;
        contentH = panelH - 84;
        scroll = 0;
        scrollPosition = 0.0F;
        scrollVelocity = 0.0F;
        openProgress = 0.0F;
        openSpring.snap(0.0F);
        lastFrameNs = 0L;
        closing = false;
        searchFocused = false;
        binding = false;
        bindModule = null;
        draggingSlider = null;
        previewModule = null;
        rebuildVisible();
    }

    private void rebuildVisible() {
        visible.clear();
        String query = search.trim().toLowerCase(Locale.ROOT);
        for (Module module : NecrozDLCClient.MODULES.byCategory(category)) {
            if ("flag_detector".equals(module.getId())) continue;
            if (query.isEmpty()
                    || module.getEnglishName().toLowerCase(Locale.ROOT).contains(query)
                    || module.getName().toLowerCase(Locale.ROOT).contains(query)
                    || module.getDescription().toLowerCase(Locale.ROOT).contains(query)
                    || module.getId().contains(query)) {
                visible.add(module);
                states.computeIfAbsent(module, ignored -> new CardState());
            }
        }
        scroll = 0;
        scrollPosition = 0.0F;
        scrollVelocity = 0.0F;
        if (category == ModuleCategory.HUD) {
            if (previewModule == null || !visible.contains(previewModule)) {
                previewModule = visible.isEmpty() ? null : visible.get(0);
            }
        } else {
            previewModule = null;
        }
    }

    private static int alpha(int color, float progress) {
        return GuiRenderPipeline.withAlpha(color, Math.round(((color >>> 24) & 255) * Easing.clamp01(progress)));
    }

    private static int modeRows(ModeSetting mode, int maxWidth) {
        int used = 0;
        int rows = 1;
        for (String value : mode.getModes()) {
            int chipWidth = Math.min(maxWidth, Math.max(32, GuiRenderPipeline.width(value) + 12));
            if (used + chipWidth > maxWidth && used > 0) {
                rows++;
                used = 0;
            }
            used += chipWidth + 4;
        }
        return rows;
    }

    private static int settingHeight(Setting setting, int cardWidth) {
        if (setting instanceof BooleanSetting || setting instanceof KeySetting) return 22;
        if (setting instanceof NumberSetting || setting instanceof RangeSetting) return 34;
        if (setting instanceof ModeSetting mode) return 22 + modeRows(mode, Math.max(1, cardWidth - 24)) * 17;
        return 0;
    }

    private int cardHeight(Module module, CardState state, int cardWidth) {
        int base = 62;
        if (!state.expanded && state.expansion <= 0.002F) return base;
        int settingsHeight = 8;
        for (Setting setting : module.getSettings()) {
            if (!(setting instanceof KeySetting) && setting.isVisible()) settingsHeight += settingHeight(setting, cardWidth);
        }
        return base + Math.round(settingsHeight * Easing.easeOutCubic(state.expansion));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = lastFrameNs == 0L ? 0.016F : Math.min(0.05F, (now - lastFrameNs) / 1_000_000_000.0F);
        lastFrameNs = now;
        float targetOpen = closing ? 0.0F : 1.0F;
        openSpring.setTarget(targetOpen);
        openProgress = openSpring.update(dt);
        float eased = CubicBezier.EASE_OUT.transform(openProgress);
        KawaseBlur.renderBackdrop(eased);
        if (closing && openProgress <= 0.002F) {
            if (client != null) client.setScreen(null);
            return;
        }

        Theme theme = ThemeManager.current();
        int scale = Math.round((1.0F - eased) * 7.0F);
        int x = panelX + scale;
        int y = panelY + scale;
        int w = Math.max(1, panelW - scale * 2);
        int h = Math.max(1, panelH - scale * 2);
        ctx.fill(0, 0, width, height, alpha(0xB8000000, eased));
        GuiRenderPipeline.shadow(ctx, x + 2, y + 4, w, h, 14, 12, alpha(0xFF000000, eased * 0.55F));
        GuiRenderPipeline.roundRect(ctx, x, y, w, h, 14, alpha(theme.panelBg, eased));
        GuiRenderPipeline.roundBorder(ctx, x, y, w, h, 14, alpha(BORDER, eased));
        ctx.fill(x + 16, y + 1, x + w - 16, y + 2, alpha(0x28FFFFFF, eased));

        renderSidebar(ctx, mouseX, mouseY, dt, eased, theme);
        renderTopbar(ctx, mouseX, mouseY, eased, theme);
        renderCards(ctx, mouseX, mouseY, dt, eased, theme);
        renderHudPreview(ctx, eased, theme);
        GuiRenderPipeline.renderRipples(ctx);
    }

    private void renderSidebar(DrawContext ctx, int mx, int my, float dt, float alpha, Theme theme) {
        int x = sideX;
        int y = sideY;
        GuiRenderPipeline.roundRect(ctx, x, y, sideW, sideH, 10, ClickGuiScreen.alpha(0xA8111319, alpha));
        GuiRenderPipeline.roundBorder(ctx, x, y, sideW, sideH, 10, ClickGuiScreen.alpha(BORDER, alpha));
        HudDraw.logo(ctx, x + 14, y + 12, 24);
        GuiRenderPipeline.text(ctx, "NECROZCLIENT", x + 44, y + 13, ClickGuiScreen.alpha(TEXT, alpha));
        GuiRenderPipeline.text(ctx, theme.name.toUpperCase(Locale.ROOT), x + 44, y + 26, ClickGuiScreen.alpha(MUTED, alpha * 0.9F));

        int rowY = y + 52;
        int rowH = 30;
        int selectedY = rowY;
        for (ModuleCategory item : CATEGORIES) {
            float hover = categoryHover.getOrDefault(item, 0.0F);
            boolean hovered = GuiRenderPipeline.inside(mx, my, x + 7, rowY, sideW - 14, rowH);
            hover = GuiRenderPipeline.approach(hover, hovered ? 1.0F : 0.0F, dt, 14.0F);
            categoryHover.put(item, hover);
            if (item == category) selectedY = rowY;
            if (item == category || hover > 0.01F) {
                GuiRenderPipeline.roundRect(ctx, x + 7, rowY, sideW - 14, rowH, 7,
                        ClickGuiScreen.alpha(item == category ? 0x38E11D48 : 0x1FFFFFFF,
                                alpha * Math.max(item == category ? 1.0F : 0.0F, hover)));
            }
            int enabled = 0;
            int total = 0;
            for (Module module : NecrozDLCClient.MODULES.all()) {
                if (module.getCategory() != item || "flag_detector".equals(module.getId())) continue;
                total++;
                if (module.isEnabled()) enabled++;
            }
            String label = item.englishName();
            GuiRenderPipeline.text(ctx, label, x + 18, rowY + 10,
                    ClickGuiScreen.alpha(item == category ? TEXT : MUTED, alpha));
            String count = enabled + "/" + total;
            int countW = GuiRenderPipeline.width(count);
            GuiRenderPipeline.text(ctx, count, x + sideW - 18 - countW, rowY + 10,
                    ClickGuiScreen.alpha(item == category ? ACCENT_BRIGHT : MUTED, alpha));
            rowY += rowH + 3;
        }
        indicatorY = GuiRenderPipeline.approach(indicatorY, selectedY, dt, 16.0F);
        GuiRenderPipeline.roundRect(ctx, x + 3, Math.round(indicatorY) + 6, 2, 18, 1,
                ClickGuiScreen.alpha(theme.accentTo, alpha));
        int footerY = y + sideH - 34;
        GuiRenderPipeline.text(ctx, "BUILD 0.8.1", x + 12, footerY,
                ClickGuiScreen.alpha(MUTED, alpha * 0.8F));
        GuiRenderPipeline.text(ctx, "FABRIC 1.21.4", x + 12, footerY + 13,
                ClickGuiScreen.alpha(MUTED, alpha * 0.8F));
    }

    private void renderTopbar(DrawContext ctx, int mx, int my, float alpha, Theme theme) {
        GuiRenderPipeline.text(ctx, "MODULES", contentX, panelY + 17, ClickGuiScreen.alpha(TEXT, alpha));
        GuiRenderPipeline.roundRect(ctx, searchX, searchY, searchW, searchH, 7,
                ClickGuiScreen.alpha(0xFF171A22, alpha));
        GuiRenderPipeline.roundBorder(ctx, searchX, searchY, searchW, searchH, 7,
                ClickGuiScreen.alpha(searchFocused ? theme.accentTo : BORDER, alpha));
        String shown = search.isEmpty() ? "Search modules..." : search;
        GuiRenderPipeline.text(ctx, GuiRenderPipeline.truncate(shown, searchW - 18), searchX + 9, searchY + 9,
                ClickGuiScreen.alpha(search.isEmpty() ? MUTED : TEXT, alpha));
        if (searchFocused && (System.nanoTime() / 450_000_000L & 1L) == 0L) {
            int cursor = searchX + 9 + GuiRenderPipeline.width(shown) + 1;
            if (cursor < searchX + searchW - 5) ctx.fill(cursor, searchY + 7, cursor + 1, searchY + 19, alpha(TEXT, alpha));
        }
        drawAction(ctx, themeX, actionY, 64, 26, "THEME", mx, my, alpha);
        drawAction(ctx, editorX, actionY, 28, 26, "HUD", mx, my, alpha);
        GuiRenderPipeline.text(ctx, category.englishName().toUpperCase(Locale.ROOT),
                contentX, panelY + 53, ClickGuiScreen.alpha(MUTED, alpha));
    }

    private void drawAction(DrawContext ctx, int x, int y, int w, int h, String label,
                            int mx, int my, float alpha) {
        boolean hover = GuiRenderPipeline.inside(mx, my, x, y, w, h);
        GuiRenderPipeline.roundRect(ctx, x, y, w, h, 7,
                ClickGuiScreen.alpha(hover ? 0xFF29202A : 0xFF171A22, alpha));
        GuiRenderPipeline.roundBorder(ctx, x, y, w, h, 7,
                ClickGuiScreen.alpha(hover ? ACCENT_BRIGHT : BORDER, alpha));
        GuiRenderPipeline.text(ctx, GuiRenderPipeline.truncate(label, w - 10),
                x + (w - GuiRenderPipeline.width(GuiRenderPipeline.truncate(label, w - 10))) / 2,
                y + (h - 8) / 2, ClickGuiScreen.alpha(hover ? TEXT : MUTED, alpha));
    }

    private void renderHudPreview(DrawContext ctx, float alpha, Theme theme) {
        if (previewModule == null || !previewModule.isHud() || category != ModuleCategory.HUD) return;
        int availableRight = width - (panelX + panelW) - 20;
        int availableLeft = panelX - 20;
        int previewWidth;
        int previewX;
        if (availableRight >= 150) {
            previewWidth = Math.min(220, availableRight);
            previewX = panelX + panelW + 10;
        } else if (availableLeft >= 150) {
            previewWidth = Math.min(220, availableLeft);
            previewX = panelX - previewWidth - 10;
        } else {
            return;
        }
        int previewHeight = Math.min(220, Math.max(150, panelH - 84));
        int previewY = panelY + 68;
        HudPreviewRenderer.render(ctx, previewModule, previewX, previewY,
                previewWidth, previewHeight, alpha, theme);
    }

    private void renderCards(DrawContext ctx, int mx, int my, float dt, float alpha, Theme theme) {
        scrollPosition += scrollVelocity * dt;
        scrollVelocity *= (float) Math.exp(-9.0F * dt);
        if (Math.abs(scrollVelocity) < 3.0F) scrollVelocity = 0.0F;
        int previousMaxScroll = Math.max(0, contentHeight - contentH);
        scrollPosition = Math.max(0.0F, Math.min(previousMaxScroll, scrollPosition));
        int gap = 10;
        int columns = contentW < 240 ? 1 : 2;
        int colW = Math.max(110, (contentW - gap * (columns - 1)) / columns);
        int rowY = contentY;
        int rowIndex = 0;
        int totalHeight = 0;
        for (Module module : visible) {
            CardState state = states.get(module);
            state.expansionSpring.setTarget(state.expanded ? 1.0F : 0.0F);
            state.expansion = state.expansionSpring.update(dt);
            int height = cardHeight(module, state, colW);
            int col = rowIndex % columns;
            if (col == 0 && rowIndex > 0) rowY += totalHeight + gap;
            if (col == 0) totalHeight = height;
            else totalHeight = Math.max(totalHeight, height);
            state.x = contentX + col * (colW + gap);
            state.y = rowY - Math.round(scrollPosition);
            state.w = colW;
            state.h = height;
            rowIndex++;
        }
        contentHeight = rowIndex == 0 ? 0 : rowY + totalHeight - contentY;
        ctx.enableScissor(contentX, contentY, contentX + contentW, contentY + contentH);
        try {
            for (Module module : visible) {
                CardState state = states.get(module);
                if (state.y + state.h < contentY || state.y > contentY + contentH) continue;
                renderCard(ctx, module, state, mx, my, dt, alpha, theme);
            }
        } finally {
            ctx.disableScissor();
        }
        int maxScroll = Math.max(0, contentHeight - contentH);
        if (scrollPosition < 0.0F) { scrollPosition = 0.0F; scrollVelocity = Math.max(0.0F, scrollVelocity); }
        if (scrollPosition > maxScroll) { scrollPosition = maxScroll; scrollVelocity = Math.min(0.0F, scrollVelocity); }
        scroll = Math.round(scrollPosition);
        if (contentHeight > contentH) {
            int barH = Math.max(24, contentH * contentH / contentHeight);
            int barY = contentY + Math.round((contentH - barH) * (scrollPosition / (float) maxScroll));
            GuiRenderPipeline.roundRect(ctx, contentX + contentW - 2, barY, 2, barH, 1,
                    ClickGuiScreen.alpha(ACCENT_BRIGHT, alpha * 0.75F));
        }
    }

    private void renderCard(DrawContext ctx, Module module, CardState state,
                            int mx, int my, float dt, float alpha, Theme theme) {
        boolean hovered = GuiRenderPipeline.inside(mx, my, state.x, state.y, state.w, 62);
        if (hovered && module.isHud()) previewModule = module;
        state.hover = GuiRenderPipeline.approach(state.hover, hovered ? 1.0F : 0.0F, dt, 14.0F);
        int bg = Easing.mixColor(CARD_BG, CARD_HOVER, Easing.easeOutCubic(state.hover));
        GuiRenderPipeline.roundRect(ctx, state.x, state.y, state.w, state.h, 9, ClickGuiScreen.alpha(bg, alpha));
        GuiRenderPipeline.roundBorder(ctx, state.x, state.y, state.w, state.h, 9,
                ClickGuiScreen.alpha(state.hover > 0.1F ? 0x30FFFFFF : BORDER, alpha));
        if (module.isEnabled()) {
            GuiRenderPipeline.roundRect(ctx, state.x + 1, state.y + 9, 3, 42, 1,
                    ClickGuiScreen.alpha(theme.accentTo, alpha));
        }
        String name = GuiRenderPipeline.truncate(module.getEnglishName(), state.w - 88);
        GuiRenderPipeline.text(ctx, name, state.x + 12, state.y + 10,
                ClickGuiScreen.alpha(module.isEnabled() ? TEXT : 0xFFC7C1C8, alpha));
        String description = GuiRenderPipeline.truncate(module.getDescription(), state.w - 24);
        GuiRenderPipeline.text(ctx, description, state.x + 12, state.y + 27,
                ClickGuiScreen.alpha(MUTED, alpha * 0.95F));

        KeySetting key = module.keybindSetting();
        state.bindSpring.setTarget(binding && bindModule == module ? 1.0F : 0.0F);
        float bindProgress = state.bindSpring.update(dt);
        String bind = binding && bindModule == module ? "PRESS KEY" :
                key == null || key.isNone() ? "NONE" : key.getKeyName();
        int bindW = Math.min(72, GuiRenderPipeline.width(bind) + 12);
        state.bindX = state.x + 11;
        state.bindY = state.y + 43;
        state.bindW = bindW;
        state.bindH = 15;
        GuiRenderPipeline.roundRect(ctx, state.bindX, state.bindY, bindW, 15, 5,
                ClickGuiScreen.alpha(Easing.mixColor(0xFF20232D, 0xFF3F1020, bindProgress), alpha));
        GuiRenderPipeline.text(ctx, GuiRenderPipeline.truncate(bind, bindW - 8), state.bindX + 6, state.bindY + 4,
                ClickGuiScreen.alpha(Easing.mixColor(MUTED, ACCENT_BRIGHT, bindProgress), alpha));

        state.toggleW = 29;
        state.toggleH = 16;
        state.toggleX = state.x + state.w - state.toggleW - 11;
        state.toggleY = state.y + 10;
        state.toggleSpring.setTarget(module.isEnabled() ? 1.0F : 0.0F);
        float toggleProgress = state.toggleSpring.update(dt);
        int toggleColor = Easing.mixColor(0xFF343843, ACCENT, toggleProgress);
        GuiRenderPipeline.roundRect(ctx, state.toggleX, state.toggleY, state.toggleW, state.toggleH, 8,
                ClickGuiScreen.alpha(toggleColor, alpha));
        int knobX = state.toggleX + 2 + Math.round(toggleProgress * 13.0F);
        GuiRenderPipeline.roundRect(ctx, knobX, state.toggleY + 2, 12, 12, 6,
                ClickGuiScreen.alpha(0xFFFFFFFF, alpha));
        String more = state.expanded ? "−" : "+";
        GuiRenderPipeline.text(ctx, more, state.x + state.w - 22, state.y + 43,
                ClickGuiScreen.alpha(ACCENT_BRIGHT, alpha));
        if (state.expansion <= 0.01F) return;

        int sy = state.y + 64;
        for (Setting setting : module.getSettings()) {
            if (setting instanceof KeySetting || !setting.isVisible()) continue;
            if (setting instanceof BooleanSetting bool) {
                drawBoolean(ctx, state, bool, sy, dt, alpha * state.expansion);
                sy += 22;
            } else if (setting instanceof NumberSetting number) {
                drawNumber(ctx, state, number, sy, dt, alpha * state.expansion);
                sy += 34;
            } else if (setting instanceof RangeSetting pair) {
                drawRange(ctx, state, pair, sy, dt, alpha * state.expansion);
                sy += 34;
            } else if (setting instanceof ModeSetting mode) {
                sy += drawMode(ctx, state, mode, sy, dt, alpha * state.expansion);
            }
        }
    }

    private void drawBoolean(DrawContext ctx, CardState state, BooleanSetting setting, int y, float dt, float alpha) {
        SpringAnimation animation = state.animation(setting, setting.get() ? 1.0F : 0.0F);
        animation.setTarget(setting.get() ? 1.0F : 0.0F);
        float progress = animation.update(dt);
        GuiRenderPipeline.text(ctx, GuiRenderPipeline.truncate(setting.getName(), state.w - 64),
                state.x + 12, y + 6, ClickGuiScreen.alpha(MUTED, alpha));
        int sx = state.x + state.w - 42;
        GuiRenderPipeline.roundRect(ctx, sx, y + 4, 30, 14, 7,
                ClickGuiScreen.alpha(Easing.mixColor(0xFF343843, ACCENT, progress), alpha));
        GuiRenderPipeline.roundRect(ctx, sx + 2 + Math.round(progress * 14.0F), y + 6, 10, 10, 5,
                ClickGuiScreen.alpha(TEXT, alpha));
    }

    private void drawNumber(DrawContext ctx, CardState state, NumberSetting setting, int y, float dt, float alpha) {
        SpringAnimation animation = state.animation(setting, (float) setting.getFraction());
        animation.setTarget((float) setting.getFraction());
        float animatedFraction = Easing.clamp01(animation.update(dt));
        String value = setting.format();
        GuiRenderPipeline.text(ctx, GuiRenderPipeline.truncate(setting.getName(), state.w - GuiRenderPipeline.width(value) - 30),
                state.x + 12, y + 2, ClickGuiScreen.alpha(MUTED, alpha));
        GuiRenderPipeline.text(ctx, value, state.x + state.w - GuiRenderPipeline.width(value) - 12, y + 2,
                ClickGuiScreen.alpha(TEXT, alpha));
        int tx = state.x + 12;
        int tw = state.w - 24;
        int ty = y + 20;
        GuiRenderPipeline.roundRect(ctx, tx, ty, tw, 4, 2, ClickGuiScreen.alpha(0xFF343843, alpha));
        int fill = Math.round(animatedFraction * tw);
        if (fill > 0) GuiRenderPipeline.roundRect(ctx, tx, ty, fill, 4, 2, ClickGuiScreen.alpha(ACCENT_BRIGHT, alpha));
        GuiRenderPipeline.roundRect(ctx, tx + fill - 3, ty - 3, 7, 10, 4, ClickGuiScreen.alpha(TEXT, alpha));
    }

    private void drawRange(DrawContext ctx, CardState state, RangeSetting setting, int y, float dt, float alpha) {
        SpringAnimation minAnimation = state.animation(setting, (float) setting.getMinFraction());
        SpringAnimation maxAnimation = state.secondaryAnimation(setting, (float) setting.getMaxFraction());
        minAnimation.setTarget((float) setting.getMinFraction());
        maxAnimation.setTarget((float) setting.getMaxFraction());
        float animatedMin = Easing.clamp01(minAnimation.update(dt));
        float animatedMax = Easing.clamp01(maxAnimation.update(dt));
        String value = String.format(Locale.ROOT, "%.0f — %.0f", setting.getMinValue(), setting.getMaxValue());
        GuiRenderPipeline.text(ctx, GuiRenderPipeline.truncate(setting.getName(), state.w - GuiRenderPipeline.width(value) - 30),
                state.x + 12, y + 2, ClickGuiScreen.alpha(MUTED, alpha));
        GuiRenderPipeline.text(ctx, value, state.x + state.w - GuiRenderPipeline.width(value) - 12, y + 2,
                ClickGuiScreen.alpha(TEXT, alpha));
        int tx = state.x + 12, tw = state.w - 24, ty = y + 20;
        GuiRenderPipeline.roundRect(ctx, tx, ty, tw, 4, 2, ClickGuiScreen.alpha(0xFF343843, alpha));
        int left = (int) Math.round(animatedMin * tw);
        int right = (int) Math.round(animatedMax * tw);
        GuiRenderPipeline.roundRect(ctx, tx + left, ty, Math.max(1, right - left), 4, 2, ClickGuiScreen.alpha(ACCENT_BRIGHT, alpha));
        GuiRenderPipeline.roundRect(ctx, tx + left - 3, ty - 3, 7, 10, 4, ClickGuiScreen.alpha(TEXT, alpha));
        GuiRenderPipeline.roundRect(ctx, tx + right - 3, ty - 3, 7, 10, 4, ClickGuiScreen.alpha(TEXT, alpha));
    }

    private int drawMode(DrawContext ctx, CardState state, ModeSetting setting, int y, float dt, float alpha) {
        int selectedIndex = setting.getModes().indexOf(setting.get());
        SpringAnimation selection = state.animation(setting, Math.max(0, selectedIndex));
        selection.setTarget(Math.max(0, selectedIndex));
        float animatedSelection = selection.update(dt);
        GuiRenderPipeline.text(ctx, setting.getName(), state.x + 12, y + 2, ClickGuiScreen.alpha(MUTED, alpha));
        int rowY = y + 17;
        int chipX = state.x + 12;
        int rows = 1;
        int modeIndex = 0;
        for (String value : setting.getModes()) {
            int chipW = Math.min(state.w - 24, Math.max(32, GuiRenderPipeline.width(value) + 12));
            if (chipX + chipW > state.x + state.w - 12) {
                chipX = state.x + 12;
                rowY += 17;
                rows++;
            }
            float selectedWeight = Easing.clamp01(1.0F - Math.abs(modeIndex - animatedSelection));
            boolean selected = setting.get().equals(value);
            GuiRenderPipeline.roundRect(ctx, chipX, rowY, chipW, 14, 6,
                    ClickGuiScreen.alpha(Easing.mixColor(0xFF242832, ACCENT, selectedWeight), alpha));
            GuiRenderPipeline.text(ctx, GuiRenderPipeline.truncate(value, chipW - 8), chipX + 6, rowY + 4,
                    ClickGuiScreen.alpha(Easing.mixColor(MUTED, TEXT, selectedWeight), alpha));
            chipX += chipW + 4;
            modeIndex++;
        }
        return 22 + rows * 17;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (closing) return true;
        if (binding) {
            if (bindModule != null && bindModule.keybindSetting() != null
                    && button >= GLFW.GLFW_MOUSE_BUTTON_1 && button <= GLFW.GLFW_MOUSE_BUTTON_8) {
                bindModule.keybindSetting().setKeyCode(KeySetting.encodeMouseButton(button));
                NecrozDLCClient.rebuildModuleKeyBindings();
            }
            finishBinding();
            return true;
        }
        if (GuiRenderPipeline.inside(mx, my, searchX, searchY, searchW, searchH)) {
            searchFocused = true;
            return true;
        }
        searchFocused = false;
        if (GuiRenderPipeline.inside(mx, my, themeX, actionY, 64, 26)) {
            com.necrozd.client.core.ClientPreferences.get().nextTheme();
            return true;
        }
        if (GuiRenderPipeline.inside(mx, my, editorX, actionY, 28, 26)) {
            if (client != null) client.setScreen(new HudEditorScreen(null));
            return true;
        }
        if (GuiRenderPipeline.inside(mx, my, sideX, sideY + 52, sideW, sideH - 84)) {
            int index = (int) ((my - (sideY + 52)) / 33.0);
            if (index >= 0 && index < CATEGORIES.length) {
                category = CATEGORIES[index];
                rebuildVisible();
            }
            return true;
        }
        for (Module module : visible) {
            CardState state = states.get(module);
            if (!GuiRenderPipeline.inside(mx, my, state.x, state.y, state.w, state.h)) continue;
            if (GuiRenderPipeline.inside(mx, my, state.bindX, state.bindY, state.bindW, state.bindH)) {
                binding = true;
                bindModule = module;
                return true;
            }
            if (GuiRenderPipeline.inside(mx, my, state.toggleX, state.toggleY, state.toggleW, state.toggleH)) {
                if (module.isHud()) previewModule = module;
                module.toggle();
                return true;
            }
            if (my < state.y + 62) {
                if (module.isHud()) previewModule = module;
                if (button == 1) state.expanded = !state.expanded;
                else if (button == 0) module.toggle();
                return true;
            }
            int sy = state.y + 64;
            for (Setting setting : module.getSettings()) {
                if (setting instanceof KeySetting || !setting.isVisible()) continue;
                if (setting instanceof BooleanSetting bool) {
                    if (GuiRenderPipeline.inside(mx, my, state.x, sy, state.w, 22)) bool.toggle();
                    sy += 22;
                } else if (setting instanceof NumberSetting number) {
                    if (GuiRenderPipeline.inside(mx, my, state.x + 10, sy + 15, state.w - 20, 13)) {
                        draggingSlider = number;
                        applySlider(number, state, mx);
                    }
                    sy += 34;
                } else if (setting instanceof RangeSetting pair) {
                    if (GuiRenderPipeline.inside(mx, my, state.x + 10, sy + 15, state.w - 20, 13)) {
                        draggingRange = pair;
                        double fraction = Math.max(0.0D, Math.min(1.0D, (mx - (state.x + 12)) / Math.max(1.0D, state.w - 24.0D)));
                        draggingRangeMax = Math.abs(fraction - pair.getMaxFraction()) < Math.abs(fraction - pair.getMinFraction());
                        applyRange(pair, state, mx);
                    }
                    sy += 34;
                } else if (setting instanceof ModeSetting mode) {
                    if (GuiRenderPipeline.inside(mx, my, state.x, sy, state.w, settingHeight(mode, state.w))) mode.cycle(button == 1 ? -1 : 1);
                    sy += settingHeight(mode, state.w);
                }
            }
            return true;
        }
        return true;
    }

    private void applyRange(RangeSetting setting, CardState state, double mouseX) {
        double fraction = Math.max(0.0D, Math.min(1.0D, (mouseX - (state.x + 12)) / Math.max(1.0D, state.w - 24.0D)));
        double value = setting.getMinBound() + fraction * (setting.getMaxBound() - setting.getMinBound());
        if (draggingRangeMax) setting.setMaxValue(value); else setting.setMinValue(value);
    }

    private void applySlider(NumberSetting setting, CardState state, double mouseX) {
        double fraction = (mouseX - (state.x + 12)) / Math.max(1.0D, state.w - 24.0D);
        fraction = Math.max(0.0D, Math.min(1.0D, fraction));
        double span = setting.getMax() - setting.getMin();
        double raw = setting.getMin() + fraction * span;
        double step = setting.getStep() * (Screen.hasShiftDown() ? 0.1D : 1.0D);
        if (step > 0.0D) raw = setting.getMin() + Math.round((raw - setting.getMin()) / step) * step;
        setting.set(raw);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (draggingRange != null) {
            for (Module module : visible) {
                CardState state = states.get(module);
                for (Setting setting : module.getSettings()) if (setting == draggingRange) {
                    applyRange(draggingRange, state, mx);
                    return true;
                }
            }
            return true;
        }
        if (draggingSlider != null) {
            for (Module module : visible) {
                CardState state = states.get(module);
                for (Setting setting : module.getSettings()) {
                    if (setting == draggingSlider) {
                        applySlider(draggingSlider, state, mx);
                        return true;
                    }
                }
            }
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        draggingSlider = null;
        draggingRange = null;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontalAmount, double verticalAmount) {
        if (GuiRenderPipeline.inside(mx, my, contentX, contentY, contentW, contentH)) {
            scrollVelocity = Math.max(-2200.0F, Math.min(2200.0F,
                    scrollVelocity - (float) verticalAmount * 900.0F));
        }
        return true;
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (searchFocused && !binding && chr >= 32 && chr != 127 && search.length() < 48) {
            search += chr;
            rebuildVisible();
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (closing) return true;
        if (binding) {
            if (bindModule != null && bindModule.keybindSetting() != null) {
                if (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                    bindModule.keybindSetting().setKeyCode(GLFW.GLFW_KEY_UNKNOWN);
                } else if (keyCode != GLFW.GLFW_KEY_ESCAPE && keyCode != GLFW.GLFW_KEY_UNKNOWN) {
                    bindModule.keybindSetting().setKeyCode(keyCode);
                }
                NecrozDLCClient.rebuildModuleKeyBindings();
            }
            finishBinding();
            return true;
        }
        if (searchFocused) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER) {
                searchFocused = false;
            } else if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) {
                search = search.substring(0, search.length() - 1);
                rebuildVisible();
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            requestClose();
            return true;
        }
        return true;
    }

    private void finishBinding() {
        binding = false;
        bindModule = null;
    }

    public static void panicCleanup() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.currentScreen instanceof ClickGuiScreen gui) {
            gui.closing = true;
            gui.openSpring.snap(0.0F);
            gui.openProgress = 0.0F;
            gui.draggingSlider = null;
            gui.draggingRange = null;
            gui.binding = false;
            gui.bindModule = null;
            gui.previewModule = null;
            client.setScreen(null);
        }
        GuiRenderPipeline.clearTransientState();
    }

    public void requestClose() {
        if (closing) return;
        closing = true;
        binding = false;
        bindModule = null;
        searchFocused = false;
        draggingSlider = null;
    }

    @Override
    public void removed() {
        draggingSlider = null;
        draggingRange = null;
        binding = false;
        previewModule = null;
        super.removed();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
