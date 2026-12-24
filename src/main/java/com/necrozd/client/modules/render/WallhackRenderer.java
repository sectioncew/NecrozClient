package com.necrozd.client.modules.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Wallhack renderer: рисует модели живых сущностей сквозь стены.
 * Depth-test отключается на время рендера, затем возвращается.
 */
public final class WallhackRenderer {

    private WallhackRenderer() {
    }

    public static void invalidateCache() {
        // No cache currently.
    }

    public static void release() {
        // Nothing to release.
    }

    public static void render(MinecraftClient client,
                              MatrixStack matrices,
                              Camera camera,
                              float tickDelta,
                              WallhackModule module) {
        if (client.world == null || client.player == null) return;
        if (!module.isEnabled()) return;

        EntityRenderDispatcher dispatcher = client.getEntityRenderDispatcher();
        VertexConsumerProvider.Immediate consumers = client.getBufferBuilders().getEntityVertexConsumers();
        Vec3d camPos = camera.getPos();
        double maxDistance = module.maxDistance();
        double maxDistanceSquared = maxDistance * maxDistance;

        RenderSystem.disableDepthTest();
        try {
            for (Entity entity : client.world.getEntities()) {
                if (!(entity instanceof LivingEntity living)) continue;
                if (entity == client.player) continue;
                if (!entity.isAlive()) continue;
                if (!WorldRenderUtil.isVisible(entity.getBoundingBox())) continue;

                double distSq = entity.squaredDistanceTo(client.player);
                if (distSq > maxDistanceSquared) continue;

                if (entity instanceof PlayerEntity) {
                    if (!module.wantPlayers()) continue;
                } else if (entity instanceof HostileEntity) {
                    if (!module.wantMonsters()) continue;
                } else if (entity instanceof PassiveEntity) {
                    if (!module.wantAnimals()) continue;
                } else {
                    continue;
                }

                double x = entity.getX() - camPos.x;
                double y = entity.getY() - camPos.y;
                double z = entity.getZ() - camPos.z;

                matrices.push();
                matrices.translate(x, y, z);

                dispatcher.render(
                        entity,
                        0.0, 0.0, 0.0,
                        entity.getYaw(),
                        matrices,
                        consumers,
                        0xF000F0
                );

                matrices.pop();
            }
        } finally {
            RenderSystem.enableDepthTest();
        }
    }
}