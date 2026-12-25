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
import net.minecraft.util.math.Vec3d;

public final class JumpCirclesModule extends Module {

    private static final int CIRCLE_CAPACITY = 24;
    private static final Object CIRCLE_LOCK = new Object();
    private static final double[] CIRCLE_X = new double[CIRCLE_CAPACITY];
    private static final double[] CIRCLE_Y = new double[CIRCLE_CAPACITY];
    private static final double[] CIRCLE_Z = new double[CIRCLE_CAPACITY];
    private static final long[] CIRCLE_TIME = new long[CIRCLE_CAPACITY];
    private static final int SEGMENTS = 48;
    private static final double[] SEGMENT_COS = new double[SEGMENTS];
    private static final double[] SEGMENT_SIN = new double[SEGMENTS];
    private static final float[] PULSE = new float[64];
    static { for (int i = 0; i < SEGMENTS; i++) { double angle = i * Math.PI * 2.0D / SEGMENTS; SEGMENT_COS[i] = Math.cos(angle); SEGMENT_SIN[i] = Math.sin(angle); } for (int i = 0; i < PULSE.length; i++) PULSE[i] = (float) (0.5D + 0.5D * Math.sin(i * Math.PI * 2.0D / PULSE.length)); }
    private static int firstCircle;
    private static int circleCount;

    private static volatile boolean active;
    private static volatile boolean onJump = true;
    private static volatile float radius = 1.3F;
    private static volatile float duration = 0.65F;
    private static volatile float animationSpeed = 1.0F;
    private static volatile boolean useThemeColors = true;
    private static volatile int ringStyle;

    private final BooleanSetting jumpOnly = add(new BooleanSetting("on_jump", "On Jump", "При прыжке",
            "Emit a ring when jumping instead of on landing.",
            "Создавать кольцо при прыжке, а не при приземлении.", true));
    private final NumberSetting radiusSetting = add(NumberSetting.ofDouble("radius", "Radius", "Радиус",
            "Maximum ring radius in blocks.", "Максимальный радиус кольца в блоках.",
            1.3, 0.4, 4.0, 0.1, "b"));
    private final NumberSetting durationSetting = add(NumberSetting.ofDouble("duration", "Duration", "Длительность",
            "How long a ring stays visible.", "Сколько времени видно кольцо.",
            0.65, 0.2, 2.0, 0.05, "s"));
    private final NumberSetting speedSetting = add(NumberSetting.ofDouble("speed", "Animation Speed", "Скорость анимации",
            "Controls ring expansion and fade speed.", "Скорость расширения и затухания.",
            1.0, 0.2, 3.0, 0.1, "x"));
    private final BooleanSetting themeColors = add(new BooleanSetting("theme_colors", "Theme Colors", "Цвета темы",
            "Use the active client theme accents.", "Использовать акцентные цвета темы.", true));
    private final ModeSetting style = add(new ModeSetting("ring_style", "Ring Style", "Стиль кольца",
            "Choose a neon, ripple, or minimal ring.", "Выбрать неоновое, волновое или минимальное кольцо.",
            1, "Neon", "Ripple", "Minimal", "Refraction", "Pulse"));

    private boolean lastOnGround;
    private boolean sampledGround;

    public JumpCirclesModule() {
        super("jump_circles", "Jump Circles", "Кольца прыжка",
                "Soft expanding rings at your feet when jumping.",
                "Мягкие расширяющиеся кольца при прыжке.",
                ModuleCategory.RENDER, false);
    }

    @Override
    public void onEnable() {
        MinecraftClient client = MinecraftClient.getInstance();
        sampledGround = client != null && client.player != null && client.world != null;
        lastOnGround = sampledGround && client.player.isOnGround();
        sync();
    }

    @Override
    public void onDisable() {
        active = false;
        clear();
        sampledGround = false;
    }

    @Override
    public void onShutdown() {
        onDisable();
    }

    @Override
    public void onWorldChange() {
        sampledGround = false;
        clear();
    }

    @Override
    public void onTick(MinecraftClient client) {
        sync();
        if (client == null || client.player == null || client.world == null) {
            clear();
            sampledGround = false;
            return;
        }

        long now = System.currentTimeMillis();
        long lifetime = Math.max(1L, Math.round(duration * 1000.0F / animationSpeed));
        boolean onGround = client.player.isOnGround();

        synchronized (CIRCLE_LOCK) {
            while (circleCount > 0) {
                int oldest = firstCircle;
                if (now - CIRCLE_TIME[oldest] < lifetime) break;
                firstCircle = (firstCircle + 1) % CIRCLE_CAPACITY;
                circleCount--;
            }

            if (sampledGround && onGround != lastOnGround && (onJump ? !onGround : onGround)) {
                if (circleCount == CIRCLE_CAPACITY) {
                    firstCircle = (firstCircle + 1) % CIRCLE_CAPACITY;
                    circleCount--;
                }
                int index = (firstCircle + circleCount) % CIRCLE_CAPACITY;
                CIRCLE_X[index] = client.player.getX();
                CIRCLE_Y[index] = client.player.getY() + 0.04D;
                CIRCLE_Z[index] = client.player.getZ();
                CIRCLE_TIME[index] = now;
                circleCount++;
            }
        }

        sampledGround = true;
        lastOnGround = onGround;
    }

    private void sync() {
        active = isEnabled();
        onJump = jumpOnly.get();
        radius = (float) radiusSetting.get();
        duration = Math.max(0.1F, (float) durationSetting.get());
        animationSpeed = (float) speedSetting.get();
        useThemeColors = themeColors.get();
        ringStyle = style.getIndex();
    }

    public static void clear() {
        synchronized (CIRCLE_LOCK) {
            firstCircle = 0;
            circleCount = 0;
        }
    }

    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera, float tickDelta) {
        if (!active || !WorldRenderUtil.ready(matrices, consumers, camera)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null) return;

        Vec3d cameraPosition = camera.getPos();
        double cameraX = cameraPosition.x;
        double cameraY = cameraPosition.y;
        double cameraZ = cameraPosition.z;
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        long now = System.currentTimeMillis();
        long lifetime = Math.max(1L, Math.round(duration * 1000.0F / animationSpeed));

        synchronized (CIRCLE_LOCK) {
            int segments = 48;
            for (int circle = 0; circle < circleCount; circle++) {
                int index = (firstCircle + circle) % CIRCLE_CAPACITY;
                double boundRadius = radius + 0.1D;
                if (!WorldRenderUtil.isVisible(CIRCLE_X[index] - boundRadius, CIRCLE_Y[index] - 0.15D,
                        CIRCLE_Z[index] - boundRadius, CIRCLE_X[index] + boundRadius,
                        CIRCLE_Y[index] + 0.15D, CIRCLE_Z[index] + boundRadius)) continue;
                float t = Easing.clamp01((float) (now - CIRCLE_TIME[index] + tickDelta * 50.0F) / lifetime);
                float ringRadius = radius * Easing.easeOutCubic(t);
                if (ringStyle == 4) ringRadius *= 0.94F + PULSE[(int) (now / 45L) & 63] * 0.06F;
                float alpha = (1.0F - Easing.easeInCubic(t)) * 0.82F;
                if (ringRadius < 0.05F || alpha <= 0.01F) continue;

                double cx = CIRCLE_X[index] - cameraX;
                double cy = CIRCLE_Y[index] - cameraY;
                double cz = CIRCLE_Z[index] - cameraZ;
                for (int segment = 0; segment < segments; segment++) {
                    int nextSegment = (segment + 1) % SEGMENTS;
                    double x1 = cx + SEGMENT_COS[segment] * ringRadius;
                    double z1 = cz + SEGMENT_SIN[segment] * ringRadius;
                    double x2 = cx + SEGMENT_COS[nextSegment] * ringRadius;
                    double z2 = cz + SEGMENT_SIN[nextSegment] * ringRadius;
                    float hue1 = (segment / (float) segments + t * 0.18F) % 1.0F;
                    float hue2 = ((segment + 1) / (float) segments + t * 0.18F) % 1.0F;
                    int color1 = useThemeColors ? WorldRenderUtil.themeColor(hue1) : gradient(hue1);
                    int color2 = useThemeColors ? WorldRenderUtil.themeColor(hue2) : gradient(hue2);
                    if (ringStyle != 2) {
                        WorldRenderUtil.lineGradient(entry, lines, x1, cy, z1, x2, cy, z2,
                                color1, color2, alpha * (ringStyle == 0 ? 0.08F : 0.16F),
                                alpha * (ringStyle == 0 ? 0.24F : 0.38F));
                    }
                    WorldRenderUtil.lineGradient(entry, lines, x1, cy, z1, x2, cy, z2,
                            color1, color2, alpha * (ringStyle == 2 ? 0.78F : 0.62F), alpha);
                    if (ringStyle == 3) {
                        WorldRenderUtil.lineGradient(entry, lines, x1, cy + 0.018D, z1, x2, cy + 0.018D, z2,
                                color2, color1, alpha * 0.12F, alpha * 0.24F);
                        WorldRenderUtil.lineGradient(entry, lines, x1, cy - 0.018D, z1, x2, cy - 0.018D, z2,
                                color1, color2, alpha * 0.12F, alpha * 0.24F);
                    }
                    if (ringStyle == 1) {
                        double rippleRadius = ringRadius * 1.12D;
                        double rx1 = cx + SEGMENT_COS[segment] * rippleRadius;
                        double rz1 = cz + SEGMENT_SIN[segment] * rippleRadius;
                        double rx2 = cx + SEGMENT_COS[nextSegment] * rippleRadius;
                        double rz2 = cz + SEGMENT_SIN[nextSegment] * rippleRadius;
                        WorldRenderUtil.lineGradient(entry, lines, rx1, cy + 0.012D, rz1, rx2, cy + 0.012D, rz2,
                                color1, color2, alpha * 0.16F, alpha * 0.32F);
                    }
                }
            }
        }
    }

    private static int gradient(float t) {
        int r = Math.round(90 + (255 - 90) * t);
        int g = Math.round(205 + (115 - 205) * t);
        int b = Math.round(255 + (195 - 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
