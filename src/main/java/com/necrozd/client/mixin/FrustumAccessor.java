package com.necrozd.client.mixin;

import net.minecraft.client.render.Frustum;
import org.joml.FrustumIntersection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Allocation-free access to the frustum's immutable plane intersection helper. */
@Mixin(Frustum.class)
public interface FrustumAccessor {
    @Accessor("frustumIntersection")
    FrustumIntersection necrozd$getFrustumIntersection();
}
