package com.necrozd.client.core;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

/** Объект, который участвует в клиентском рендере (HUD). */
public interface Renderable {
    void onRender(DrawContext context, RenderTickCounter tickCounter);
}
