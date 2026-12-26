package com.necrozd.client.mixin;

import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientWorld.Properties.class)
public interface ClientWorldWeatherAccessor {
    @Accessor("raining")
    boolean necrozd$isRaining();

    @Accessor("raining")
    void necrozd$setRaining(boolean raining);
}
