package com.necrozd.client.modules.render;
import com.necrozd.client.core.BooleanSetting;import com.necrozd.client.core.NumberSetting;import com.necrozd.client.core.ModuleCategory;import com.necrozd.client.modules.misc.PanicModule;import net.minecraft.client.MinecraftClient;import net.minecraft.client.render.*;import net.minecraft.client.util.math.MatrixStack;import net.minecraft.entity.*;import net.minecraft.entity.projectile.ProjectileEntity;import net.minecraft.entity.projectile.PersistentProjectileEntity;import net.minecraft.entity.projectile.AbstractWindChargeEntity;import net.minecraft.item.BowItem;import net.minecraft.item.CrossbowItem;import net.minecraft.item.Items;import net.minecraft.item.ItemStack;import net.minecraft.enchantment.EnchantmentHelper;import net.minecraft.enchantment.Enchantments;import net.minecraft.enchantment.Enchantment;import net.minecraft.registry.entry.RegistryEntry;import net.minecraft.registry.RegistryKeys;import net.minecraft.util.math.*;
/** Predicts active projectile paths and their first solid-block impact. */
public final class TrajectoriesModule extends com.necrozd.client.core.Module{
 private static volatile boolean active,outline=true;private static volatile float windRadius=3;private static final int STEPS=80;private static final double STEP=.25;private static final BlockPos.Mutable POS=new BlockPos.Mutable();private static final Box ENTITY_CACHE_BOUNDS=new Box(-30000000.0D,-20000000.0D,-30000000.0D,30000000.0D,20000000.0D,30000000.0D);private static final Entity[] ENTITY_CACHE=new Entity[256];private static int entityCount;private static final java.util.function.Consumer<Entity> ENTITY_CACHE_WRITER=entity->{if(entityCount<ENTITY_CACHE.length)ENTITY_CACHE[entityCount++]=entity;};private static volatile RegistryEntry<Enchantment> multishotEntry;private static net.minecraft.world.World registryWorld;
 private final BooleanSetting target=add(new BooleanSetting("target_outline","Target Outline","Обводка цели","Show impact marker.","Показывать маркер попадания.",true));private final NumberSetting radius=add(NumberSetting.ofDouble("wind_radius","Wind Charge Radius","Радиус Wind Charge","Impact radius.","Радиус воздействия.",3,1,8,.5,"m"));
 public TrajectoriesModule(){super("trajectories","Trajectories","Траектории","Predicts active projectile flight paths.","Предсказывает траектории летящих снарядов.",ModuleCategory.RENDER,false);}
 @Override public void onEnable(){sync();}@Override public void onDisable(){active=false;}@Override public void onShutdown(){active=false;}@Override public void onWorldChange(){active=false;registryWorld=null;multishotEntry=null;}@Override public void onTick(MinecraftClient c){sync();if(c==null||c.world==null){clearEntityCache();registryWorld=null;multishotEntry=null;return;}entityCount=0;c.world.getEntityLookup().forEachIntersects(ENTITY_CACHE_BOUNDS,ENTITY_CACHE_WRITER);if(registryWorld!=c.world){registryWorld=c.world;multishotEntry=c.world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getEntry(Enchantments.MULTISHOT.getValue()).orElse(null);}}private void sync(){active=isEnabled()&&!PanicModule.isPanicking();outline=target.get();windRadius=(float)radius.get();}
 public static void render(MatrixStack m,VertexConsumerProvider cp,Camera cam,float tickDelta){if(!active||PanicModule.isPanicking()||!WorldRenderUtil.ready(m,cp,cam))return;MinecraftClient c=MinecraftClient.getInstance();if(c==null||c.world==null||c.player==null)return;Vec3d camera=cam.getPos();VertexConsumer out=cp.getBuffer(RenderLayer.getLines());MatrixStack.Entry e=m.peek();
  for(int projectileIndex=0;projectileIndex<entityCount;projectileIndex++){Entity ent=ENTITY_CACHE[projectileIndex];if(!(ent instanceof ProjectileEntity p)||!p.isAlive())continue;double x=MathHelper.lerp(tickDelta,p.lastRenderX,p.getX()),y=MathHelper.lerp(tickDelta,p.lastRenderY,p.getY()),z=MathHelper.lerp(tickDelta,p.lastRenderZ,p.getZ());Vec3d vel=p.getVelocity();double vx=vel.x,vy=vel.y,vz=vel.z,px=x-camera.x,py=y-camera.y,pz=z-camera.z,ix=x,iy=y,iz=z;boolean hit=false;Entity hitEntity=null;double hitTargetX=0,hitTargetY=0,hitTargetZ=0;double gravity=p instanceof AbstractWindChargeEntity?0.0D:(p instanceof PersistentProjectileEntity?.05D:.03D);
   for(int i=0;i<STEPS;i++){x+=vx*STEP;y+=vy*STEP;z+=vz*STEP;vy-=gravity*STEP;vx*=.999;vz*=.999;double nx=x-camera.x,ny=y-camera.y,nz=z-camera.z;WorldRenderUtil.lineGradient(e,out,px,py,pz,nx,ny,nz,0xFFFFB86B,0xFFCE79FF,.82f,.55f);px=nx;py=ny;pz=nz;POS.set((int)Math.floor(x),(int)Math.floor(y),(int)Math.floor(z));
    for(int targetIndex=0;targetIndex<entityCount;targetIndex++){Entity targetEntity=ENTITY_CACHE[targetIndex];
     if(targetEntity==p||targetEntity==p.getOwner()||!targetEntity.isAlive())continue;
     double targetX=MathHelper.lerp(tickDelta,targetEntity.lastRenderX,targetEntity.getX()),targetY=MathHelper.lerp(tickDelta,targetEntity.lastRenderY,targetEntity.getY()),targetZ=MathHelper.lerp(tickDelta,targetEntity.lastRenderZ,targetEntity.getZ());double dx=targetX-x,dy=targetY+targetEntity.getHeight()*.5D-y,dz=targetZ-z;
     double reach=targetEntity.getWidth()*.5D+.15D;
     if(dx*dx+dz*dz<=reach*reach&&Math.abs(dy)<=targetEntity.getHeight()*.5D+.15D){hit=true;hitEntity=targetEntity;ix=x;iy=y;iz=z;hitTargetX=targetX;hitTargetY=targetY;hitTargetZ=targetZ;break;}
    }
    if(hit)break;
    if(!c.world.getBlockState(POS).getCollisionShape(c.world,POS).isEmpty()){hit=true;ix=x;iy=y;iz=z;break;}}
   if(hit&&outline){double a=ix-camera.x,b=iy-camera.y+.02,d=iz-camera.z;WorldRenderUtil.line(e,out,a-.16,b,d-.16,a+.16,b,d+.16,0xFFFF6B6B,1);WorldRenderUtil.line(e,out,a-.16,b,d+.16,a+.16,b,d-.16,0xFFFF6B6B,1);
    if(hitEntity!=null){double hw=hitEntity.getWidth()*.5D,hx=hitTargetX-camera.x,hy=hitTargetY-camera.y,hz=hitTargetZ-camera.z,hx1=hx-hw,hx2=hx+hw,hy2=hy+hitEntity.getHeight(),hz1=hz-hw,hz2=hz+hw;int tc=0xFFFF5252;
     WorldRenderUtil.line(e,out,hx1,hy,hz1,hx2,hy,hz1,tc,1);WorldRenderUtil.line(e,out,hx2,hy,hz1,hx2,hy,hz2,tc,1);WorldRenderUtil.line(e,out,hx2,hy,hz2,hx1,hy,hz2,tc,1);WorldRenderUtil.line(e,out,hx1,hy,hz2,hx1,hy,hz1,tc,1);
     WorldRenderUtil.line(e,out,hx1,hy2,hz1,hx2,hy2,hz1,tc,1);WorldRenderUtil.line(e,out,hx2,hy2,hz1,hx2,hy2,hz2,tc,1);WorldRenderUtil.line(e,out,hx2,hy2,hz2,hx1,hy2,hz2,tc,1);WorldRenderUtil.line(e,out,hx1,hy2,hz2,hx1,hy2,hz1,tc,1);
     WorldRenderUtil.line(e,out,hx1,hy,hz1,hx1,hy2,hz1,tc,1);WorldRenderUtil.line(e,out,hx2,hy,hz1,hx2,hy2,hz1,tc,1);WorldRenderUtil.line(e,out,hx2,hy,hz2,hx2,hy2,hz2,tc,1);WorldRenderUtil.line(e,out,hx1,hy,hz2,hx1,hy2,hz2,tc,1);
    }if(p instanceof AbstractWindChargeEntity){double r=windRadius;WorldRenderUtil.line(e,out,a-r,b,d-r,a+r,b,d-r,0xFFFF6B6B,.7f);WorldRenderUtil.line(e,out,a+r,b,d-r,a+r,b,d+r,0xFFFF6B6B,.7f);WorldRenderUtil.line(e,out,a+r,b,d+r,a-r,b,d+r,0xFFFF6B6B,.7f);WorldRenderUtil.line(e,out,a-r,b,d+r,a-r,b,d-r,0xFFFF6B6B,.7f);}}}

  if(c.player.isUsingItem()&&c.player.getActiveItem().isOf(Items.BOW)){
   float pull=BowItem.getPullProgress(c.player.getItemUseTime());
   if(pull>0.08F)drawPreview(c,camera,e,out,0.0D,pull*3.0D,0xFF75D6FF,0.05D);
  }
  ItemStack crossbow=c.player.getMainHandStack().isOf(Items.CROSSBOW)?c.player.getMainHandStack():c.player.getOffHandStack();
  if(crossbow.isOf(Items.CROSSBOW)&&CrossbowItem.isCharged(crossbow)){
   int multi=multishotEntry==null?0:EnchantmentHelper.getLevel(multishotEntry,crossbow);
   drawPreview(c,camera,e,out,0.0D,3.15D,0xFF75D6FF,0.05D);
   if(multi>0){drawPreview(c,camera,e,out,-10.0D,3.15D,0xFF75D6FF,0.05D);drawPreview(c,camera,e,out,10.0D,3.15D,0xFF75D6FF,0.05D);}
  }
  ItemStack held=c.player.getMainHandStack().isEmpty()?c.player.getOffHandStack():c.player.getMainHandStack();
  if(c.player.isUsingItem()&&held.isOf(Items.TRIDENT)){
   drawPreview(c,camera,e,out,0.0D,2.5D,0xFF75D6FF,0.05D);
  }else if(held.isOf(Items.ENDER_PEARL)||held.isOf(Items.SNOWBALL)){
   drawPreview(c,camera,e,out,0.0D,1.5D,0xFF75D6FF,0.03D);
  }else if(held.isOf(Items.SPLASH_POTION)||held.isOf(Items.LINGERING_POTION)){
   drawPreview(c,camera,e,out,0.0D,1.5D,0xFF75D6FF,0.05D);
  }
 }

 private static void drawPreview(MinecraftClient c,Vec3d camera,MatrixStack.Entry entry,VertexConsumer out,double yawOffset,double speed,int color,double gravity){
  double yaw=Math.toRadians(c.player.getYaw()+yawOffset),pitch=Math.toRadians(c.player.getPitch()),cp=Math.cos(pitch);
  Vec3d inherited=c.player.getVelocity();double vx=-Math.sin(yaw)*cp*speed+inherited.x,vy=-Math.sin(pitch)*speed+inherited.y,vz=Math.cos(yaw)*cp*speed+inherited.z;
  double x=c.player.getX(),y=c.player.getEyeY()-0.1D,z=c.player.getZ(),px=x-camera.x,py=y-camera.y,pz=z-camera.z;
  for(int i=0;i<STEPS;i++){
   x+=vx*STEP;y+=vy*STEP;z+=vz*STEP;vy-=gravity*STEP;vx*=0.99D;vz*=0.99D;
   double nx=x-camera.x,ny=y-camera.y,nz=z-camera.z;
   WorldRenderUtil.lineGradient(entry,out,px,py,pz,nx,ny,nz,color,0xFFCE79FF,0.8F,0.5F);px=nx;py=ny;pz=nz;
   POS.set((int)Math.floor(x),(int)Math.floor(y),(int)Math.floor(z));
   if(!c.world.getBlockState(POS).getCollisionShape(c.world,POS).isEmpty()){
    double a=x-camera.x,b=y-camera.y+0.02D,d=z-camera.z;
    WorldRenderUtil.line(entry,out,a-0.16D,b,d-0.16D,a+0.16D,b,d+0.16D,0xFFFF6B6B,1.0F);
    WorldRenderUtil.line(entry,out,a-0.16D,b,d+0.16D,a+0.16D,b,d-0.16D,0xFFFF6B6B,1.0F);break;
   }
  }
 }
 private static void clearEntityCache(){for(int i=0;i<entityCount;i++)ENTITY_CACHE[i]=null;entityCount=0;}public static void clearCache(){active=false;clearEntityCache();registryWorld=null;multishotEntry=null;}
}