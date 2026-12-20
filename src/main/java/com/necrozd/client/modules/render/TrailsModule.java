package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.Easing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Time-faded path behind the local player, sampled without touching world state. */
public final class TrailsModule extends Module {

    private static volatile boolean active;
    private static volatile long lifetimeMs = 2600L;
    private static volatile float animationSpeed = 1.0F;
    private static volatile float trailSize = 0.035F;
    private static volatile boolean useThemeColors = true;
    private static final Object LOCK = new Object();
    private static final List<Point> POINTS = new ArrayList<>();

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

    public TrailsModule() {
        super("trails", "Trails", "Следы",
                "A smooth gradient trail follows your movement.",
                "Плавный градиентный след за движением игрока.",
                ModuleCategory.RENDER, false);
    }

    @Override
    public void onEnable() {
        active = true;
        synchronized (LOCK) { POINTS.clear(); }
    }

    @Override
    public void onDisable() {
        active = false;
        synchronized (LOCK) { POINTS.clear(); }
    }

    @Override
    public void onShutdown() { onDisable(); }

    @Override
    public void onTick(MinecraftClient client) {
        active = isEnabled();
        lifetimeMs = Math.round(duration.get() * 1000.0D);
        animationSpeed = (float) speed.get();
        trailSize = (float) size.get();
        useThemeColors = themeColors.get();
        if (client == null || client.player == null || client.world == null) {
            synchronized (LOCK) { POINTS.clear(); }
            return;
        }

        long now = System.currentTimeMillis();
        Vec3d position = client.player.getPos().add(0.0D, 0.08D, 0.0D);
        synchronized (LOCK) {
            POINTS.removeIf(point -> now - point.time >= lifetimeMs);
            Point last = POINTS.isEmpty() ? null : POINTS.get(POINTS.size() - 1);
            if (last == null || last.pos.squaredDistanceTo(position) >= 0.0036D) {
                POINTS.add(new Point(position, now));
            }
            while (POINTS.size() > 160) POINTS.remove(0);
        }
    }

    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera, float tickDelta) {
        if (!active || !WorldRenderUtil.ready(matrices, consumers, camera)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;

        List<Point> snapshot;
        synchronized (LOCK) { snapshot = new ArrayList<>(POINTS); }
        Vec3d smoothPlayerPos = client.player.getLerpedPos(tickDelta).add(0.0D, 0.08D, 0.0D);
        long now = System.currentTimeMillis();
        if (!snapshot.isEmpty()) {
            Point last = snapshot.get(snapshot.size() - 1);
            if (last.pos.squaredDistanceTo(smoothPlayerPos) > 0.0004D) {
                snapshot.add(new Point(smoothPlayerPos, now));
            }
        }
        if (snapshot.size() < 2) return;

        Vec3d cam = camera.getPos();
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        for (int i = 1; i < snapshot.size(); i++) {
            Point from = snapshot.get(i - 1);
            Point to = snapshot.get(i);
            float age = Easing.clamp01((float) (now - to.time) * animationSpeed / Math.max(1L, lifetimeMs));
            float fade = (1.0F - Easing.easeInCubic(age))
                    * (0.82F + 0.18F * (float) Math.sin(now / 310.0D * animationSpeed));
            float along = (float) i / (snapshot.size() - 1);
            float hue = (along + (float) (now / 12000.0D * animationSpeed)) % 1.0F;
            int color1 = useThemeColors ? WorldRenderUtil.themeColor(hue) : mix(0xFF61D8C2, 0xFFFF78B7, along);
            int color2 = useThemeColors ? WorldRenderUtil.themeColor((hue + 0.08F) % 1.0F) : color1;
            double x1 = from.pos.x - cam.x, y1 = from.pos.y - cam.y, z1 = from.pos.z - cam.z;
            double x2 = to.pos.x - cam.x, y2 = to.pos.y - cam.y, z2 = to.pos.z - cam.z;
            WorldRenderUtil.lineGradient(entry, lines, x1, y1, z1, x2, y2, z2,
                    color1, color2, fade * 0.14F, fade * 0.36F);
            WorldRenderUtil.lineGradient(entry, lines, x1, y1, z1, x2, y2, z2,
                    color1, color2, fade * 0.48F, fade * 0.88F);
            WorldRenderUtil.line(entry, lines, x1, y1 + trailSize, z1, x2, y2 + trailSize, z2, color1, fade * 0.2F);
            WorldRenderUtil.line(entry, lines, x1, y1 - trailSize, z1, x2, y2 - trailSize, z2, color2, fade * 0.2F);
        }
    }

    private static int mix(int from, int to, float t) {
        int r = Math.round(((from >>> 16) & 0xFF) + (((to >>> 16) & 0xFF) - ((from >>> 16) & 0xFF)) * t);
        int g = Math.round(((from >>> 8) & 0xFF) + (((to >>> 8) & 0xFF) - ((from >>> 8) & 0xFF)) * t);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private record Point(Vec3d pos, long time) { }
}
