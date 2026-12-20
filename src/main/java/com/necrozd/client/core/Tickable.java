package com.necrozd.client.core;

import net.minecraft.client.MinecraftClient;

/** Объект, который участвует в клиентском тике. */
public interface Tickable {
    void onTick(MinecraftClient client);
}
