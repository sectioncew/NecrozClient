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
import net.minecraft.util.math.Vec3d;

/** Deterministic, softly glowing motes orbiting the local player. */
public final class ParticlesModule extends Module {

    private static volatile boolean active;
    private static volatile boolean orbit = true;
    private static volatile int count = 18;
    private static volatile float particleSize = 1.0F;
    private static volatile float animationSpeed = 1.0F;
    private static volatile boolean useThemeColors = true;

    private final BooleanSetting orbitSetting = add(new BooleanSetting("orbit", "Orbit", "Орбита",
            "Animate particles around the player.", "Анимировать частицы вокруг игрока.", true));
    private final NumberSetting countSetting = add(NumberSetting.ofInt("count", "Particle Count", "Количество",
            "Number of visible particles.", "Количество видимых частиц.", 18, 6, 40, ""));
    private final NumberSetting sizeSetting = add(NumberSetting.ofDouble("size", "Particle Size", "Размер частиц",
            "Scales the particles and their halo.", "Масштаб частиц и их свечения.",
            1.0, 0.5, 2.5, 0.1, "x"));
    private final NumberSetting speedSetting = add(NumberSetting.ofDouble("speed", "Animation Speed", "Скорость анимации",
            "Controls orbit and bobbing speed.", "Скорость вращения и покачивания.",
            1.0, 0.2, 3.0, 0.1, "x"));
    private final BooleanSetting themeColors = add(new BooleanSetting("theme_colors", "Theme Colors", "Цвета темы",
            "Use the active client theme accents.", "Использовать акцентные цвета темы.", true));

    public ParticlesModule() {
        super("particles", "Particles", "Частицы",
                "Ambient gradient motes with a soft glow.",
                "Атмосферные градиентные частицы с мягким свечением.",
                ModuleCategory.RENDER, false);
    }

    @Override
    public void onEnable() { sync(); }

    @Override
    public void onDisable() { active = false; }

    @Override
    public void onShutdown() { active = false; }

    @Override
    public void onTick(MinecraftClient client) { sync(); }

    private void sync() {
        active = isEnabled();
        orbit = orbitSetting.get();
        count = countSetting.getInt();
        particleSize = (float) sizeSetting.get();
        animationSpeed = (float) speedSetting.get();
        useThemeColors = themeColors.get();
    }

    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera, float tickDelta) {
        if (!active || !WorldRenderUtil.ready(matrices, consumers, camera)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;

        Vec3d cam = camera.getPos();
        Vec3d player = client.player.getLerpedPos(tickDelta);
        double time = System.currentTimeMillis() / 1000.0D * animationSpeed;
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        for (int i = 0; i < count; i++) {
            double seed = i * 2.399963229728653D;
            double phase = orbit ? time * (0.32D + (i % 5) * 0.035D) + seed : seed;
            double heightPhase = time * 0.8D + seed * 1.7D;
            double radial = 0.48D + 0.28D * (0.5D + 0.5D * Math.sin(seed * 3.1D));
            double x = player.x + Math.cos(phase) * radial - cam.x;
            double z = player.z + Math.sin(phase) * radial - cam.z;
            double y = player.y + 0.35D + (i % 6) * 0.22D
                    + Math.sin(heightPhase) * 0.12D - cam.y;
            float pulse = 0.52F + 0.40F * (float) (0.5D + 0.5D * Math.sin(time * 2.1D + seed));
            float hue = (i / (float) Math.max(1, count) + (float) (time * 0.035D)) % 1.0F;
            int color = useThemeColors ? WorldRenderUtil.themeColor(hue)
                    : (i & 1) == 0 ? 0xFF75DFFF : 0xFFFF83C3;
            double size = (0.025D + 0.012D * pulse) * particleSize;

            // Three tiny axes form a crisp mote; a wider low-alpha pass gives a soft halo.
            WorldRenderUtil.line(entry, lines, x - size, y, z, x + size, y, z, color, pulse * 0.16F);
            WorldRenderUtil.line(entry, lines, x, y - size, z, x, y + size, z, color, pulse * 0.16F);
            WorldRenderUtil.line(entry, lines, x, y, z - size, x, y, z + size, color, pulse * 0.16F);
            WorldRenderUtil.line(entry, lines, x - size * 0.45D, y, z, x + size * 0.45D, y, z, color, pulse);
            WorldRenderUtil.line(entry, lines, x, y - size * 0.45D, z, x, y + size * 0.45D, z, color, pulse);
            WorldRenderUtil.line(entry, lines, x, y, z - size * 0.45D, x, y, z + size * 0.45D, color, pulse);
        }
    }
}
