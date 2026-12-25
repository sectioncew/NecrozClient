package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;

/** Fixed-table animated hat geometry with distance-adaptive segment budgets. */
public final class ChinaHatModule extends Module {
    private static final int TABLE_SIZE = 64;
    private static final double[] COS = new double[TABLE_SIZE];
    private static final double[] SIN = new double[TABLE_SIZE];
    private static final int[] GRADIENT = new int[TABLE_SIZE];
    static {
        for (int i = 0; i < TABLE_SIZE; i++) {
            double angle = i * Math.PI * 2.0D / TABLE_SIZE;
            COS[i] = Math.cos(angle);
            SIN[i] = Math.sin(angle);
            float t = i / (float) TABLE_SIZE;
            GRADIENT[i] = gradientColor(t);
        }
    }

    private static volatile boolean active;
    private static volatile boolean spin = true;
    private static volatile float radius = 0.72F;
    private static volatile float animationSpeed = 1.0F;
    private static volatile boolean useThemeColors = true;
    private static volatile boolean physics = true;
    private static volatile boolean wave = true;
    private static volatile boolean gradient = true;
    private static volatile float waveAmplitude = 0.035F;
    private static volatile float tiltX;
    private static volatile float tiltZ;
    private static volatile int phaseTick;

    private final BooleanSetting spinSetting = add(new BooleanSetting("spin", "Rotate", "Вращение",
            "Slowly rotate the hat spokes.", "Медленно вращать лучи шляпы.", true));
    private final NumberSetting radiusSetting = add(NumberSetting.ofDouble("radius", "Radius", "Радиус",
            "Width of the hat brim.", "Ширина полей шляпы.", 0.72, 0.35, 1.2, 0.03, "b"));
    private final NumberSetting speedSetting = add(NumberSetting.ofDouble("speed", "Animation Speed", "Скорость анимации",
            "Controls rotation and gradient flow.", "Скорость вращения и движения градиента.", 1.0, 0.2, 3.0, 0.1, "x"));
    private final BooleanSetting themeColors = add(new BooleanSetting("theme_colors", "Theme Colors", "Цвета темы",
            "Use the active client theme accents.", "Использовать акцентные цвета темы.", true));
    private final BooleanSetting physicsSetting = add(new BooleanSetting("physics", "Physics", "Физика",
            "Tilt the brim against player movement.", "Наклонять поля против движения игрока.", true));
    private final BooleanSetting waveSetting = add(new BooleanSetting("wave", "Wave", "Волна",
            "Animate the brim height with a cached wave table.", "Анимировать высоту полей по таблице синусов.", true));
    private final BooleanSetting gradientSetting = add(new BooleanSetting("gradient", "Gradient", "Градиент",
            "Use a precomputed color gradient.", "Использовать заранее рассчитанный градиент.", true));
    private final NumberSetting waveAmplitudeSetting = add(NumberSetting.ofDouble("wave_amplitude", "Wave Amplitude", "Амплитуда волны",
            "Maximum brim height variation.", "Максимальное изменение высоты полей.", 0.035, 0.0, 0.12, 0.005, "m"));

    public ChinaHatModule() {
        super("china_hat", "China Hat", "Китайская шляпа",
                "A physics-driven gradient hat above your character.",
                "Шляпа с физикой и градиентом над персонажем.",
                ModuleCategory.RENDER, false);
    }

    @Override public void onEnable() { sync(); }
    @Override public void onDisable() { reset(); }
    @Override public void onShutdown() { reset(); }
    @Override public void onWorldChange() { reset(); }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) {
            active = false;
            tiltX = tiltZ = 0.0F;
            return;
        }
        sync();
        phaseTick = (phaseTick + 1) & 4095;
        if (physics) {
            double vx = client.player.getVelocity().x;
            double vz = client.player.getVelocity().z;
            tiltX = clamp((float) (-vz * 0.8D), -0.16F, 0.16F);
            tiltZ = clamp((float) (vx * 0.8D), -0.16F, 0.16F);
        } else {
            tiltX = tiltZ = 0.0F;
        }
    }

    private void sync() {
        active = isEnabled();
        spin = spinSetting.get();
        radius = (float) radiusSetting.get();
        animationSpeed = (float) speedSetting.get();
        useThemeColors = themeColors.get();
        physics = physicsSetting.get();
        wave = waveSetting.get();
        gradient = gradientSetting.get();
        waveAmplitude = (float) waveAmplitudeSetting.get();
    }

    private static void reset() {
        active = false;
        tiltX = tiltZ = 0.0F;
        phaseTick = 0;
    }

    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera, float tickDelta) {
        if (!active || !WorldRenderUtil.ready(matrices, consumers, camera)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;

        double px = client.player.lastRenderX + (client.player.getX() - client.player.lastRenderX) * tickDelta;
        double py = client.player.lastRenderY + (client.player.getY() - client.player.lastRenderY) * tickDelta;
        double pz = client.player.lastRenderZ + (client.player.getZ() - client.player.lastRenderZ) * tickDelta;
        double cx = px - camera.getPos().x;
        double cy = py + client.player.getHeight() + 0.15D - camera.getPos().y;
        double cz = pz - camera.getPos().z;
        double dx = px - camera.getPos().x;
        double dy = py - camera.getPos().y;
        double dz = pz - camera.getPos().z;
        double distanceSquared = dx * dx + dy * dy + dz * dz;
        int segments = distanceSquared < 64.0D ? 64 : distanceSquared < 400.0D ? 48 : 32;
        int stride = TABLE_SIZE / segments;
        int phase = spin ? (phaseTick / Math.max(1, (int) (4.0F / animationSpeed))) & 63 : 0;
        MatrixStack.Entry entry = matrices.peek();
        double apexY = cy + 0.26D;

        VertexConsumerProvider.Immediate immediate = consumers instanceof VertexConsumerProvider.Immediate imm ? imm : null;
        VertexConsumer fill = consumers.getBuffer(RenderLayer.getDebugFilledBox());
        for (int i = 0; i < segments; i++) {
            int a = (phase + i * stride) & 63;
            int b = (a + stride) & 63;
            double x1 = cx + COS[a] * radius;
            double z1 = cz + SIN[a] * radius;
            double x2 = cx + COS[b] * radius;
            double z2 = cz + SIN[b] * radius;
            double y1 = brimY(a, cy, tiltX, tiltZ);
            double y2 = brimY(b, cy, tiltX, tiltZ);
            int color1 = colorAt(a);
            int color2 = colorAt(b);
            hatVertex(entry, fill, cx, apexY, cz, color1, 0.035D);
            hatVertex(entry, fill, x1, y1, z1, color1, 0.035D);
            hatVertex(entry, fill, x2, y2, z2, color2, 0.035D);
        }
        if (immediate != null) immediate.draw(RenderLayer.getDebugFilledBox());

        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        for (int i = 0; i < segments; i++) {
            int a = (phase + i * stride) & 63;
            int b = (a + stride) & 63;
            double x1 = cx + COS[a] * radius;
            double z1 = cz + SIN[a] * radius;
            double x2 = cx + COS[b] * radius;
            double z2 = cz + SIN[b] * radius;
            double y1 = brimY(a, cy, tiltX, tiltZ);
            double y2 = brimY(b, cy, tiltX, tiltZ);
            int color1 = colorAt(a);
            int color2 = colorAt(b);
            WorldRenderUtil.lineGradient(entry, lines, x1, y1, z1, x2, y2, z2, color1, color2, 0.14F, 0.42F);
            WorldRenderUtil.lineGradient(entry, lines, x1, y1, z1, x2, y2, z2, color1, color2, 0.58F, 0.92F);
            if ((i & 1) == 0) WorldRenderUtil.glowLine(entry, lines, cx, apexY, cz, x1, y1, z1, color1, 0.5F);
        }
        if (immediate != null) immediate.draw(RenderLayer.getLines());
    }

    private static double brimY(int index, double baseY, float xTilt, float zTilt) {
        double waveOffset = wave ? SIN[(index + phaseTick) & 63] * waveAmplitude : 0.0D;
        return baseY + COS[index] * zTilt * radius + SIN[index] * xTilt * radius + waveOffset;
    }

    private static int colorAt(int index) {
        if (useThemeColors) return WorldRenderUtil.themeColor(index / 64.0F);
        if (gradient) return GRADIENT[index & 63];
        return 0xFF75D8C8;
    }

    private static void hatVertex(MatrixStack.Entry entry, VertexConsumer out,
                                  double x, double y, double z, int color, double alpha) {
        out.vertex(entry, (float) x, (float) y, (float) z)
                .color(((color >>> 16) & 0xFF) / 255.0F,
                        ((color >>> 8) & 0xFF) / 255.0F,
                        (color & 0xFF) / 255.0F,
                        ((color >>> 24) & 0xFF) / 255.0F * (float) alpha);
    }

    private static int gradientColor(float t) {
        float p = t < 0.5F ? t * 2.0F : (1.0F - t) * 2.0F;
        int r = Math.round(92.0F + (255.0F - 92.0F) * p);
        int g = Math.round(210.0F + (116.0F - 210.0F) * p);
        int b = Math.round(222.0F + (188.0F - 222.0F) * p);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
