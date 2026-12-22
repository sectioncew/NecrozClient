package com.necrozd.client.render;

import com.necrozd.client.core.Registry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

/** Ordered, typed registry for world-render layers. Registration is startup-only. */
public final class RenderLayerRegistry {
    public interface Layer {
        String id();
        void render(WorldRenderContext context);
    }

    private static final Registry<Layer> LAYERS = new Registry<>(Layer::id);

    private RenderLayerRegistry() {
    }

    public static void register(Layer layer) {
        if (!LAYERS.register(layer)) {
            throw new IllegalStateException("Duplicate render layer: " + layer.id());
        }
    }

    public static void renderAll(WorldRenderContext context) {
        if (context == null) return;
        for (Layer layer : LAYERS.values()) layer.render(context);
    }

    public static int size() {
        return LAYERS.size();
    }
}
