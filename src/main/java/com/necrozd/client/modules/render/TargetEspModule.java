package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.TargetTracker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Animated gradient ring around the combat target, falling back to the crosshair entity. */
public final class TargetEspModule extends Module {

    private static volatile boolean active;
    private static volatile boolean showPlayers = true;
    private static volatile boolean showMobs = true;
    private static volatile float size = 0.16F;
    private static volatile float animationSpeed = 1.0F;
    private static volatile boolean useThemeColors = true;

    private final BooleanSetting players = add(new BooleanSetting("players", "Players", "Игроки",
            "Highlight players under the crosshair.", "Подсвечивать игроков под прицелом.", true));
    private final BooleanSetting mobs = add(new BooleanSetting("mobs", "Mobs", "Мобы",
            "Highlight mobs under the crosshair.", "Подсвечивать мобов под прицелом.", true));
    private final NumberSetting padding = add(NumberSetting.ofDouble("padding", "Aura Size", "Размер ауры",
            "Extra space around the target aura.", "Дополнительный размер ауры цели.",
            0.16, 0.0, 0.6, 0.02, "m"));
    private final NumberSetting speed = add(NumberSetting.ofDouble("speed", "Animation Speed", "Скорость анимации",
            "Controls the rotation and pulse speed.", "Скорость вращения и пульсации.",
            1.0, 0.2, 3.0, 0.1, "x"));
    private final BooleanSetting themeColors = add(new BooleanSetting("theme_colors", "Theme Colors", "Цвета темы",
            "Use the active client theme accents.", "Использовать акцентные цвета темы.", true));

    public TargetEspModule() {
        super("target_esp", "Target ESP", "Target ESP",
                "An animated 3D ring aura around the entity under your crosshair.",
                "Анимированная 3D-аура вокруг сущности под прицелом.",
                ModuleCategory.RENDER, false);
    }

    @Override public void onEnable() { sync(); }
    @Override public void onDisable() { active = false; }
    @Override public void onShutdown() { active = false; }
    @Override public void onTick(MinecraftClient client) { sync(); }

    private void sync() {
        active = isEnabled();
        showPlayers = players.get();
        showMobs = mobs.get();
        size = (float) padding.get();
        animationSpeed = (float) speed.get();
        useThemeColors = themeColors.get();
    }

    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera, float tickDelta) {
        if (!active || !WorldRenderUtil.ready(matrices, consumers, camera)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null) return;

        Entity looked = TargetTracker.get();
        if (!(looked instanceof LivingEntity)) {
            looked = client.crosshairTarget instanceof EntityHitResult hit
                    ? hit.getEntity() : client.targetedEntity;
        }
        if (!(looked instanceof LivingEntity target) || !target.isAlive() || target == client.player) return;
        if (target instanceof PlayerEntity ? !showPlayers : !showMobs) return;

        Vec3d cam = camera.getPos();
        Box box = target.getBoundingBox();
        if (!WorldRenderUtil.isVisible(box)) return;
        double offsetX = MathHelper.lerp(tickDelta, target.lastRenderX, target.getX()) - target.getX();
        double offsetY = MathHelper.lerp(tickDelta, target.lastRenderY, target.getY()) - target.getY();
        double offsetZ = MathHelper.lerp(tickDelta, target.lastRenderZ, target.getZ()) - target.getZ();
        double x1 = box.minX - size + offsetX - cam.x;
        double y1 = box.minY - size + offsetY - cam.y;
        double z1 = box.minZ - size + offsetZ - cam.z;
        double x2 = box.maxX + size + offsetX - cam.x;
        double y2 = box.maxY + size + offsetY - cam.y;
        double z2 = box.maxZ + size + offsetZ - cam.z;
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());

        float pulse = 0.68F + 0.25F * (float) (0.5D + 0.5D * Math.sin(System.currentTimeMillis() / (260.0D / animationSpeed)));
        int baseColor = useThemeColors ? WorldRenderUtil.themeColor(0.18F)
                : target instanceof PlayerEntity ? 0xFFFF6B9D : 0xFFFFC45B;
        int accent = useThemeColors ? WorldRenderUtil.themeColor(0.92F)
                : target instanceof PlayerEntity ? 0xFFFFC2DA : 0xFFFFEDB0;

        drawBox(matrices, lines, x1, y1, z1, x2, y2, z2, baseColor, pulse * 0.42F);
        double centerX = (x1 + x2) * 0.5D;
        double centerZ = (z1 + z2) * 0.5D;
        double ringRadius = Math.max(x2 - x1, z2 - z1) * 0.56D + size * 0.35D;
        double phase = System.currentTimeMillis() / (820.0D / animationSpeed);
        double travel = 0.5D + 0.5D * Math.sin(phase);
        double ringY = y1 + (y2 - y1) * (0.08D + 0.84D * travel);
        drawRing(entry, lines, centerX, ringY, centerZ, ringRadius, phase, baseColor, accent, pulse);
    }

    private static void drawRing(MatrixStack.Entry entry, VertexConsumer lines,
                                 double cx, double y, double cz, double radius, double phase,
                                 int startColor, int endColor, float alpha) {
        int segments = 56;
        for (int i = 0; i < segments; i++) {
            double a1 = phase + i * Math.PI * 2.0D / segments;
            double a2 = phase + (i + 1) * Math.PI * 2.0D / segments;
            double x1 = cx + Math.cos(a1) * radius, z1 = cz + Math.sin(a1) * radius;
            double x2 = cx + Math.cos(a2) * radius, z2 = cz + Math.sin(a2) * radius;
            float t = i / (float) segments;
            int color1 = mix(startColor, endColor, t);
            int color2 = mix(startColor, endColor, (i + 1) / (float) segments);
            WorldRenderUtil.lineGradient(entry, lines, x1, y, z1, x2, y, z2,
                    color1, color2, alpha * 0.15F, alpha);
        }
    }

    private static void drawBox(MatrixStack matrices, VertexConsumer lines,
                                double x1, double y1, double z1, double x2, double y2, double z2,
                                int color, float alpha) {
        EspModule.drawWireBox(matrices, lines, x1, y1, z1, x2, y2, z2,
                ((color >>> 16) & 0xFF) / 255.0F,
                ((color >>> 8) & 0xFF) / 255.0F,
                (color & 0xFF) / 255.0F, alpha * 0.22F);
    }

    private static int mix(int from, int to, float t) {
        float amount = WorldRenderUtil.clamp01(t);
        int r = Math.round(((from >>> 16) & 0xFF) * (1 - amount) + ((to >>> 16) & 0xFF) * amount);
        int g = Math.round(((from >>> 8) & 0xFF) * (1 - amount) + ((to >>> 8) & 0xFF) * amount);
        int b = Math.round((from & 0xFF) * (1 - amount) + (to & 0xFF) * amount);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}
