package com.necrozd.client.modules.hud;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.ClientPreferences;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.util.Animation;
import com.necrozd.client.util.Easing;
import com.necrozd.client.util.HudDraw;
import com.necrozd.client.util.LiquidGlass;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/** Small liquid-glass coordinates pill. */
public final class CoordinatesModule extends Module {

    private static final int HEIGHT = 20;
    private static final int PAD = 7;

    private final BooleanSetting showDimension = add(new BooleanSetting(
            "show_dimension", "Show Dimension", "Show Dimension",
            "Show the current dimension name after the coordinates.",
            "Show the current dimension name after the coordinates.", false));
    private final BooleanSetting showNetherCoords = add(new BooleanSetting(
            "show_nether", "Show Dimension Conversion", "Координаты измерения",
            "Show the equivalent Nether or Overworld X/Z coordinates.",
            "Показывать соответствующие координаты Незера или Верхнего мира.", true));
    private final KeySetting key = add(new KeySetting("key", "Toggle Key", "Toggle Key",
            "Key to toggle this module.", "Key to toggle this module.", GLFW.GLFW_KEY_F6));

    private final Animation appearAnim = new Animation(0f, 1f, 240L, Easing::easeOutCubic);
    private boolean wasEnabled;

    public CoordinatesModule() {
        super("coordinates", "Coordinates", "Coordinates", "Compact XYZ coordinates pill",
                "Compact XYZ coordinates pill", ModuleCategory.HUD, true);
    }

    @Override
    public void onDisable() {
        wasEnabled = false;
        appearAnim.resetTo(0.0F);
    }

    @Override
    public String getDisplayInfo() {
        return "";
    }

    @Override
    public void onRender(DrawContext ctx, RenderTickCounter tickCounter) {
        if (!isEnabled()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            wasEnabled = false;
            return;
        }
        if (!wasEnabled) {
            appearAnim.start();
            wasEnabled = true;
        }

        float eased = Easing.clamp01(appearAnim.tick());
        int alpha = Math.round(255 * eased);
        if (alpha < 4) return;

        int playerX = (int) Math.floor(mc.player.getX());
        int playerY = (int) Math.floor(mc.player.getY());
        int playerZ = (int) Math.floor(mc.player.getZ());
        String coords = String.format(Locale.ROOT, "%d, %d, %d", playerX, playerY, playerZ);
        String dimension = showDimension.get()
                ? mc.world.getRegistryKey().getValue().getPath() : "";
        String converted = "";
        if (showNetherCoords.get()) {
            String currentDimension = mc.world.getRegistryKey().getValue().getPath();
            if ("the_nether".equals(currentDimension)) {
                converted = String.format(Locale.ROOT, "OW %d %d", playerX * 8, playerZ * 8);
            } else if ("overworld".equals(currentDimension)) {
                converted = String.format(Locale.ROOT, "N %d %d", Math.floorDiv(playerX, 8), Math.floorDiv(playerZ, 8));
            }
        }

        int width = PAD * 2 + HudDraw.textWidth(coords)
                + (converted.isEmpty() ? 0 : 8 + HudDraw.textWidth(converted))
                + (dimension.isEmpty() ? 0 : 8 + HudDraw.textWidth(dimension));
        int screenW = ctx.getScaledWindowWidth();
        width = Math.min(Math.max(1, screenW - 4), Math.max(48, width));

        int defaultX = 3;
        int defaultY = 29;
        ClientPreferences prefs = ClientPreferences.get();
        float widgetScale = HudDraw.fitScale(prefs.hudScale("coordinates"), width, HEIGHT, screenW, ctx.getScaledWindowHeight());
        int scaledWidth = Math.max(1, Math.round(width * widgetScale));
        int scaledHeight = Math.max(1, Math.round(HEIGHT * widgetScale));
        int x = prefs.hudX("coordinates", defaultX, screenW, scaledWidth);
        int y = prefs.hudY("coordinates", defaultY, ctx.getScaledWindowHeight(), scaledHeight);

        HudDraw.captureWidget(x, y, scaledWidth, scaledHeight);
        HudDraw.pushScale(ctx, x, y, widgetScale);
        HudDraw.panel(ctx, x, y, width, HEIGHT, Math.round(86 * eased));

        int cursor = x + PAD;
        int textY = y + (HEIGHT - HudDraw.textHeight()) / 2;
        HudDraw.text(ctx, coords, cursor, textY, LiquidGlass.withAlpha(LiquidGlass.TEXT, eased), false);
        cursor += HudDraw.textWidth(coords);

        if (!converted.isEmpty()) {
            cursor += 8;
            ctx.fill(cursor - 4, y + 5, cursor - 2, y + 7,
                    LiquidGlass.withAlpha(LiquidGlass.ACCENT, eased));
            HudDraw.text(ctx, converted, cursor, textY,
                    LiquidGlass.withAlpha(LiquidGlass.TEXT_DIM, eased * 0.9f), false);
            cursor += HudDraw.textWidth(converted);
        }
        if (!dimension.isEmpty()) {
            cursor += 8;
            ctx.fill(cursor - 4, y + 5, cursor - 2, y + 7,
                    LiquidGlass.withAlpha(LiquidGlass.ACCENT, eased));
            HudDraw.text(ctx, dimension, cursor, textY,
                    LiquidGlass.withAlpha(LiquidGlass.TEXT_DIM, eased * 0.85f), false);
        }
        HudDraw.popScale(ctx);
    }
}