package com.necrozd.client.modules.hud;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.ClientPreferences;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.util.Easing;
import com.necrozd.client.util.HudDraw;
import com.necrozd.client.util.LiquidGlass;
import com.necrozd.client.util.RenderUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Animated list of enabled modules — dark-violet liquid glass style. */
public final class ArrayListModule extends Module {

    private static final int LINE_HEIGHT = 16;
    private static final int GAP = 4;
    private static final int TEXT_PAD = 7;
    private static final int SCREEN_MARGIN = 8;

    private final ModeSetting position = add(new ModeSetting(
            "position", "Position", "Position", "Where to place the list", "Where to place the list",
            0, "TopRight", "TopLeft"));

    private final BooleanSetting background = add(new BooleanSetting(
            "background", "Background", "Background", "Draw glass background", "Draw glass background", true));

    private final BooleanSetting showInfo = add(new BooleanSetting(
            "show_info", "Show Info", "Show Info", "Show module display info", "Show module display info", true));

    private final KeySetting key = add(new KeySetting(
            "key", "Toggle Key", "Клавиша переключения",
            "Key to toggle this module.", "Клавиша для переключения модуля.",
            GLFW.GLFW_KEY_F8));

    private static final class Entry {
        final Module module;
        float animation;
        int width;
        String label = "";
        String info = "";

        Entry(Module module) {
            this.module = module;
        }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final List<Entry> visible = new ArrayList<>();
    private long lastFrameNs = 0L;

    public ArrayListModule() {
        super("array_list", "ArrayList", "ArrayList", "Animated module list", "Animated module list",
                ModuleCategory.HUD, true);
    }

    @Override
    public void onRender(DrawContext ctx, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) return;

        long now = System.nanoTime();
        float delta = lastFrameNs == 0L ? 0.016f : Math.min(0.1f, (now - lastFrameNs) / 1_000_000_000.0f);
        lastFrameNs = now;

        for (Module module : NecrozDLCClient.MODULES.all()) {
            if (module == this || module.isHud() || !module.isEnabled()) continue;
            Entry entry = entries.computeIfAbsent(module.getId(), id -> new Entry(module));
            entry.animation = Easing.smoothApproach(entry.animation, 1f, delta * 13f);
        }

        Iterator<Map.Entry<String, Entry>> iterator = entries.entrySet().iterator();
        while (iterator.hasNext()) {
            Entry entry = iterator.next().getValue();
            boolean active = entry.module.isEnabled() && !entry.module.isHud() && entry.module != this;
            if (!active) {
                entry.animation = Easing.smoothApproach(entry.animation, 0f, delta * 11f);
            }
            if (entry.animation <= 0.005f) {
                iterator.remove();
            }
        }

        if (entries.isEmpty()) return;

        int screenW = ctx.getScaledWindowWidth();
        int screenH = ctx.getScaledWindowHeight();
        boolean right = !"TopLeft".equalsIgnoreCase(position.get());
        int availableWidth = Math.max(40, screenW - SCREEN_MARGIN * 2);

        visible.clear();
        for (Entry entry : entries.values()) {
            if (entry.animation <= 0.005f) continue;
            layoutEntry(entry, availableWidth);
            visible.add(entry);
        }
        if (visible.isEmpty()) return;

        visible.sort((a, b) -> Integer.compare(b.width, a.width));

        int maxWidth = 0;
        for (Entry entry : visible) maxWidth = Math.max(maxWidth, entry.width);
        int totalHeight = Math.max(LINE_HEIGHT, visible.size() * (LINE_HEIGHT + GAP) - GAP);

        ClientPreferences prefs = ClientPreferences.get();
        float widgetScale = HudDraw.fitScale(prefs.hudScale("array_list"), maxWidth, totalHeight, screenW, screenH);
        int scaledWidth = Math.max(1, Math.round(maxWidth * widgetScale));
        int scaledHeight = Math.max(1, Math.round(totalHeight * widgetScale));
        int defaultX = right ? screenW - SCREEN_MARGIN - scaledWidth : SCREEN_MARGIN;
        int originX = prefs.hudX("array_list", defaultX, screenW, scaledWidth);
        int originY = prefs.hudY("array_list", SCREEN_MARGIN, screenH, scaledHeight);
        HudDraw.captureWidget(originX, originY, scaledWidth, scaledHeight);
        HudDraw.pushScale(ctx, originX, originY, widgetScale);

        int rowY = originY;
        for (int i = 0; i < visible.size(); i++) {
            Entry entry = visible.get(i);
            float eased = Easing.easeOutCubic(entry.animation);
            int alpha = Math.round(255 * eased);
            if (alpha < 4) continue;

            int slideOffset = Math.round((1f - eased) * (entry.width + 10));
            int x = right
                    ? originX + maxWidth - entry.width + slideOffset
                    : originX - slideOffset;

            if (rowY + Math.round(LINE_HEIGHT * widgetScale) > screenH - 4) break;
            x = Math.max(4, Math.min(screenW - entry.width - 4, x));

            HudDraw.panel(ctx, x, rowY, entry.width, LINE_HEIGHT,
                    Math.round((background.get() ? 78 : 58) * eased));

            int accentX = x + entry.width - 1;
            Theme theme = ThemeManager.current();
            RenderUtil.rect(ctx, accentX, rowY + 3, 1, LINE_HEIGHT - 6,
                    HudDraw.alpha(theme.accentTo, Math.round(255 * eased)));

            HudDraw.text(ctx, entry.label, x + TEXT_PAD, rowY + 4,
                    LiquidGlass.withAlpha(LiquidGlass.TEXT, eased), true);

            if (!entry.info.isEmpty()) {
                int infoWidth = HudDraw.textWidth(entry.info);
                HudDraw.text(ctx, entry.info, x + entry.width - TEXT_PAD - infoWidth, rowY + 4,
                        LiquidGlass.withAlpha(LiquidGlass.TEXT_DIM, eased * 0.9f), true);
            }

            rowY += LINE_HEIGHT + GAP;
        }
        HudDraw.popScale(ctx);
    }

    private void layoutEntry(Entry entry, int availableWidth) {
        int inner = Math.max(12, availableWidth - TEXT_PAD * 2 - 4);
        String rawLabel = entry.module.getName();
        if (containsReplacementGlyph(rawLabel)) {
            rawLabel = ClientPreferences.get().moduleName(entry.module.getId(), entry.module.getEnglishName());
        }
        if (containsReplacementGlyph(rawLabel)) rawLabel = entry.module.getId();

        String label = HudDraw.trim(rawLabel, inner);
        int labelWidth = HudDraw.textWidth(label);

        String info = "";
        if (showInfo.get()) {
            String raw = entry.module.getDisplayInfo();
            if (raw == null || raw.isEmpty()) {
                for (var setting : entry.module.getSettings()) {
                    if (setting instanceof ModeSetting mode) {
                        raw = mode.get();
                        break;
                    }
                }
            }
            if (raw != null && !raw.isEmpty() && !containsReplacementGlyph(raw)) {
                info = HudDraw.trim(raw, Math.max(0, inner - labelWidth - 8));
            }
        }

        entry.label = label;
        entry.info = info;
        int content = labelWidth + (info.isEmpty() ? 0 : 8 + HudDraw.textWidth(info));
        entry.width = Math.max(54, Math.min(availableWidth, content + TEXT_PAD * 2 + 4));
    }

    private static boolean containsReplacementGlyph(String value) {
        return value != null && (value.indexOf('?') >= 0 || value.indexOf('\uFFFD') >= 0);
    }

    @Override
    public void onDisable() {
        entries.clear();
        visible.clear();
        lastFrameNs = 0L;
    }

    @Override
    public String getDisplayInfo() {
        return "";
    }
}