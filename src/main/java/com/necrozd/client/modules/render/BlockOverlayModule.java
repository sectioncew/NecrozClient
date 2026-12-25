package com.necrozd.client.modules.render;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.chunk.ChunkStatus;

/** Smoothly cross-fades a softly filled theme-accent outline for the selected block. */
public final class BlockOverlayModule extends Module {

    private static volatile boolean active;
    private static volatile BlockPos previousBlock;
    private static volatile BlockPos selectedBlock;
    private static volatile float transition = 1.0F;
    private static volatile float size = 0.025F;
    private static volatile float speed = 1.0F;
    private static final double[] BOX_SCRATCH = new double[6];
    private static final double[][] CORNERS = new double[8][3];
    private static final int[][] EDGES = {{0,1},{1,2},{2,3},{3,0},{4,5},{5,6},{6,7},{7,4},{0,4},{1,5},{2,6},{3,7}};

    private final NumberSetting sizeSetting = add(NumberSetting.ofDouble("size", "Overlay Size", "Размер подсветки",
            "Padding around the selected block outline.", "Отступ вокруг подсветки блока.",
            0.025, 0.0, 0.12, 0.005, "m"));
    private final NumberSetting speedSetting = add(NumberSetting.ofDouble("speed", "Fade Speed", "Скорость перехода",
            "How quickly the highlight follows the selected block.", "Скорость перехода подсветки.",
            1.0, 0.2, 3.0, 0.1, "x"));

    public BlockOverlayModule() {
        super("block_overlay", "Block Overlay", "Подсветка блока",
                "A smoothly animated, softly glowing selected-block highlight.",
                "Плавная подсветка выбранного блока с мягким свечением.",
                ModuleCategory.RENDER, false);
    }

    @Override public void onEnable() { active = true; transition = 1.0F; }
    @Override public void onDisable() { clear(); }
    @Override public void onShutdown() { clear(); }

    private static void clear() {
        active = false;
        previousBlock = null;
        selectedBlock = null;
        transition = 1.0F;
    }

    @Override
    public void onTick(MinecraftClient client) {
        active = isEnabled();
        size = (float) sizeSetting.get();
        speed = (float) speedSetting.get();
        if (!active || client == null || client.world == null || client.player == null) {
            previousBlock = null;
            selectedBlock = null;
            transition = 1.0F;
            return;
        }

        BlockPos next = client.crosshairTarget instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos().toImmutable() : null;
        if (!java.util.Objects.equals(next, selectedBlock)) {
            previousBlock = selectedBlock;
            selectedBlock = next;
            transition = 0.0F;
        } else {
            transition = Math.min(1.0F, transition + 0.18F * speed);
        }
    }

    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera) {
        if (!active || !WorldRenderUtil.ready(matrices, consumers, camera)) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null) return;

        float blend = WorldRenderUtil.clamp01(transition);
        VertexConsumerProvider.Immediate immediate = consumers instanceof VertexConsumerProvider.Immediate imm ? imm : null;

        if (previousBlock == null && selectedBlock == null) return;
        float pulse = 0.84F + 0.16F * (float) Math.sin(System.currentTimeMillis() / 360.0D);
        float previousOpacity = previousBlock != null && blend < 1.0F ? 1.0F - blend : 0.0F;
        float selectedOpacity = selectedBlock != null ? blend * pulse : 0.0F;

        VertexConsumer fill = consumers.getBuffer(RenderLayer.getDebugFilledBox());
        if (previousOpacity > 0.005F) drawBlockFaces(client, matrices, fill, camera, previousBlock, previousOpacity);
        if (selectedOpacity > 0.005F) drawBlockFaces(client, matrices, fill, camera, selectedBlock, selectedOpacity);
        if (immediate != null) immediate.draw(RenderLayer.getDebugFilledBox());

        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        if (previousOpacity > 0.005F) drawBlockEdges(client, matrices, lines, camera, previousBlock, previousOpacity);
        if (selectedOpacity > 0.005F) drawBlockEdges(client, matrices, lines, camera, selectedBlock, selectedOpacity);
        if (immediate != null) immediate.draw(RenderLayer.getLines());
    }

    private static boolean prepareBox(MinecraftClient client, Camera camera, BlockPos pos, float opacity,
                                      double[] out) {
        if (opacity <= 0.005F) return false;
        if (client.world.getChunkManager().getChunk(pos.getX() >> 4, pos.getZ() >> 4,
                ChunkStatus.FULL, false) == null) return false;
        BlockState state = client.world.getBlockState(pos);
        if (state.isAir()) return false;
        VoxelShape shape = state.getOutlineShape(client.world, pos);
        if (shape.isEmpty()) return false;
        Box local = shape.getBoundingBox();
        double pad = size;
        double minX = pos.getX() + local.minX - pad, minY = pos.getY() + local.minY - pad, minZ = pos.getZ() + local.minZ - pad;
        double maxX = pos.getX() + local.maxX + pad, maxY = pos.getY() + local.maxY + pad, maxZ = pos.getZ() + local.maxZ + pad;
        Vec3d cam = camera.getPos();
        out[0] = minX - cam.x; out[1] = minY - cam.y; out[2] = minZ - cam.z;
        out[3] = maxX - cam.x; out[4] = maxY - cam.y; out[5] = maxZ - cam.z;
        return true;
    }

    private static void drawBlockFaces(MinecraftClient client, MatrixStack matrices, VertexConsumer out,
                                       Camera camera, BlockPos pos, float opacity) {
        double[] b = BOX_SCRATCH;
        if (!prepareBox(client, camera, pos, opacity, b)) return;
        MatrixStack.Entry entry = matrices.peek();
        int start = WorldRenderUtil.themeColor(0.08F);
        int end = WorldRenderUtil.themeColor(0.92F);
        float alpha = WorldRenderUtil.clamp01(opacity) * 0.10F;
        double x1 = b[0], y1 = b[1], z1 = b[2], x2 = b[3], y2 = b[4], z2 = b[5];
        face(entry, out, x1,y1,z1, x2,y1,z1, x2,y1,z2, x1,y1,z2, start,end,alpha);
        face(entry, out, x1,y2,z1, x1,y2,z2, x2,y2,z2, x2,y2,z1, start,end,alpha);
        face(entry, out, x1,y1,z1, x1,y2,z1, x2,y2,z1, x2,y1,z1, start,end,alpha);
        face(entry, out, x1,y1,z2, x2,y1,z2, x2,y2,z2, x1,y2,z2, start,end,alpha);
        face(entry, out, x1,y1,z1, x1,y1,z2, x1,y2,z2, x1,y2,z1, start,end,alpha);
        face(entry, out, x2,y1,z1, x2,y2,z1, x2,y2,z2, x2,y1,z2, start,end,alpha);
    }

    private static void drawBlockEdges(MinecraftClient client, MatrixStack matrices, VertexConsumer lines,
                                       Camera camera, BlockPos pos, float opacity) {
        double[] b = BOX_SCRATCH;
        if (!prepareBox(client, camera, pos, opacity, b)) return;
        MatrixStack.Entry entry = matrices.peek();
        int start = WorldRenderUtil.themeColor(0.08F);
        int end = WorldRenderUtil.themeColor(0.92F);
        float alpha = WorldRenderUtil.clamp01(opacity);
        double x1 = b[0], y1 = b[1], z1 = b[2], x2 = b[3], y2 = b[4], z2 = b[5];
        drawEdges(entry, lines, x1, y1, z1, x2, y2, z2, start, end, alpha);
        drawEdges(entry, lines, x1, y1, z1, x2, y2, z2, start, end, alpha * 0.14F);
    }

    private static void face(MatrixStack.Entry entry, VertexConsumer out,
                             double x1,double y1,double z1, double x2,double y2,double z2,
                             double x3,double y3,double z3, double x4,double y4,double z4,
                             int start, int end, float alpha) {
        vertex(entry, out, x1,y1,z1, start, alpha);
        vertex(entry, out, x2,y2,z2, mix(start,end,0.33F), alpha);
        vertex(entry, out, x3,y3,z3, mix(start,end,0.66F), alpha);
        vertex(entry, out, x4,y4,z4, end, alpha);
    }

    private static void vertex(MatrixStack.Entry entry, VertexConsumer out,
                               double x, double y, double z, int color, float alpha) {
        float a = ((color >>> 24) & 0xFF) / 255.0F * alpha;
        out.vertex(entry, (float) x, (float) y, (float) z)
                .color(((color >>> 16) & 0xFF) / 255.0F,
                        ((color >>> 8) & 0xFF) / 255.0F,
                        (color & 0xFF) / 255.0F, a);
    }

    private static void drawEdges(MatrixStack.Entry entry, VertexConsumer lines,
                                  double x1,double y1,double z1, double x2,double y2,double z2,
                                  int start, int end, float alpha) {
        setCorner(0,x1,y1,z1); setCorner(1,x2,y1,z1); setCorner(2,x2,y1,z2); setCorner(3,x1,y1,z2);
        setCorner(4,x1,y2,z1); setCorner(5,x2,y2,z1); setCorner(6,x2,y2,z2); setCorner(7,x1,y2,z2);
        for (int i = 0; i < EDGES.length; i++) {
            double[] a = CORNERS[EDGES[i][0]], b = CORNERS[EDGES[i][1]];
            float t = i / (float) (EDGES.length - 1);
            WorldRenderUtil.lineGradient(entry, lines,
                    a[0],a[1],a[2], b[0],b[1],b[2], mix(start,end,t), mix(start,end,Math.min(1.0F,t+0.08F)),
                    alpha * 0.35F, alpha);
        }
    }

    private static void setCorner(int index, double x, double y, double z) {
        double[] corner = CORNERS[index]; corner[0] = x; corner[1] = y; corner[2] = z;
    }

    private static int mix(int from, int to, float t) {
        int r = Math.round(((from >>> 16) & 0xFF) * (1 - t) + ((to >>> 16) & 0xFF) * t);
        int g = Math.round(((from >>> 8) & 0xFF) * (1 - t) + ((to >>> 8) & 0xFF) * t);
        int b = Math.round((from & 0xFF) * (1 - t) + (to & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}