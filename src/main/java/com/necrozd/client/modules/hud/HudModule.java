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
import com.necrozd.client.util.TpsCounter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/** Minimal dark-violet liquid glass watermark and live session info. */
public final class HudModule extends Module {
    private static final int X_MARGIN = 8;
    private static final int Y_MARGIN = 8;
    private static final int PAD = 8;
    private static final int LOGO = 16;
    private static final int ROW1_H = 18;
    private static final int ROW2_H = 14;
    private static final int GAP = 2;

    private final BooleanSetting showFps = add(new BooleanSetting("show_fps", "Show FPS", "Show FPS",
            "Show frames per second.", "Show frames per second.", true));
    private final BooleanSetting showPing = add(new BooleanSetting("show_ping", "Show Ping", "Show Ping",
            "Show connection ping.", "Show connection ping.", true));
    private final BooleanSetting showTps = add(new BooleanSetting("show_tps", "Show TPS", "Show TPS",
            "Show estimated server tick rate.", "Show estimated server tick rate.", true));
    private final BooleanSetting moduleToasts = add(new BooleanSetting("module_toasts", "Module Notifications",
            "Уведомления модулей", "Show compact toasts when modules are enabled or disabled.",
            "Показывать компактные уведомления при включении и выключении модулей.", true));
    private static volatile boolean notificationsEnabled = true;
    private final KeySetting key = add(new KeySetting("key", "Toggle Key", "Toggle Key",
            "Key to toggle this module.", "Key to toggle this module.", GLFW.GLFW_KEY_F7));

    private final Animation appearAnim = new Animation(0f, 1f, 240L, Easing::easeOutCubic);
    private long sessionStartMs;
    private long lastCacheMs;
    private int cachedPing;
    private boolean wasEnabled;

    public HudModule() {
        super("hud", "Watermark", "Watermark", "Minimal client watermark", "Minimal client watermark",
                ModuleCategory.HUD, true);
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

    public static boolean moduleNotificationsEnabled() {
        return notificationsEnabled;
    }

    @Override
    public void onTick(MinecraftClient client) {
        notificationsEnabled = moduleToasts.get();
    }

    @Override
    public void onRender(DrawContext ctx, RenderTickCounter tickCounter) {
        notificationsEnabled = moduleToasts.get();
        if (!isEnabled()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        TextRenderer tr = HudDraw.font();
        if (tr == null || mc.world == null || mc.player == null) {
            wasEnabled = false;
            return;
        }
        if (!wasEnabled) {
            appearAnim.start();
            wasEnabled = true;
            if (sessionStartMs == 0L) sessionStartMs = Util.getMeasuringTimeMs();
        }

        long now = Util.getMeasuringTimeMs();
        if (now - lastCacheMs > 250L) {
            lastCacheMs = now;
            PlayerListEntry entry = mc.getNetworkHandler() == null ? null
                    : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            cachedPing = entry == null ? 0 : Math.max(0, entry.getLatency());
        }

        float opacity = Easing.clamp01(appearAnim.tick());
        if (opacity < 0.01f) return;

        String username = mc.getSession().getUsername();
        String elapsed = elapsedTime(Math.max(0L, now - sessionStartMs));
        String fps = showFps.get() ? mc.getCurrentFps() + " FPS" : "";
        String ping = showPing.get() ? cachedPing + "ms" : "";
        String tps = showTps.get() ? String.format(Locale.ROOT, "%.0f TPS", Math.max(0.0, TpsCounter.INSTANCE.tps())) : "";
        String coords = String.format(Locale.ROOT, "XYZ %d %d %d",
                (int) mc.player.getX(), (int) mc.player.getY(), (int) mc.player.getZ());

        int brandW = HudDraw.textWidth("NECROZCLIENT");
        int row1W = PAD + LOGO + 8 + brandW + 18 + HudDraw.textWidth(username) + 10 + HudDraw.textWidth(fps) + PAD;
        int row2W = PAD + HudDraw.textWidth(coords)
                + (ping.isEmpty() ? 0 : 8 + HudDraw.textWidth(ping))
                + (tps.isEmpty() ? 0 : 8 + HudDraw.textWidth(tps))
                + (elapsed.isEmpty() ? 0 : 8 + HudDraw.textWidth(elapsed))
                + PAD;

        int width = Math.min(Math.max(170, Math.max(row1W, row2W)),
                Math.max(120, ctx.getScaledWindowWidth() - X_MARGIN * 2));
        int height = PAD * 2 + ROW1_H + GAP + ROW2_H;

        ClientPreferences prefs = ClientPreferences.get();
        int x = prefs.hudX("hud", X_MARGIN, ctx.getScaledWindowWidth(), width);
        int y = prefs.hudY("hud", Y_MARGIN, ctx.getScaledWindowHeight(), height);

        HudDraw.captureWidget(x, y, width, height);
        HudDraw.panel(ctx, x, y, width, height, Math.round(90 * opacity));

        LiquidGlass.drawLogo(ctx, x + PAD + LOGO / 2f, y + PAD + ROW1_H / 2f, LOGO, opacity);

        int brandX = x + PAD + LOGO + 8;
        float brandY = y + PAD + (ROW1_H - tr.fontHeight) / 2f - 1f;
        LiquidGlass.drawSlantedBrand(ctx, tr, "NECROZCLIENT", brandX, brandY,
                LiquidGlass.TEXT, opacity, 1.0f);

        int row1TextY = y + PAD + (ROW1_H - tr.fontHeight) / 2;
        int rightX = x + width - PAD;
        if (!fps.isEmpty()) {
            int fw = HudDraw.textWidth(fps);
            HudDraw.text(ctx, fps, rightX - fw, row1TextY,
                    LiquidGlass.withAlpha(LiquidGlass.ACCENT_2, opacity), false);
            rightX -= fw + 8;
        }
        if (!username.isEmpty()) {
            int uw = HudDraw.textWidth(username);
            HudDraw.text(ctx, username, rightX - uw, row1TextY,
                    LiquidGlass.withAlpha(LiquidGlass.TEXT_DIM, opacity), false);
        }

        int row2Top = y + PAD + ROW1_H + GAP;
        int row2TextY = row2Top + (ROW2_H - tr.fontHeight) / 2;
        int cursor = x + PAD;
        cursor = drawSegment(ctx, coords, cursor, row2TextY, LiquidGlass.TEXT, opacity);
        if (!ping.isEmpty()) {
            drawSeparator(ctx, cursor, row2Top, opacity);
            cursor += 8;
            cursor = drawSegment(ctx, ping, cursor, row2TextY, LiquidGlass.TEXT_DIM, opacity);
        }
        if (!tps.isEmpty()) {
            drawSeparator(ctx, cursor, row2Top, opacity);
            cursor += 8;
            cursor = drawSegment(ctx, tps, cursor, row2TextY, LiquidGlass.TEXT_DIM, opacity);
        }
        if (!elapsed.isEmpty()) {
            drawSeparator(ctx, cursor, row2Top, opacity);
            cursor += 8;
            drawSegment(ctx, elapsed, cursor, row2TextY, LiquidGlass.TEXT_FAINT, opacity);
        }
    }

    private static int drawSegment(DrawContext ctx, String text, int x, int y, int color, float alpha) {
        HudDraw.text(ctx, text, x, y, LiquidGlass.withAlpha(color, alpha), false);
        return x + HudDraw.textWidth(text);
    }

    private static void drawSeparator(DrawContext ctx, int x, int rowTop, float alpha) {
        ctx.fill(x + 3, rowTop + 3, x + 4, rowTop + ROW2_H - 3,
                LiquidGlass.withAlpha(LiquidGlass.BORDER, alpha * 0.45f));
    }

    private static String elapsedTime(long millis) {
        long seconds = millis / 1000L;
        return String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600,
                (seconds / 60) % 60, seconds % 60);
    }
}