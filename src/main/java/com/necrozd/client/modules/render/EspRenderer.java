package com.necrozd.client.modules.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.necrozd.client.modules.misc.PanicModule;
import com.necrozd.client.render.RenderLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;

/** Registers the world renderer callback and its typed render layer. */
public final class EspRenderer {
    private static final String WORLD_LAYER_ID = "necrozd:world_visuals";

    private EspRenderer() {
    }

    public static void registerLayers() {
        RenderLayerRegistry.register(new RenderLayerRegistry.Layer() {
            @Override public String id() { return WORLD_LAYER_ID; }
            @Override public void render(WorldRenderContext context) { renderWorld(context); }
        });
    }

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(RenderLayerRegistry::renderAll);
    }

    private static void renderWorld(WorldRenderContext ctx) {
        if (ctx == null || ctx.matrixStack() == null || ctx.consumers() == null || ctx.camera() == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null || PanicModule.isPanicking()) return;
        float tickDelta = ctx.tickCounter() == null ? 0.0F : ctx.tickCounter().getTickDelta(false);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.lineWidth(EspModule.enabled ? EspModule.lineWidth : 1.0F);
        try {
            EspModule.render(ctx.matrixStack(), ctx.consumers(), ctx.camera(), tickDelta);
            TargetEspModule.render(ctx.matrixStack(), ctx.consumers(), ctx.camera(), tickDelta);
            TracersModule.render(ctx.matrixStack(), ctx.consumers(), ctx.camera(), tickDelta);
            TrailsModule.render(ctx.matrixStack(), ctx.consumers(), ctx.camera(), tickDelta);
            JumpCirclesModule.render(ctx.matrixStack(), ctx.consumers(), ctx.camera(), tickDelta);
            ChinaHatModule.render(ctx.matrixStack(), ctx.consumers(), ctx.camera(), tickDelta);
            ParticlesModule.render(ctx.matrixStack(), ctx.consumers(), ctx.camera(), tickDelta);
            WallhackModule.render(client, ctx.matrixStack(), ctx.camera(), tickDelta);
            BlockOverlayModule.render(ctx.matrixStack(), ctx.consumers(), ctx.camera());
            StorageEspModule.render(ctx.matrixStack(), ctx.consumers(), ctx.camera());
            TrajectoriesModule.render(ctx.matrixStack(), ctx.consumers(), ctx.camera(), tickDelta);
            if (ctx.consumers() instanceof VertexConsumerProvider.Immediate immediate) {
                immediate.draw(RenderLayer.getDebugFilledBox());
                immediate.draw(RenderLayer.getLines());
            }
        } finally {
            RenderSystem.lineWidth(1.0F);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
        }
    }
}
