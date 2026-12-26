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

/** Fixed-capacity event-driven particle ring; tick updates and render allocate no particles. */
public final class ParticlesModule extends Module {
    private static final int CAPACITY = 128;
    private static final int MASK = CAPACITY - 1;
    private static final double[] X = new double[CAPACITY];
    private static final double[] Y = new double[CAPACITY];
    private static final double[] Z = new double[CAPACITY];
    private static final double[] VX = new double[CAPACITY];
    private static final double[] VY = new double[CAPACITY];
    private static final double[] VZ = new double[CAPACITY];
    private static final float[] LIFE = new float[CAPACITY];
    private static final int[] COLOR = new int[CAPACITY];
    private static int first;
    private static int size;
    private static long randomState = 0x6A09E667F3BCC909L;
    private static double lastX;
    private static double lastY;
    private static double lastZ;
    private static int lastHurtTime;
    private static boolean sampled;

    private static volatile boolean active;
    private static volatile boolean orbit = true;
    private static volatile int particleLimit = 32;
    private static volatile float particleSize = 1.0F;
    private static volatile float animationSpeed = 1.0F;
    private static volatile boolean useThemeColors = true;
    private static volatile int tickPhase;

    private final BooleanSetting orbitSetting = add(new BooleanSetting("orbit", "Orbit", "Орбита",
            "Keep a subtle orbit bias while particles drift.", "Сохранять лёгкое орбитальное движение частиц.", true));
    private final NumberSetting countSetting = add(NumberSetting.ofInt("count", "Particle Count", "Количество",
            "Maximum active particles in the fixed pool.", "Максимум активных частиц в фиксированном пуле.", 32, 6, 96, ""));
    private final NumberSetting sizeSetting = add(NumberSetting.ofDouble("size", "Particle Size", "Размер частиц",
            "Scales particle cross sections.", "Масштаб сечения частиц.", 1.0, 0.5, 2.5, 0.1, "x"));
    private final NumberSetting speedSetting = add(NumberSetting.ofDouble("speed", "Animation Speed", "Скорость анимации",
            "Controls particle drift and fade.", "Скорость движения и затухания частиц.", 1.0, 0.2, 3.0, 0.1, "x"));
    private final BooleanSetting themeColors = add(new BooleanSetting("theme_colors", "Theme Colors", "Цвета темы",
            "Use the active client theme accents.", "Использовать акцентные цвета темы.", true));

    public ParticlesModule() {
        super("particles", "Particles", "Частицы",
                "Event-driven motes with a fixed memory pool.",
                "Частицы по событиям с фиксированным пулом памяти.",
                ModuleCategory.RENDER, false);
    }

    @Override public void onEnable() { sync(); reset(); }
    @Override public void onDisable() { reset(); }
    @Override public void onShutdown() { reset(); }
    @Override public void onWorldChange() { reset(); }

    @Override
    public void onTick(MinecraftClient client) {
        sync();
        if (client == null || client.player == null || client.world == null) {
            reset();
            return;
        }
        tickPhase++;
        double px = client.player.getX();
        double py = client.player.getY() + 0.65D;
        double pz = client.player.getZ();
        int hurtTime = client.player.hurtTime;
        if (sampled) {
            double dx = px - lastX;
            double dy = py - lastY;
            double dz = pz - lastZ;
            if (dx * dx + dy * dy + dz * dz > 0.0225D || hurtTime > lastHurtTime) {
                int burst = hurtTime > lastHurtTime ? 8 : 4;
                for (int i = 0; i < burst; i++) spawn(px, py, pz);
            }
        }
        lastX = px;
        lastY = py;
        lastZ = pz;
        lastHurtTime = hurtTime;
        sampled = true;

        if (active && AtmosphereModule.hasSeasonalEmission() && tickPhase % 3 == 0) {
            spawnSeasonal(px, py, pz);
        }

        int i = 0;
        while (i < size) {
            int index = (first + i) & MASK;
            LIFE[index] -= 0.035F * animationSpeed;
            if (LIFE[index] <= 0.0F) {
                removeAt(i);
                continue;
            }
            if (orbit) {
                VX[index] += -Z[index] * 0.000015D;
                VZ[index] += X[index] * 0.000015D;
            }
            VY[index] -= 0.00065D;
            X[index] += VX[index];
            Y[index] += VY[index];
            Z[index] += VZ[index];
            VX[index] *= 0.985D;
            VY[index] *= 0.985D;
            VZ[index] *= 0.985D;
            i++;
        }
    }

    private void sync() {
        active = isEnabled();
        orbit = orbitSetting.get();
        particleLimit = Math.min(CAPACITY, Math.max(1, countSetting.getInt()));
        particleSize = (float) sizeSetting.get();
        animationSpeed = (float) speedSetting.get();
        useThemeColors = themeColors.get();
    }

    private static void spawn(double x, double y, double z) {
        if (!active || particleLimit <= 0) return;
        if (size >= particleLimit) {
            first = (first + 1) & MASK;
            size--;
        }
        int index = (first + size) & MASK;
        double rx = randomUnit() * 2.0D - 1.0D;
        double ry = randomUnit() * 2.0D - 1.0D;
        double rz = randomUnit() * 2.0D - 1.0D;
        X[index] = x + rx * 0.22D;
        Y[index] = y + ry * 0.18D;
        Z[index] = z + rz * 0.22D;
        VX[index] = rx * 0.012D;
        VY[index] = 0.008D + randomUnit() * 0.012D;
        VZ[index] = rz * 0.012D;
        LIFE[index] = 1.0F;
        float hue = (float) ((tickPhase * 0.013D + randomUnit() * 0.25D) % 1.0D);
        COLOR[index] = AtmosphereModule.tintParticle(useThemeColors ? WorldRenderUtil.themeColor(hue)
                : ((index & 1) == 0 ? 0xFF75DFFF : 0xFFFF83C3));
        size++;
    }

    /** Seasonal weather shares the existing bounded ring; it never creates Particle objects. */
    private static void spawnSeasonal(double x, double y, double z) {
        if (particleLimit <= 0) return;
        if (size >= particleLimit) {
            first = (first + 1) & MASK;
            size--;
        }
        int index = (first + size) & MASK;
        double rx = randomUnit() * 2.0D - 1.0D;
        double rz = randomUnit() * 2.0D - 1.0D;
        X[index] = x + rx * 6.0D;
        Y[index] = y + 2.0D + randomUnit() * 3.5D;
        Z[index] = z + rz * 6.0D;
        int preset = AtmosphereModule.selectedPreset();
        double fall = preset == 11 ? 0.0045D : preset == 8 ? 0.0018D : 0.0028D;
        VX[index] = rx * 0.0022D + AtmosphereModule.sunDirX() * 0.0007D;
        VY[index] = -fall - randomUnit() * fall;
        VZ[index] = rz * 0.0022D + AtmosphereModule.sunDirZ() * 0.0007D;
        LIFE[index] = 1.0F;
        COLOR[index] = AtmosphereModule.seasonalParticleColor();
        size++;
    }

    private static double randomUnit() {
        long x = randomState;
        x ^= x << 13;
        x ^= x >>> 7;
        x ^= x << 17;
        randomState = x;
        return (x >>> 11) * 0x1.0p-53D;
    }

    private static void removeAt(int offset) {
        int remove = (first + offset) & MASK;
        int last = (first + size - 1) & MASK;
        if (remove != last) {
            X[remove] = X[last]; Y[remove] = Y[last]; Z[remove] = Z[last];
            VX[remove] = VX[last]; VY[remove] = VY[last]; VZ[remove] = VZ[last];
            LIFE[remove] = LIFE[last]; COLOR[remove] = COLOR[last];
        }
        size--;
    }

    private static void reset() {
        active = false;
        first = size = 0;
        sampled = false;
        lastHurtTime = 0;
        lastX = lastY = lastZ = 0.0D;
        tickPhase = 0;
        randomState = 0x6A09E667F3BCC909L;
    }

    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera, float tickDelta) {
        if (!active || size == 0 || !WorldRenderUtil.ready(matrices, consumers, camera)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;
        double camX = camera.getPos().x;
        double camY = camera.getPos().y;
        double camZ = camera.getPos().z;
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        for (int i = 0; i < size; i++) {
            int index = (first + i) & MASK;
            float life = LIFE[index];
            float pulse = life * (0.72F + 0.28F * (float) Math.sin((tickPhase + i * 3) * 0.11D));
            double particle = (0.018D + 0.012D * pulse) * particleSize;
            double x = X[index] - camX;
            double y = Y[index] - camY;
            double z = Z[index] - camZ;
            int color = COLOR[index];
            WorldRenderUtil.line(entry, lines, x - particle, y, z, x + particle, y, z, color, pulse * 0.18F);
            WorldRenderUtil.line(entry, lines, x, y - particle, z, x, y + particle, z, color, pulse * 0.18F);
            WorldRenderUtil.line(entry, lines, x, y, z - particle, x, y, z + particle, color, pulse * 0.18F);
            WorldRenderUtil.line(entry, lines, x - particle * 0.45D, y, z, x + particle * 0.45D, y, z, color, pulse);
            WorldRenderUtil.line(entry, lines, x, y - particle * 0.45D, z, x, y + particle * 0.45D, z, color, pulse);
            WorldRenderUtil.line(entry, lines, x, y, z - particle * 0.45D, x, y, z + particle * 0.45D, color, pulse);
        }
    }
}
