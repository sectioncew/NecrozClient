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

import java.util.Locale;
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
        Object type;
        StatusEffectInstance instance;
        float alpha;
        long lastSeen;
    }

    private static final int EFFECT_CAPACITY = 64;
    private final EffectEntry[] activeEffects = new EffectEntry[EFFECT_CAPACITY];
    private long lastFrameNs = 0L;

    public PotionHudModule() {
        super("potion_hud", "Potion HUD", "Эффекты зелий",
                "Shows active potion effects with timers.", "Показывает активные эффекты с таймерами.",
                ModuleCategory.HUD, false);
        for (int i = 0; i < activeEffects.length; i++) activeEffects[i] = new EffectEntry();
    }

    @Override
    public void onRender(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;

        PlayerEntity player = mc.player;
        long now = System.nanoTime();
        float delta = lastFrameNs == 0L ? 0.016f : Math.min(0.1f, (now - lastFrameNs) / 1_000_000_000.0f);
        lastFrameNs = now;

        for (StatusEffectInstance effect : player.getStatusEffects()) {
            if (!showAmbient.get() && effect.isAmbient()) continue;
            EffectEntry entry = findEntry(effect.getEffectType());
            if (entry == null) continue;
            entry.type = effect.getEffectType();
            entry.instance = effect;
            entry.lastSeen = now;
            entry.alpha = Easing.smoothApproach(entry.alpha, 1f, delta * 12f);
        }

        boolean anyVisible = false;
        for (EffectEntry entry : activeEffects) {
            if (entry.type == null) continue;
            if (entry.lastSeen != now) entry.alpha = Easing.smoothApproach(entry.alpha, 0f, delta * 10f);
            if (entry.alpha <= 0.02f) {
                entry.type = null;
                entry.instance = null;
                entry.alpha = 0.0F;
                entry.lastSeen = 0L;
            } else {
                anyVisible = true;
            }
        }

        if (!anyVisible) return;


        Theme theme = ThemeManager.current();
        int screenW = ctx.getScaledWindowWidth();
        int screenH = ctx.getScaledWindowHeight();
        int maxRows = Math.max(1, (screenH - 20) / (ROW_HEIGHT + GAP));
        int rows = 0;
        int rowWidth = 0;
        for (EffectEntry entry : activeEffects) {
            if (entry.type == null) continue;
            if (entry.alpha <= 0.02f || rows >= maxRows) continue;
            rows++;
            String name = effectName(entry.instance);
            String time = showSeconds.get() ? formatTime(entry.instance) : "";
            int content = HudDraw.textWidth(name) + (time.isEmpty() ? 0 : 8 + HudDraw.textWidth(time));
            rowWidth = Math.max(rowWidth, content + 37);
        }
        if (rows == 0) return;
        rowWidth = Math.max(92, Math.min(MAX_WIDTH, rowWidth));

        int totalHeight = rows * (ROW_HEIGHT + GAP) - GAP;
        ClientPreferences prefs = ClientPreferences.get();
        int defaultX = screenW - 8 - rowWidth;
        int defaultY = (screenH - totalHeight) / 2;
        int x = prefs.hudX("potion_hud", defaultX, screenW, rowWidth);
        int y = prefs.hudY("potion_hud", defaultY, screenH, totalHeight);

        HudDraw.captureWidget(x, y, rowWidth, totalHeight);

        int rowY = y;
        int rendered = 0;
        for (EffectEntry entry : activeEffects) {
            if (entry.type == null) continue;
            if (entry.alpha <= 0.02f || rendered >= rows) continue;
            rendered++;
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

    private EffectEntry findEntry(Object effectType) {
        EffectEntry empty = null;
        for (EffectEntry entry : activeEffects) {
            if (entry.type == effectType || (entry.type != null && entry.type.equals(effectType))) return entry;
            if (empty == null && entry.type == null) empty = entry;
        }
        return empty;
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
    @Override
    public void onDisable() {
        for (EffectEntry entry : activeEffects) {
            entry.type = null;
            entry.instance = null;
            entry.alpha = 0.0F;
            entry.lastSeen = 0L;
        }
        lastFrameNs = 0L;
    }

}
