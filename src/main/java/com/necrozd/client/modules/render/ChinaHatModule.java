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

/** Lightweight animated cone/rim drawn above the local player's head. */
public final class ChinaHatModule extends Module {

    private static volatile boolean active;
    private static volatile boolean spin = true;
    private static volatile float radius = 0.72F;
    private static volatile float animationSpeed = 1.0F;
    private static volatile boolean useThemeColors = true;

    private final BooleanSetting spinSetting = add(new BooleanSetting("spin", "Rotate", "Вращение",
            "Slowly rotate the hat spokes.", "Медленно вращать лучи шляпы.", true));
    private final NumberSetting radiusSetting = add(NumberSetting.ofDouble("radius", "Radius", "Радиус",
            "Width of the hat brim.", "Ширина полей шляпы.",
            0.72, 0.35, 1.2, 0.03, "b"));
    private final NumberSetting speedSetting = add(NumberSetting.ofDouble("speed", "Animation Speed", "Скорость анимации",
            "Controls rotation and gradient flow.", "Скорость вращения и движения градиента.",
            1.0, 0.2, 3.0, 0.1, "x"));
    private final BooleanSetting themeColors = add(new BooleanSetting("theme_colors", "Theme Colors", "Цвета темы",
            "Use the active client theme accents.", "Использовать акцентные цвета темы.", true));

    public ChinaHatModule() {
        super("china_hat", "China Hat", "Китайская шляпа",
                "A softly glowing gradient hat above your character.",
                "Мягко светящаяся градиентная шляпа над персонажем.",
                ModuleCategory.RENDER, false);
    }

    @Override public void onEnable() { sync(); }
    @Override public void onDisable() { active = false; }
    @Override public void onShutdown() { active = false; }
    @Override public void onTick(MinecraftClient client) { sync(); }

    private void sync() {
        active = isEnabled();
        spin = spinSetting.get();
        radius = (float) radiusSetting.get();
        animationSpeed = (float) speedSetting.get();
        useThemeColors = themeColors.get();
    }

    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera, float tickDelta) {
        if (!active || !WorldRenderUtil.ready(matrices, consumers, camera)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;

        Vec3d cam = camera.getPos();
        Vec3d player = client.player.getLerpedPos(tickDelta);
        double cx = player.x - cam.x;
        double cy = player.y + client.player.getHeight() + 0.15D - cam.y;
        double cz = player.z - cam.z;
        int segments = 64;
        double phase = spin ? System.currentTimeMillis() / (1900.0D / animationSpeed) : 0.0D;
        MatrixStack.Entry entry = matrices.peek();
        double apexY = cy + 0.26D;

        VertexConsumerProvider.Immediate immediate = consumers instanceof VertexConsumerProvider.Immediate imm ? imm : null;

        // Pass 1: filled triangles (DebugFilledBox layer)
        VertexConsumer fill = consumers.getBuffer(RenderLayer.getDebugFilledBox());
        for (int i = 0; i < segments; i++) {
            double a1 = phase + i * Math.PI * 2.0D / segments;
            double a2 = phase + (i + 1) * Math.PI * 2.0D / segments;
            double x1 = cx + Math.cos(a1) * radius;
            double z1 = cz + Math.sin(a1) * radius;
            double x2 = cx + Math.cos(a2) * radius;
            double z2 = cz + Math.sin(a2) * radius;
            float hue = (i / (float) segments + (float) (System.currentTimeMillis() / 12000.0D * animationSpeed)) % 1.0F;
            int color = useThemeColors ? WorldRenderUtil.themeColor(hue) : gradient(hue);
            int nextColor = useThemeColors ? WorldRenderUtil.themeColor((hue + 1.0F / segments) % 1.0F) : color;
            double alpha = 0.035D;
            hatVertex(entry, fill, cx, apexY, cz, color, alpha);
            hatVertex(entry, fill, x1, cy, z1, color, alpha);
            hatVertex(entry, fill, x2, cy, z2, nextColor, alpha);
            hatVertex(entry, fill, x2, cy, z2, nextColor, alpha);
        }
        if (immediate != null) immediate.draw(RenderLayer.getDebugFilledBox());

        // Pass 2: lines (Lines layer)
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        for (int i = 0; i < segments; i++) {
            double a1 = phase + i * Math.PI * 2.0D / segments;
            double a2 = phase + (i + 1) * Math.PI * 2.0D / segments;
            double x1 = cx + Math.cos(a1) * radius;
            double z1 = cz + Math.sin(a1) * radius;
            double x2 = cx + Math.cos(a2) * radius;
            double z2 = cz + Math.sin(a2) * radius;
            float hue = (i / (float) segments + (float) (System.currentTimeMillis() / 12000.0D * animationSpeed)) % 1.0F;
            int color = useThemeColors ? WorldRenderUtil.themeColor(hue) : gradient(hue);
            int nextColor = useThemeColors ? WorldRenderUtil.themeColor((hue + 1.0F / segments) % 1.0F) : color;

            WorldRenderUtil.lineGradient(entry, lines, x1, cy, z1, x2, cy, z2,
                    color, nextColor, 0.14F, 0.42F);
            WorldRenderUtil.lineGradient(entry, lines, x1, cy, z1, x2, cy, z2,
                    color, nextColor, 0.58F, 0.92F);
            if ((i & 1) == 0) {
                WorldRenderUtil.glowLine(entry, lines, cx, apexY, cz, x1, cy, z1, color, 0.5F);
            }
        }
        if (immediate != null) immediate.draw(RenderLayer.getLines());
    }

    private static void hatVertex(MatrixStack.Entry entry, VertexConsumer out,
                                  double x, double y, double z, int color, double alpha) {
        out.vertex(entry, (float) x, (float) y, (float) z)
                .color(((color >>> 16) & 0xFF) / 255.0F,
                        ((color >>> 8) & 0xFF) / 255.0F,
                        (color & 0xFF) / 255.0F,
                        ((color >>> 24) & 0xFF) / 255.0F * (float) alpha);
    }

    private static int gradient(float t) {
        float phase = (float) (0.5D + 0.5D * Math.sin(t * Math.PI * 2.0D + System.currentTimeMillis() / 2600.0D));
        int r = Math.round(100 + (255 - 100) * phase);
        int g = Math.round(205 + (115 - 205) * phase);
        int b = Math.round(225 + (185 - 225) * phase);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}