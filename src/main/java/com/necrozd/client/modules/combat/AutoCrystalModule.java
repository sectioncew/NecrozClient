package com.necrozd.client.modules.combat;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.RotationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Conservative crystal finisher: only attacks existing crystals when predicted damage is safe. */
public final class AutoCrystalModule extends Module {
    private final NumberSetting range=add(NumberSetting.ofDouble("range","Range","Дистанция","Crystal scan range.","Радиус поиска кристаллов.",4.0,2.0,6.0,0.1,"m"));
    private final NumberSetting minHealth=add(NumberSetting.ofDouble("min_health","Min Health","Мин. здоровье","Health that must remain after self damage.","Здоровье, которое должно остаться после урона себе.",8.0,1.0,20.0,0.5,""));
    private final NumberSetting maxSelf=add(NumberSetting.ofDouble("max_self_damage","Max Self Damage","Макс. урон себе","Maximum estimated self damage.","Максимальный расчётный урон себе.",6.0,0.5,20.0,0.5,""));
    private final NumberSetting minTarget=add(NumberSetting.ofDouble("min_target_damage","Min Target Damage","Мин. урон цели","Minimum estimated target damage.","Минимальный расчётный урон цели.",4.0,0.5,20.0,0.5,""));
    private final BooleanSetting rotate=add(new BooleanSetting("rotation","Legit Rotation","Легитная ротация","Smoothly rotate toward the selected crystal.","Плавно доворачивать к выбранному кристаллу.",true));
    public AutoCrystalModule(){super("auto_crystal","AutoCrystal","Авто-кристалл","Safely detonates nearby end crystals.","Безопасно активирует ближайшие кристаллы.",ModuleCategory.COMBAT,false);}
    @Override public void onTick(MinecraftClient client){
        if(client==null||client.player==null||client.world==null||client.interactionManager==null||client.currentScreen!=null){RotationManager.clearTarget();return;}
        PlayerEntity self=client.player; double r=range.get(); Box scan=self.getBoundingBox().expand(r);
        EndCrystalEntity best=null; double bestDamage=0;
        for(var entity:client.world.getEntities()){
            if(!(entity instanceof EndCrystalEntity crystal)||!crystal.isAlive()||!scan.intersects(crystal.getBoundingBox()))continue;
            double selfDamage=estimateDamage(self,crystal.getPos());
            if(self.getHealth()-selfDamage<minHealth.get()||selfDamage>maxSelf.get())continue;
            double targetDamage=0;
            for(var candidate:client.world.getEntities()){
                if(!(candidate instanceof LivingEntity target)||target==self||!target.isAlive()||target.isRemoved())continue;
                if(target.squaredDistanceTo(crystal)>144.0)continue;
                if(target instanceof PlayerEntity player&&com.necrozd.client.social.SocialManager.isFriend(player.getName().getString()))continue;
                targetDamage=Math.max(targetDamage,estimateDamage(target,crystal.getPos()));
            }
            if(targetDamage>=minTarget.get()&&targetDamage>bestDamage){best=crystal;bestDamage=targetDamage;}
        }
        if(best==null){RotationManager.clearTarget();return;}
        if(rotate.get()){
            Vec3d aim=best.getBoundingBox().getCenter().subtract(self.getEyePos());
            float yaw=(float)(Math.toDegrees(Math.atan2(aim.z,aim.x))-90.0);
            float pitch=(float)-Math.toDegrees(Math.atan2(aim.y,Math.sqrt(aim.x*aim.x+aim.z*aim.z)));
            RotationManager.request(yaw,pitch,18.0F,true,"Smooth",45);
        } else RotationManager.clearTarget();
        client.interactionManager.attackEntity(self,best);
    }
    private static double estimateDamage(LivingEntity entity,Vec3d center){
        double distance=Math.sqrt(entity.squaredDistanceTo(center));
        double impact=MathHelper.clamp(1.0-distance/12.0,0.0,1.0);
        // Full exposure intentionally overestimates self damage for conservative safety.
        return (impact*impact+impact)*42.0+1.0;
    }
    @Override public void onDisable(){RotationManager.clearTarget();}
    @Override public void onWorldChange(){RotationManager.clearTarget();}
}
