package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.Easing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class TrailsModule extends Module {

    private static final int CAPACITY = 160;
    private static final Object LOCK = new Object();
    private static final double[] X = new double[CAPACITY];
    private static final double[] Y = new double[CAPACITY];
    private static final double[] Z = new double[CAPACITY];
    private static final long[] TIME = new long[CAPACITY];
    private static int first;
    private static int count;

    private static volatile boolean active;
    private static volatile long lifetimeMs = 2600L;
    private static volatile float animationSpeed = 1.0F;
    private static volatile float trailSize = 0.035F;
    private static volatile boolean useThemeColors = true;
    private static volatile int trailStyle;

    private final NumberSetting duration = add(NumberSetting.ofDouble("duration", "Trail Duration", "Длительность",
            "How long the trail remains visible.", "Как долго остаётся видимым след.",
            2.6, 0.6, 8.0, 0.2, "s"));
    private final NumberSetting speed = add(NumberSetting.ofDouble("speed", "Animation Speed", "Скорость анимации",
            "Controls the trail's pulse and color flow.", "Скорость пульсации и движения градиента.",
            1.0, 0.2, 3.0, 0.1, "x"));
    private final NumberSetting size = add(NumberSetting.ofDouble("size", "Trail Size", "Размер следа",
            "Controls the soft trail width.", "Ширина мягкого следа.",
            0.035, 0.01, 0.12, 0.005, "m"));
    private final BooleanSetting themeColors = add(new BooleanSetting(
            "theme_colors", "Theme Colors", "Цвета темы",
            "Use the active client theme accents.", "Использовать акцентные цвета темы.", true));
    private final ModeSetting style = add(new ModeSetting(
            "trail_style", "Trail Style", "Стиль следа",
            "Select layered glow, ribbon, or core trail rendering.",
            "Выбрать многослойное свечение, ленту или центральную линию.",
            0, "Glow", "Ribbon", "Core", "Prism"));

    public TrailsModule() {
        super("trails", "Trails", "Следы",
                "A smooth gradient trail follows your movement.",
                "Плавный градиентный след за движением игрока.",
                ModuleCategory.RENDER, false);
    }

    @Override
    public void onEnable() {
        active = true;
        clear();
    }

    @Override
    public void onDisable() {
        active = false;
        clear();
    }

    @Override
    public void onShutdown() {
        onDisable();
    }

    @Override
    public void onWorldChange() {
        clear();
    }

    @Override
    public void onTick(MinecraftClient client) {
        active = isEnabled();
        lifetimeMs = Math.max(1L, Math.round(duration.get() * 1000.0D));
        animationSpeed = (float) speed.get();
        trailSize = (float) size.get();
        useThemeColors = themeColors.get();
        trailStyle = style.getIndex();

        if (client == null || client.player == null || client.world == null) {
            clear();
            return;
        }

        long now = System.currentTimeMillis();
        double x = client.player.getX();
        double y = client.player.getY() + 0.08D;
        double z = client.player.getZ();

        synchronized (LOCK) {
            while (count > 0 && now - TIME[first] >= lifetimeMs) {
                first = (first + 1) % CAPACITY;
                count--;
            }

            int last = count == 0 ? -1 : (first + count - 1) % CAPACITY;
            if (last < 0 || distanceSquared(X[last], Y[last], Z[last], x, y, z) >= 0.0036D) {
                if (count == CAPACITY) {
                    first = (first + 1) % CAPACITY;
                    count--;
                }
                int index = (first + count) % CAPACITY;
                X[index] = x;
                Y[index] = y;
                Z[index] = z;
                TIME[index] = now;
                count++;
            }
        }
    }

    public static void clear() {
        synchronized (LOCK) {
            first = 0;
            count = 0;
        }
    }

    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera, float tickDelta) {
        if (!active || !WorldRenderUtil.ready(matrices, consumers, camera)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;

        Vec3d cameraPosition = camera.getPos();
        double cameraX = cameraPosition.x;
        double cameraY = cameraPosition.y;
        double cameraZ = cameraPosition.z;
        double smoothX = MathHelper.lerp(tickDelta, client.player.lastRenderX, client.player.getX());
        double smoothY = MathHelper.lerp(tickDelta, client.player.lastRenderY, client.player.getY()) + 0.08D;
        double smoothZ = MathHelper.lerp(tickDelta, client.player.lastRenderZ, client.player.getZ());
        long now = System.currentTimeMillis();
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());

        synchronized (LOCK) {
            if (count < 1) return;
            int last = (first + count - 1) % CAPACITY;
            boolean appendCurrent = distanceSquared(X[last], Y[last], Z[last],
                    smoothX, smoothY, smoothZ) > 0.0004D;
            int totalSegments = count - 1 + (appendCurrent ? 1 : 0);
            if (totalSegments < 1) return;

            int previous = first;
            int segment = 0;
            for (int i = 1; i < count; i++) {
                int current = (first + i) % CAPACITY;
                if (!WorldRenderUtil.isVisible(
                        Math.min(X[previous], X[current]) - trailSize, Math.min(Y[previous], Y[current]) - trailSize,
                        Math.min(Z[previous], Z[current]) - trailSize, Math.max(X[previous], X[current]) + trailSize,
                        Math.max(Y[previous], Y[current]) + trailSize, Math.max(Z[previous], Z[current]) + trailSize)) {
                    previous = current;
                    continue;
                }
                segment++;
                drawSegment(entry, lines,
                        X[previous] - cameraX, Y[previous] - cameraY, Z[previous] - cameraZ,
                        X[current] - cameraX, Y[current] - cameraY, Z[current] - cameraZ,
                        TIME[current], now, segment, totalSegments);
                previous = current;
            }

            if (appendCurrent && WorldRenderUtil.isVisible(
                    Math.min(X[last], smoothX) - trailSize, Math.min(Y[last], smoothY) - trailSize,
                    Math.min(Z[last], smoothZ) - trailSize, Math.max(X[last], smoothX) + trailSize,
                    Math.max(Y[last], smoothY) + trailSize, Math.max(Z[last], smoothZ) + trailSize)) {
                segment++;
                drawSegment(entry, lines,
                        X[last] - cameraX, Y[last] - cameraY, Z[last] - cameraZ,
                        smoothX - cameraX, smoothY - cameraY, smoothZ - cameraZ,
                        now, now, segment, totalSegments);
            }
        }
    }

    private static void drawSegment(MatrixStack.Entry entry, VertexConsumer lines,
                                    double x1, double y1, double z1, double x2, double y2, double z2,
                                    long pointTime, long now, int segment, int totalSegments) {
        float age = Easing.clamp01((float) (now - pointTime) * animationSpeed / Math.max(1L, lifetimeMs));
        float fade = (1.0F - Easing.easeInCubic(age))
                * (0.82F + 0.18F * (float) Math.sin(now / 310.0D * animationSpeed));
        float along = segment / (float) totalSegments;
        float hue = (along + (float) (now / 12000.0D * animationSpeed)) % 1.0F;
        int color1 = useThemeColors ? WorldRenderUtil.themeColor(hue) : mix(0xFF61D8C2, 0xFFFF78B7, along);
        int color2 = useThemeColors ? WorldRenderUtil.themeColor((hue + 0.08F) % 1.0F) : color1;

        if (trailStyle == 0) {
            WorldRenderUtil.lineGradient(entry, lines, x1, y1, z1, x2, y2, z2,
                    color1, color2, fade * 0.10F, fade * 0.28F);
            WorldRenderUtil.lineGradient(entry, lines, x1, y1, z1, x2, y2, z2,
                    color1, color2, fade * 0.42F, fade * 0.76F);
        } else if (trailStyle == 1) {
            WorldRenderUtil.line(entry, lines, x1, y1 + trailSize, z1, x2, y2 + trailSize, z2,
                    color1, fade * 0.46F);
            WorldRenderUtil.line(entry, lines, x1, y1 - trailSize, z1, x2, y2 - trailSize, z2,
                    color2, fade * 0.46F);
            WorldRenderUtil.lineGradient(entry, lines, x1, y1, z1, x2, y2, z2,
                    color1, color2, fade * 0.48F, fade * 0.92F);
        } else if (trailStyle == 3) {
            WorldRenderUtil.line(entry, lines, x1, y1 + trailSize * 0.72D, z1, x2, y2 + trailSize * 0.72D, z2,
                    0xFFFF6B6B, fade * 0.38F);
            WorldRenderUtil.line(entry, lines, x1, y1 - trailSize * 0.72D, z1, x2, y2 - trailSize * 0.72D, z2,
                    0xFF66C7FF, fade * 0.38F);
            WorldRenderUtil.lineGradient(entry, lines, x1, y1, z1, x2, y2, z2,
                    color1, color2, fade * 0.64F, fade);
        } else {
            WorldRenderUtil.lineGradient(entry, lines, x1, y1, z1, x2, y2, z2,
                    color1, color2, fade * 0.82F, fade);
        }
    }

    private static double distanceSquared(double x1, double y1, double z1, double x2, double y2, double z2) {
        double dx = x1 - x2;
        double dy = y1 - y2;
        double dz = z1 - z2;
        return dx * dx + dy * dy + dz * dz;
    }

    private static int mix(int from, int to, float t) {
        int r = Math.round(((from >>> 16) & 0xFF) + (((to >>> 16) & 0xFF) - ((from >>> 16) & 0xFF)) * t);
        int g = Math.round(((from >>> 8) & 0xFF) + (((to >>> 8) & 0xFF) - ((from >>> 8) & 0xFF)) * t);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
