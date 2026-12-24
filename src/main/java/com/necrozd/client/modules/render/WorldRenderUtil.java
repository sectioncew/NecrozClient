package com.necrozd.client.modules.render;

import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.util.math.Box;
import org.joml.FrustumIntersection;
import com.necrozd.client.mixin.FrustumAccessor;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;

/** World-space helpers that write through Minecraft's buffers without changing global GL state. */
final class WorldRenderUtil {

    private WorldRenderUtil() { }

    private static Frustum activeFrustum;

    static void setFrustum(Frustum frustum) {
        activeFrustum = frustum;
    }

    static void clearFrustum() {
        activeFrustum = null;
    }

    static boolean isVisible(Box bounds) {
        return bounds == null || isVisible(bounds.minX, bounds.minY, bounds.minZ,
                bounds.maxX, bounds.maxY, bounds.maxZ);
    }

    /** Tests an AABB directly against the cached JOML frustum without constructing Box objects. */
    static boolean isVisible(double minX, double minY, double minZ,
                             double maxX, double maxY, double maxZ) {
        Frustum frustum = activeFrustum;
        if (frustum == null) return true;
        FrustumIntersection intersection = ((FrustumAccessor) (Object) frustum).necrozd$getFrustumIntersection();
        double cameraX = frustum.getX();
        double cameraY = frustum.getY();
        double cameraZ = frustum.getZ();
        return intersection.testAab((float) (minX - cameraX), (float) (minY - cameraY),
                (float) (minZ - cameraZ), (float) (maxX - cameraX),
                (float) (maxY - cameraY), (float) (maxZ - cameraZ));
    }

    static boolean ready(MatrixStack matrices, Object consumers, Camera camera) {
        return matrices != null && consumers != null && camera != null;
    }

    static int themeColor(float t) {
        Theme theme = ThemeManager.current();
        return (theme == null ? Theme.MIDNIGHT : theme).accent(t);
    }

    static void glowLine(MatrixStack.Entry entry, VertexConsumer lines,
                         double x1, double y1, double z1, double x2, double y2, double z2,
                         int color, float opacity) {
        line(entry, lines, x1, y1, z1, x2, y2, z2, color, opacity * 0.14F);
        line(entry, lines, x1, y1, z1, x2, y2, z2, color, opacity);
    }

    static void line(MatrixStack.Entry entry, VertexConsumer lines,
                     double x1, double y1, double z1, double x2, double y2, double z2,
                     int color, float opacity) {
        lineGradient(entry, lines, x1, y1, z1, x2, y2, z2,
                color, color, opacity, opacity);
    }

    static void lineGradient(MatrixStack.Entry entry, VertexConsumer lines,
                             double x1, double y1, double z1, double x2, double y2, double z2,
                             int color1, int color2, float opacity1, float opacity2) {
        if (entry == null || lines == null) return;
        float nx = (float) (x2 - x1);
        float ny = (float) (y2 - y1);
        float nz = (float) (z2 - z1);
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length > 0.0001F) {
            nx /= length;
            ny /= length;
            nz /= length;
        } else {
            nx = 0.0F;
            ny = 1.0F;
            nz = 0.0F;
        }
        colorVertex(entry, lines, x1, y1, z1, color1, opacity1, nx, ny, nz);
        colorVertex(entry, lines, x2, y2, z2, color2, opacity2, nx, ny, nz);
    }

    private static void colorVertex(MatrixStack.Entry entry, VertexConsumer lines,
                                    double x, double y, double z, int color, float opacity,
                                    float nx, float ny, float nz) {
        float alpha = ((color >>> 24) & 0xFF) / 255.0F * clamp01(opacity);
        if (alpha <= 0.001F) return;
        lines.vertex(entry, (float) x, (float) y, (float) z)
                .color(((color >>> 16) & 0xFF) / 255.0F,
                        ((color >>> 8) & 0xFF) / 255.0F,
                        (color & 0xFF) / 255.0F, alpha)
                .normal(entry, nx, ny, nz);
    }

    static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    static double lerp(double from, double to, float amount) {
        return from + (to - from) * clamp01(amount);
    }
}
