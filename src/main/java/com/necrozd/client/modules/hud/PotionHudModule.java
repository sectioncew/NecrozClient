package com.necrozd.client.modules.hud;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.ClientPreferences;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.util.Easing;
import com.necrozd.client.util.HudDraw;
import com.necrozd.client.util.RenderUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.texture.Sprite;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Potion HUD: a right-aligned stack of glass rows with the real status-effect
 * icon, localized name and a live timer. Rows fade out after the effect ends
 * instead of popping out of existence.
 */
public final class PotionHudModule extends Module {

    private static final int ROW_HEIGHT = 18;
    private static final int GAP = 3;
    private static final int ICON = 12;
    private static final int MAX_WIDTH = 158;

    private final BooleanSetting showAmbient = add(new BooleanSetting(
            "show_ambient", "Show Ambient", "Амбиентные",
            "Show ambient (invisible) effects.", "Показывать амбиентные эффекты.", false));

    private final BooleanSetting showSeconds = add(new BooleanSetting(
            "show_seconds", "Show Seconds", "Секунды",
            "Show remaining time in seconds.", "Показывать оставшееся время в секундах.", true));

    private final KeySetting key = add(new KeySetting(
            "key", "Toggle Key", "Клавиша переключения",
            "Key to toggle this module.", "Клавиша для переключения модуля.",
            GLFW.GLFW_KEY_F11
    ));

    private static final class EffectEntry {
        StatusEffectInstance instance;
        float alpha;
        long lastSeen;
    }

    private final Map<String, EffectEntry> activeEffects = new LinkedHashMap<>();
    private long lastFrame = 0L;

    public PotionHudModule() {
        super("potion_hud", "Potion HUD", "Эффекты зелий",
                "Shows active potion effects with timers.", "Показывает активные эффекты с таймерами.",
                ModuleCategory.HUD, false);
    }

    @Override
    public void onRender(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;

        PlayerEntity player = mc.player;
        long now = System.currentTimeMillis();
        float delta = lastFrame == 0L ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;

        List<StatusEffectInstance> current = new ArrayList<>(player.getStatusEffects());
        current.removeIf(effect -> !showAmbient.get() && effect.isAmbient());

        Set<String> activeIds = new HashSet<>();
        for (StatusEffectInstance effect : current) {
            String id = effect.getEffectType().value().toString();
            EffectEntry entry = activeEffects.computeIfAbsent(id, key -> new EffectEntry());
            entry.instance = effect;
            entry.lastSeen = now;
            entry.alpha = Easing.smoothApproach(entry.alpha, 1f, delta * 12f);
            activeIds.add(id);
        }

        Iterator<Map.Entry<String, EffectEntry>> iterator = activeEffects.entrySet().iterator();
        while (iterator.hasNext()) {
            EffectEntry entry = iterator.next().getValue();
            if (!activeIds.contains(entry.instance.getEffectType().value().toString())) {
                entry.alpha = Easing.smoothApproach(entry.alpha, 0f, delta * 10f);
            }
            if (entry.alpha <= 0.02f) iterator.remove();
        }

        if (activeEffects.isEmpty()) return;

        Theme theme = ThemeManager.current();
        int screenW = ctx.getScaledWindowWidth();
        int screenH = ctx.getScaledWindowHeight();
        int maxRows = Math.max(1, (screenH - 20) / (ROW_HEIGHT + GAP));
        int rows = Math.min(activeEffects.size(), maxRows);

        List<EffectEntry> rendered = new ArrayList<>(rows);
        for (EffectEntry entry : activeEffects.values()) {
            if (rendered.size() >= rows) break;
            if (entry.alpha > 0.02f) rendered.add(entry);
        }
        if (rendered.isEmpty()) return;

        int rowWidth = 0;
        for (EffectEntry entry : rendered) {
            String name = effectName(entry.instance);
            String time = showSeconds.get() ? formatTime(entry.instance) : "";
            int content = HudDraw.textWidth(name) + (time.isEmpty() ? 0 : 8 + HudDraw.textWidth(time));
            rowWidth = Math.max(rowWidth, content + 37);
        }
        rowWidth = Math.max(92, Math.min(MAX_WIDTH, rowWidth));

        int totalHeight = rendered.size() * (ROW_HEIGHT + GAP) - GAP;
        int defaultX = screenW - 8 - rowWidth;
        int defaultY = (screenH - totalHeight) / 2;
        ClientPreferences prefs = ClientPreferences.get();
        int x = prefs.hudX("potion_hud", defaultX, screenW, rowWidth);
        int y = prefs.hudY("potion_hud", defaultY, screenH, totalHeight);

        HudDraw.captureWidget(x, y, rowWidth, totalHeight);

        int rowY = y;
        for (EffectEntry entry : rendered) {
            float alpha = Easing.clamp01(entry.alpha);
            int alphaI = Math.round(255 * alpha);
            if (alphaI < 5) {
                rowY += ROW_HEIGHT + GAP;
                continue;
            }

            StatusEffectInstance effect = entry.instance;
            int effectColor = effect.getEffectType().value().getColor();
            int color = (effectColor & 0xFFFFFF) == 0
                    ? theme.accentFrom : 0xFF000000 | (effectColor & 0xFFFFFF);

            HudDraw.panel(ctx, x, rowY, rowWidth, ROW_HEIGHT, Math.round(72 * alpha));
            RenderUtil.roundedRect(ctx, x + 1, rowY + 3, 2, ROW_HEIGHT - 6, 1,
                    HudDraw.alpha(color, alphaI));

            if (alpha > 0.35f) {
                var spriteManager = mc.getStatusEffectSpriteManager();
                if (spriteManager != null) {
                    Sprite sprite = spriteManager.getSprite(effect.getEffectType());
                    if (sprite != null) {
                        ctx.drawSpriteStretched(RenderLayer::getGuiTextured, sprite,
                                x + 5, rowY + 3, ICON, ICON);
                    }
                }
            }

            String name = effectName(effect);
            String time = showSeconds.get() ? formatTime(effect) : "";
            int timeWidth = time.isEmpty() ? 0 : HudDraw.textWidth(time);
            int nameMax = Math.max(8, rowWidth - 27 - (time.isEmpty() ? 0 : timeWidth + 8));
            name = HudDraw.trim(name, nameMax);

            HudDraw.text(ctx, name, x + 22, rowY + 5,
                    HudDraw.alpha(theme.text, alphaI), true);
            if (!time.isEmpty()) {
                HudDraw.text(ctx, time, x + rowWidth - 7 - timeWidth, rowY + 5,
                        HudDraw.alpha(theme.textDim, Math.round(alphaI * 0.92f)), true);
            }

            rowY += ROW_HEIGHT + GAP;
        }
    }

    private String effectName(StatusEffectInstance effect) {
        String name = effect.getEffectType().value().getName().getString();
        int amplifier = effect.getAmplifier();
        if (amplifier <= 0) return name;
        return name + " " + roman(amplifier + 1);
    }

    private String roman(int value) {
        return switch (value) {
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            case 6 -> "VI";
            case 7 -> "VII";
            case 8 -> "VIII";
            default -> Integer.toString(value);
        };
    }

    private String formatTime(StatusEffectInstance effect) {
        int duration = effect.getDuration();
        if (duration < 0) return "∞";
        int seconds = duration / 20;
        int minutes = seconds / 60;
        seconds %= 60;
        if (minutes > 0) {
            return String.format(Locale.ROOT, "%d:%02d", minutes, seconds);
        }
        return String.format(Locale.ROOT, "%ds", seconds);
    }
}
