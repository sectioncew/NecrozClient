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

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Expanding gradient rings emitted when the local player jumps or lands. */
public final class JumpCirclesModule extends Module {

    private static volatile boolean active;
    private static volatile boolean onJump = true;
    private static volatile float radius = 1.3F;
    private static volatile float duration = 0.65F;
    private static volatile float animationSpeed = 1.0F;
    private static volatile boolean useThemeColors = true;
    private static final List<Circle> CIRCLES = new CopyOnWriteArrayList<>();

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
        sampledGround = client != null && client.player != null;
        lastOnGround = sampledGround && client.player.isOnGround();
        sync();
    }

    @Override
    public void onDisable() {
        active = false;
        CIRCLES.clear();
        sampledGround = false;
    }

    @Override
    public void onShutdown() { onDisable(); }

    @Override
    public void onTick(MinecraftClient client) {
        sync();
        if (client == null || client.player == null || client.world == null) {
            CIRCLES.clear();
            sampledGround = false;
            return;
        }

        long now = System.currentTimeMillis();
        CIRCLES.removeIf(circle -> now - circle.createdAt >= duration * 1000.0F / animationSpeed);
        while (CIRCLES.size() > 24) CIRCLES.remove(0);

        boolean onGround = client.player.isOnGround();
        if (sampledGround && onGround != lastOnGround && (onJump ? !onGround : onGround)) {
            Vec3d pos = client.player.getPos();
            CIRCLES.add(new Circle(new Vec3d(pos.x, pos.y + 0.04D, pos.z), now));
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
    }

    public static void clear() { CIRCLES.clear(); }

    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera, float tickDelta) {
        if (!active || CIRCLES.isEmpty() || !WorldRenderUtil.ready(matrices, consumers, camera)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null) return;

        Vec3d cam = camera.getPos();
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        long now = System.currentTimeMillis();
        int segments = 48;
        for (Circle circle : CIRCLES) {
            float t = Easing.clamp01((float) (now - circle.createdAt + tickDelta * 50.0F)
                    / (duration * 1000.0F / animationSpeed));
            float ringRadius = radius * Easing.easeOutCubic(t);
            float alpha = (1.0F - Easing.easeInCubic(t)) * 0.82F;
            if (ringRadius < 0.05F || alpha <= 0.01F) continue;
            double cx = circle.pos.x - cam.x;
            double cy = circle.pos.y - cam.y;
            double cz = circle.pos.z - cam.z;

            for (int i = 0; i < segments; i++) {
                double a1 = i * Math.PI * 2.0D / segments;
                double a2 = (i + 1) * Math.PI * 2.0D / segments;
                double x1 = cx + Math.cos(a1) * ringRadius;
                double z1 = cz + Math.sin(a1) * ringRadius;
                double x2 = cx + Math.cos(a2) * ringRadius;
                double z2 = cz + Math.sin(a2) * ringRadius;
                float hue1 = (i / (float) segments + t * 0.18F) % 1.0F;
                float hue2 = ((i + 1) / (float) segments + t * 0.18F) % 1.0F;
                int color1 = useThemeColors ? WorldRenderUtil.themeColor(hue1) : gradient(hue1);
                int color2 = useThemeColors ? WorldRenderUtil.themeColor(hue2) : gradient(hue2);
                WorldRenderUtil.lineGradient(entry, lines, x1, cy, z1, x2, cy, z2,
                        color1, color2, alpha * 0.13F, alpha * 0.28F);
                WorldRenderUtil.lineGradient(entry, lines, x1, cy, z1, x2, cy, z2,
                        color1, color2, alpha * 0.62F, alpha);
            }
        }
    }

    private static int gradient(float t) {
        int r = Math.round(90 + (255 - 90) * t);
        int g = Math.round(205 + (115 - 205) * t);
        int b = Math.round(255 + (195 - 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private record Circle(Vec3d pos, long createdAt) { }
}
