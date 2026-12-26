package com.necrozd.client.modules.render;

import com.necrozd.client.modules.misc.PanicModule;
import com.necrozd.client.gui.KawaseBlur;
import com.necrozd.client.core.Module;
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

    /** Existing ESP bloom is scheduled by the post-process coordinator after SSR and motion blur. */
    public static void renderWorldBloom() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null || PanicModule.isPanicking()) return;
        for (Module module : com.necrozd.client.NecrozDLCClient.MODULES.all()) {
            if (!module.isEnabled()) continue;
            String id = module.getId();
            if ("esp".equals(id) || "target_esp".equals(id) || "tracers".equals(id)
                    || "trajectories".equals(id) || "wallhack".equals(id)
                    || "block_overlay".equals(id) || "jump_circles".equals(id)
                    || "particles".equals(id) || "china_hat".equals(id)) {
                KawaseBlur.renderBloom(0.38F);
                return;
            }
        }
    }

    private static void renderWorld(WorldRenderContext ctx) {
        if (ctx == null || ctx.matrixStack() == null || ctx.consumers() == null || ctx.camera() == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null || PanicModule.isPanicking()) return;
        float tickDelta = ctx.tickCounter() == null ? 0.0F : ctx.tickCounter().getTickDelta(false);
        // RenderLayer owns its GL setup/teardown. Avoid mutating global RenderSystem
        // state here: Sodium/Iris may have installed a non-default state for this pass.
        WorldRenderUtil.setFrustum(ctx.frustum());
        try {
            CosmeticsModule.render(ctx.matrixStack(), ctx.consumers(), ctx.camera(), tickDelta);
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
            WorldRenderUtil.clearFrustum();
        }
    }
}
