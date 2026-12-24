package com.necrozd.client.mixin;

import com.necrozd.client.modules.movement.JesusModule;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Thin local collision shelf at a liquid surface for the local player only. */
@Mixin(AbstractBlock.AbstractBlockState.class)
public abstract class JesusSurfaceMixin {
    @Inject(method="getCollisionShape",at=@At("RETURN"),cancellable=true)
    private void necrozd$surfaceCollision(BlockView world,BlockPos pos,ShapeContext context,CallbackInfoReturnable<VoxelShape> cir){
        if(!JesusModule.solidSurfaceActive())return;
        MinecraftClient client=MinecraftClient.getInstance();
        if(client==null||client.player==null||client.world==null)return;
        if(!context.isAbove(VoxelShapes.fullCube(),pos,true))return;
        var player=client.player;
        if(player.getX()<pos.getX()-0.3||player.getX()>pos.getX()+1.3||player.getZ()<pos.getZ()-0.3||player.getZ()>pos.getZ()+1.3)return;
        double feet=player.getY();
        if(feet<pos.getY()+0.82||feet>pos.getY()+1.18)return;
        FluidState fluid=((BlockState)(Object)this).getFluidState();
        if(fluid.isIn(FluidTags.WATER)||fluid.isIn(FluidTags.LAVA)){
            cir.setReturnValue(VoxelShapes.cuboid(0.0,0.875,0.0,1.0,1.0,1.0));
        }
    }
}
