package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.social.SocialManager;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Subtle camera-origin lines to selected nearby entities. */
public final class TracersModule extends Module {

    private static volatile boolean active;
    private static volatile boolean players = true;
    private static volatile boolean invisibles = true;
    private static volatile boolean mobs;
    private static volatile float range = 48.0F;
    private static volatile float animationSpeed = 1.0F;
    private static volatile float markerSize = 0.18F;
    private static volatile boolean useThemeColors = true;

    private final BooleanSetting playerSetting = add(new BooleanSetting("players", "Players", "Игроки",
            "Draw lines to other players.", "Рисовать линии к другим игрокам.", true));
    private final BooleanSetting invisibleSetting = add(new BooleanSetting("invisibles", "Invisibles", "Невидимые",
            "Draw tracers to invisible players.", "Показывать линии к невидимым игрокам.", true));
    private final BooleanSetting mobSetting = add(new BooleanSetting("mobs", "Mobs", "Мобы",
            "Draw lines to living mobs.", "Рисовать линии к живым мобам.", false));
    private final NumberSetting rangeSetting = add(NumberSetting.ofDouble("range", "Range", "Дальность",
            "Maximum distance for a tracer.", "Максимальная дальность линии.",
            48.0, 8.0, 128.0, 1.0, "m"));
    private final NumberSetting sizeSetting = add(NumberSetting.ofDouble("size", "Marker Size", "Размер маркера",
            "Size of the target-end tracer ring.", "Размер кольца у цели.",
            0.18, 0.06, 0.5, 0.02, "m"));
    private final NumberSetting speedSetting = add(NumberSetting.ofDouble("speed", "Animation Speed", "Скорость анимации",
            "Controls the tracer pulse and marker rotation.", "Скорость пульсации и вращения маркера.",
            1.0, 0.2, 3.0, 0.1, "x"));
    private final BooleanSetting themeColors = add(new BooleanSetting("theme_colors", "Theme Colors", "Цвета темы",
            "Use the active client theme accents.", "Использовать акцентные цвета темы.", true));

    public TracersModule() {
        super("tracers", "Tracers", "Трейсеры",
                "Smooth, softly faded lines to nearby entities.",
                "Плавные линии с мягким затуханием к ближайшим сущностям.",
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
        players = playerSetting.get();
        invisibles = invisibleSetting.get();
        mobs = mobSetting.get();
        range = (float) rangeSetting.get();
        markerSize = (float) sizeSetting.get();
        animationSpeed = (float) speedSetting.get();
        useThemeColors = themeColors.get();
    }

    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera, float tickDelta) {
        if (!active || !WorldRenderUtil.ready(matrices, consumers, camera)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null) return;

        Vec3d cam = camera.getPos();
        double maxDistanceSq = range * range;
        long now = System.currentTimeMillis();
        float pulse = 0.82F + 0.18F * (float) Math.sin(now / (430.0D / animationSpeed));
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());

        for (Entity entity : client.world.getEntities()) {
            if (!(entity instanceof LivingEntity) || entity == client.player || !entity.isAlive()) continue;
            if (!WorldRenderUtil.isVisible(entity.getBoundingBox())) continue;
            if (entity instanceof PlayerEntity player) {
                if (!players || (player.isInvisible() && !invisibles)
                        || SocialManager.isFriend(player.getGameProfile().getName())) continue;
            } else if (!mobs) continue;
            if (client.player.squaredDistanceTo(entity) > maxDistanceSq) continue;

            double targetX = MathHelper.lerp(tickDelta, entity.lastRenderX, entity.getX());
            double targetY = MathHelper.lerp(tickDelta, entity.lastRenderY, entity.getY())
                    + entity.getHeight() * 0.58D;
            double targetZ = MathHelper.lerp(tickDelta, entity.lastRenderZ, entity.getZ());
            float colorT = entity instanceof PlayerEntity ? 0.78F : 0.22F;
            int color = useThemeColors ? WorldRenderUtil.themeColor(colorT)
                    : entity instanceof PlayerEntity ? 0xFFFF719E : 0xFF61D8C2;
            int accent = useThemeColors ? WorldRenderUtil.themeColor((colorT + 0.2F) % 1.0F) : 0xFFFFFFFF;
            float distanceFade = 1.0F - (float) Math.min(1.0D,
                    client.player.distanceTo(entity) / Math.max(1.0F, range) * 0.72D);
            float opacity = pulse * (0.28F + 0.62F * distanceFade);
            double tx = targetX - cam.x, ty = targetY - cam.y, tz = targetZ - cam.z;

            WorldRenderUtil.lineGradient(entry, lines, 0, 0, 0, tx, ty, tz,
                    color, accent, opacity * 0.06F, opacity * 0.26F);
            WorldRenderUtil.lineGradient(entry, lines, 0, 0, 0, tx, ty, tz,
                    color, accent, opacity * 0.32F, opacity);
            double markerPhase = now / (650.0D / animationSpeed);
            for (int i = 0; i < 20; i++) {
                double a1 = markerPhase + i * Math.PI * 2.0D / 20.0D;
                double a2 = markerPhase + (i + 1) * Math.PI * 2.0D / 20.0D;
                double x1 = tx + Math.cos(a1) * markerSize, z1 = tz + Math.sin(a1) * markerSize;
                double x2 = tx + Math.cos(a2) * markerSize, z2 = tz + Math.sin(a2) * markerSize;
                WorldRenderUtil.lineGradient(entry, lines, x1, ty, z1, x2, ty, z2,
                        color, accent, opacity * 0.16F, opacity * 0.78F);
            }
        }
    }
}
