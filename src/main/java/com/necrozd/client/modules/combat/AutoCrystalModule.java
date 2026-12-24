package com.necrozd.client.modules.combat;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.RotationManager;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.EndCrystalItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/** Multiplayer crystal automation with exposure- and armor-aware damage estimates. */
public final class AutoCrystalModule extends Module {
    private final NumberSetting range=add(NumberSetting.ofDouble("range","Range","Дистанция","Crystal scan and placement range.","Радиус поиска и установки кристаллов.",4.0,2.0,6.0,0.1,"m"));
    private final NumberSetting minHealth=add(NumberSetting.ofDouble("min_health","Min Health","Мин. здоровье","Health that must remain after self damage.","Здоровье, которое должно остаться после урона себе.",8.0,1.0,20.0,0.5,""));
    private final NumberSetting maxSelf=add(NumberSetting.ofDouble("max_self_damage","Max Self Damage","Макс. урон себе","Maximum estimated self damage.","Максимальный расчётный урон себе.",6.0,0.5,20.0,0.5,""));
    private final NumberSetting minTarget=add(NumberSetting.ofDouble("min_target_damage","Min Target Damage","Мин. урон цели","Minimum estimated target damage.","Минимальный расчётный урон цели.",4.0,0.5,20.0,0.5,""));
    private final BooleanSetting rotate=add(new BooleanSetting("rotation","Legit Rotation","Легитная ротация","Smoothly rotate toward the selected crystal or placement.","Плавно доворачивать к кристаллу или месту установки.",true));
    private final BlockPos.Mutable cursor=new BlockPos.Mutable();
    private int lastActionTick=Integer.MIN_VALUE;

    public AutoCrystalModule(){super("auto_crystal","AutoCrystal","Авто-кристалл","Places and detonates end crystals with damage and self-preservation checks.","Устанавливает и активирует кристаллы с расчётом урона и защитой от самоубийства.",ModuleCategory.COMBAT,false);}

    @Override public void onTick(MinecraftClient client){
        if(client==null||client.player==null||client.world==null||client.interactionManager==null||client.currentScreen!=null){RotationManager.clearTarget();return;}
        net.minecraft.client.network.ClientPlayerEntity self=client.player;
        int tick=(int)client.world.getTime();
        if(tick==lastActionTick)return;
        double r=range.get();
        Box scan=self.getBoundingBox().expand(r);
        EndCrystalEntity crystalBest=null;
        double crystalScore=minTarget.get();
        for(Entity entity:client.world.getEntities()){
            if(!(entity instanceof EndCrystalEntity crystal)||!crystal.isAlive()||!scan.intersects(crystal.getBoundingBox()))continue;
            Vec3d center=crystal.getPos();
            double selfDamage=estimateDamage(client,self,center);
            if(!safeSelf(self,selfDamage,maxSelf.get(),minHealth.get()))continue;
            double targetDamage=bestTargetDamage(client,self,center);
            if(targetDamage>crystalScore){crystalScore=targetDamage;crystalBest=crystal;}
        }
        if(crystalBest!=null){
            aim(client,crystalBest.getBoundingBox().getCenter());
            client.interactionManager.attackEntity(self,crystalBest);
            lastActionTick=tick;
            return;
        }

        int bestX=0,bestY=0,bestZ=0;
        double bestScore=minTarget.get();
        BlockPos origin=self.getBlockPos();
        int blocks=(int)Math.ceil(r);
        for(int x=-blocks;x<=blocks;x++)for(int y=-2;y<=1;y++)for(int z=-blocks;z<=blocks;z++){
            int bx=origin.getX()+x,by=origin.getY()+y,bz=origin.getZ()+z;
            cursor.set(bx,by,bz);
            BlockState base=client.world.getBlockState(cursor);
            if(!base.isOf(Blocks.OBSIDIAN)&&!base.isOf(Blocks.BEDROCK))continue;
            if(self.squaredDistanceTo(bx+0.5,by+1.0,bz+0.5)>r*r)continue;
            cursor.set(bx,by+1,bz);
            if(!client.world.getBlockState(cursor).isAir())continue;
            cursor.set(bx,by+2,bz);
            if(!client.world.getBlockState(cursor).isAir())continue;
            Box crystalBox=new Box(bx,by+1,bz,bx+1.0,by+3,bz+1.0);
            boolean occupied=false;
            for(Entity entity:client.world.getEntities()){
                if(entity!=self&&entity.isAlive()&&entity.getBoundingBox().intersects(crystalBox)){occupied=true;break;}
            }
            if(occupied)continue;
            Vec3d center=new Vec3d(bx+0.5,by+1.0,bz+0.5);
            double selfDamage=estimateDamage(client,self,center);
            if(!safeSelf(self,selfDamage,maxSelf.get(),minHealth.get()))continue;
            double targetDamage=bestTargetDamage(client,self,center);
            if(targetDamage>bestScore){bestScore=targetDamage;bestX=bx;bestY=by;bestZ=bz;}
        }
        if(bestScore<=minTarget.get()){RotationManager.clearTarget();return;}
        int slot=findCrystalSlot(self);
        if(slot<0){RotationManager.clearTarget();return;}
        int previous=self.getInventory().selectedSlot;
        self.getInventory().selectedSlot=slot;
        BlockPos basePos=new BlockPos(bestX,bestY,bestZ);
        Vec3d hitPos=new Vec3d(bestX+0.5,bestY+1.0,bestZ+0.5);
        aim(client,hitPos);
        client.interactionManager.interactBlock(self,Hand.MAIN_HAND,new BlockHitResult(hitPos,Direction.UP,basePos,false));
        self.swingHand(Hand.MAIN_HAND);
        self.getInventory().selectedSlot=previous;
        lastActionTick=tick;
    }

    private void aim(MinecraftClient client,Vec3d point){
        if(!rotate.get()){RotationManager.clearTarget();return;}
        Vec3d delta=point.subtract(client.player.getEyePos());
        float yaw=(float)(Math.toDegrees(Math.atan2(delta.z,delta.x))-90.0);
        float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,Math.sqrt(delta.x*delta.x+delta.z*delta.z)));
        RotationManager.request(yaw,pitch,18.0F,true,"Smooth",45);
    }
    private static int findCrystalSlot(PlayerEntity player){
        for(int i=0;i<9;i++){ItemStack stack=player.getInventory().getStack(i);if(stack.getItem() instanceof EndCrystalItem)return i;}
        return -1;
    }
    private static boolean safeSelf(PlayerEntity self,double damage,double maximum,double minimumHealth){
        double available=self.getHealth()+self.getAbsorptionAmount();
        return damage<=maximum&&available-damage>=minimumHealth;
    }
    private static double bestTargetDamage(MinecraftClient client,PlayerEntity self,Vec3d center){
        double best=0.0;
        for(Entity entity:client.world.getEntities()){
            if(!(entity instanceof LivingEntity target)||target==self||!target.isAlive()||target.isRemoved())continue;
            if(target.squaredDistanceTo(center)>144.0)continue;
            if(target instanceof PlayerEntity player&&com.necrozd.client.social.SocialManager.isFriend(player.getName().getString()))continue;
            best=Math.max(best,estimateDamage(client,target,center));
        }
        return best;
    }
    private static double estimateDamage(MinecraftClient client,LivingEntity entity,Vec3d center){
        double distance=Math.sqrt(entity.squaredDistanceTo(center));
        if(distance>12.0)return 0.0;
        double impact=(1.0-distance/12.0)*exposure(client,entity,center);
        double damage=(impact*impact+impact)*42.0+1.0;
        double armor=entity.getArmor();
        double toughness=entity.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
        double effective=MathHelper.clamp(armor-damage/(2.0+toughness/4.0),armor*0.2,20.0);
        return damage*(1.0-effective/25.0);
    }
    private static double exposure(MinecraftClient client,Entity entity,Vec3d center){
        Box box=entity.getBoundingBox();
        double dx=box.maxX-box.minX,dy=box.maxY-box.minY,dz=box.maxZ-box.minZ;
        int visible=0,total=0;
        for(int ix=0;ix<3;ix++)for(int iy=0;iy<3;iy++)for(int iz=0;iz<3;iz++){
            Vec3d sample=new Vec3d(box.minX+dx*(ix+0.5)/3.0,box.minY+dy*(iy+0.5)/3.0,box.minZ+dz*(iz+0.5)/3.0);
            RaycastContext ray=new RaycastContext(center,sample,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,entity);
            if(client.world.raycast(ray).getType()==HitResult.Type.MISS)visible++;
            total++;
        }
        return total==0?0.0:visible/(double)total;
    }
    @Override public void onDisable(){RotationManager.clearTarget();lastActionTick=Integer.MIN_VALUE;}
    @Override public void onWorldChange(){RotationManager.clearTarget();lastActionTick=Integer.MIN_VALUE;}
}
