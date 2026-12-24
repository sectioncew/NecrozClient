package com.necrozd.client.modules.render;
import com.necrozd.client.core.BooleanSetting;import com.necrozd.client.core.NumberSetting;import com.necrozd.client.core.ModuleCategory;import com.necrozd.client.modules.misc.PanicModule;import net.minecraft.block.entity.BlockEntity;import net.minecraft.client.MinecraftClient;import net.minecraft.client.render.*;import net.minecraft.client.util.math.MatrixStack;import net.minecraft.util.math.*;import net.minecraft.world.chunk.*;
/** Loaded-chunk storage scanner using fixed primitive result buffers. */
public final class StorageEspModule extends com.necrozd.client.core.Module{
 private static final int CAP=4096;private static final int[] X=new int[CAP],Y=new int[CAP],Z=new int[CAP];private static final byte[] K=new byte[CAP];private static final Box[] BOUNDS=new Box[CAP];private static final BlockPos.Mutable POS=new BlockPos.Mutable();private static int count,age,listRevision=-1,scanCursor,scanDiameter,scanBaseX,scanBaseZ,scanCenterX,scanCenterY,scanCenterZ,scanCenterChunkX=Integer.MIN_VALUE,scanCenterChunkZ=Integer.MIN_VALUE;private static boolean scanning;private static net.minecraft.world.World scanWorld;private static float scanRange=-1;private static volatile boolean active,antiFake=true,tracers=true;private static volatile float range=48;
 private final NumberSetting r=add(NumberSetting.ofInt("range","Range","Дальность","Scan range.","Дальность сканирования.",48,16,96,"m"));private final BooleanSetting f=add(new BooleanSetting("anti_fake","Anti-Fake Filter","Анти-фейк фильтр","Reject fully enclosed blocks.","Отсеивать замурованные блоки.",true));
 private final BooleanSetting tracerSetting=add(new BooleanSetting("tracers","Tracers","Трейсеры","Draw tracers to found blocks.","Рисовать линии к найденным блокам.",true));
 public StorageEspModule(){super("storage_esp","Storage ESP","Поиск хранилищ","Highlights loaded storage and configured blocks.","Подсвечивает хранилища и выбранные блоки.",ModuleCategory.RENDER,false);}
 @Override public void onEnable(){SearchBlockList.load();sync();age=10;}@Override public void onDisable(){active=false;clearCache();scanWorld=null;}@Override public void onShutdown(){active=false;clearCache();scanWorld=null;}@Override public void onWorldChange(){active=false;clearCache();scanWorld=null;}
 private void sync(){active=isEnabled()&&!PanicModule.isPanicking();range=(float)r.get();antiFake=f.get();tracers=tracerSetting.get();}
 @Override public void onTick(MinecraftClient c){
  sync();
  if(!active||c==null||c.world==null||c.player==null){clearCache();scanWorld=null;return;}
  int revision=SearchBlockList.revision();int playerChunkX=c.player.getBlockX()>>4,playerChunkZ=c.player.getBlockZ()>>4;
  if(scanWorld!=c.world||revision!=listRevision||scanRange!=range||playerChunkX!=scanCenterChunkX||playerChunkZ!=scanCenterChunkZ){scanWorld=c.world;listRevision=revision;scanRange=range;scanCenterChunkX=playerChunkX;scanCenterChunkZ=playerChunkZ;scanning=false;age=10;clearResults();scanCursor=0;}
  if(!scanning){if(++age<10)return;age=0;beginScan(c);}
  int processed=0;
  while(processed<2&&scanCursor<scanDiameter*scanDiameter){
   int cx=scanBaseX+(scanCursor%scanDiameter),cz=scanBaseZ+(scanCursor/scanDiameter);
   scanChunk(c,cx,cz);scanCursor++;processed++;
  }
  if(scanCursor>=scanDiameter*scanDiameter)scanning=false;
 }
 private static void add(BlockPos p,byte k){if(count>=CAP)return;int x=p.getX(),y=p.getY(),z=p.getZ();X[count]=x;Y[count]=y;Z[count]=z;K[count]=k;BOUNDS[count]=new Box(x,y,z,x+1.0D,y+1.0D,z+1.0D);count++;}
 private static void beginScan(MinecraftClient c){
  clearResults();scanCursor=0;int radiusChunks=(int)Math.ceil(range/16.0F);
  scanDiameter=radiusChunks*2+1;scanBaseX=(c.player.getBlockX()>>4)-radiusChunks;
  scanBaseZ=(c.player.getBlockZ()>>4)-radiusChunks;
  scanCenterX=c.player.getBlockX();scanCenterY=c.player.getBlockY();scanCenterZ=c.player.getBlockZ();scanCenterChunkX=scanCenterX>>4;scanCenterChunkZ=scanCenterZ>>4;
  scanning=true;
 }
 private static void scanChunk(MinecraftClient c,int cx,int cz){
  WorldChunk ch=c.world.getChunkManager().getChunk(cx,cz,ChunkStatus.FULL,false);if(ch==null)return;
  double rr=scanRange*scanRange;
  for(BlockEntity be:ch.getBlockEntities().values())if(be.getPos().getSquaredDistance(scanCenterX,scanCenterY,scanCenterZ)<=rr)add(be.getPos(),(byte)0);
  ChunkSection[] ss=ch.getSectionArray();
  for(int si=0;si<ss.length&&count<CAP;si++){
   ChunkSection section=ss[si];if(section==null||section.isEmpty())continue;
   int by=c.world.getBottomY()+(si<<4);
   for(int ly=0;ly<16&&count<CAP;ly++){
    int wy=by+ly;if(Math.abs(wy-scanCenterY)>scanRange)continue;
    for(int z=0;z<16&&count<CAP;z++)for(int x=0;x<16&&count<CAP;x++){
     int wx=(cx<<4)+x,wz=(cz<<4)+z;
     double dx=wx+.5D-(scanCenterX+.5D),dy=wy+.5D-(scanCenterY+.5D),dz=wz+.5D-(scanCenterZ+.5D);
     if(dx*dx+dy*dy+dz*dz>rr)continue;
     if(!SearchBlockList.contains(section.getBlockState(x,ly,z).getBlock()))continue;
     POS.set(wx,wy,wz);if(antiFake&&enclosed(c,POS))continue;add(POS,(byte)1);
    }
   }
  }
 }
 private static boolean enclosed(MinecraftClient c,BlockPos p){return !c.world.getBlockState(p.up()).isAir()&&!c.world.getBlockState(p.down()).isAir()&&!c.world.getBlockState(p.north()).isAir()&&!c.world.getBlockState(p.south()).isAir()&&!c.world.getBlockState(p.east()).isAir()&&!c.world.getBlockState(p.west()).isAir();}
 public static void render(MatrixStack m,VertexConsumerProvider cp,Camera cam){if(!active||PanicModule.isPanicking()||!WorldRenderUtil.ready(m,cp,cam))return;MinecraftClient c=MinecraftClient.getInstance();if(c==null||c.player==null||c.world==null)return;Vec3d v=cam.getPos();VertexConsumer out=cp.getBuffer(RenderLayer.getLines());VertexConsumer fill=cp.getBuffer(RenderLayer.getDebugFilledBox());MatrixStack.Entry e=m.peek();for(int i=0;i<count;i++){if(!WorldRenderUtil.isVisible(BOUNDS[i]))continue;double x=X[i],y=Y[i],z=Z[i],d=c.player.squaredDistanceTo(x+.5,y+.5,z+.5);if(d>range*range)continue;int color=K[i]==0?0xFFFFB45C:0xFFCE79FF;float a=.35f+.65f*(1-(float)Math.min(1,Math.sqrt(d)/range));double x1=x-v.x,y1=y-v.y,z1=z-v.z,x2=x1+1,y2=y1+1,z2=z1+1;
  float fa=K[i]==0?0.10F:0.07F;quad(e,fill,x1,y1,z2,x2,y1,z2,x2,y2,z2,x1,y2,z2,color,fa);
  quad(e,fill,x1,y1,z1,x1,y1,z2,x1,y2,z2,x1,y2,z1,color,fa);
  quad(e,fill,x2,y1,z1,x2,y2,z1,x2,y2,z2,x2,y1,z2,color,fa);
  quad(e,fill,x1,y1,z1,x1,y1,z2,x2,y1,z2,x2,y1,z1,color,fa);
  quad(e,fill,x1,y2,z1,x2,y2,z1,x2,y2,z2,x1,y2,z2,color,fa);
  quad(e,fill,x1,y1,z1,x2,y1,z1,x2,y2,z1,x1,y2,z1,color,fa);
  if(tracers)WorldRenderUtil.lineGradient(e,out,0,0,0,x+0.5-v.x,y+0.5-v.y,z+0.5-v.z,color,color,0.12F,a);
  WorldRenderUtil.line(e,out,x1,y1,z1,x2,y1,z1,color,a);WorldRenderUtil.line(e,out,x2,y1,z1,x2,y1,z2,color,a);WorldRenderUtil.line(e,out,x2,y1,z2,x1,y1,z2,color,a);WorldRenderUtil.line(e,out,x1,y1,z2,x1,y1,z1,color,a);WorldRenderUtil.line(e,out,x1,y2,z1,x2,y2,z1,color,a);WorldRenderUtil.line(e,out,x2,y2,z1,x2,y2,z2,color,a);WorldRenderUtil.line(e,out,x2,y2,z2,x1,y2,z2,color,a);WorldRenderUtil.line(e,out,x1,y2,z2,x1,y2,z1,color,a);WorldRenderUtil.line(e,out,x1,y1,z1,x1,y2,z1,color,a);WorldRenderUtil.line(e,out,x2,y1,z1,x2,y2,z1,color,a);WorldRenderUtil.line(e,out,x2,y1,z2,x2,y2,z2,color,a);WorldRenderUtil.line(e,out,x1,y1,z2,x1,y2,z2,color,a);}}

 /** Packet-triggered invalidation for nearby custom blocks (32 block radius). */
 public static void onBlockUpdate(BlockPos pos,net.minecraft.block.BlockState state){
  if(!active||PanicModule.isPanicking()||pos==null||state==null)return;
  MinecraftClient c=MinecraftClient.getInstance();if(c==null||c.player==null||c.world==null)return;
  double dx=pos.getX()-c.player.getX(),dy=pos.getY()-c.player.getY(),dz=pos.getZ()-c.player.getZ();
  if(dx*dx+dy*dy+dz*dz>1024.0D)return;
  if(SearchBlockList.contains(state.getBlock())){scanning=false;clearResults();age=10;}
 }
 private static void quad(MatrixStack.Entry e,VertexConsumer out,double ax,double ay,double az,double bx,double by,double bz,double cx,double cy,double cz,double dx,double dy,double dz,int color,float alpha){
  float red=((color>>16)&255)/255.0F,green=((color>>8)&255)/255.0F,blue=(color&255)/255.0F;
  out.vertex(e,(float)ax,(float)ay,(float)az).color(red,green,blue,alpha);
  out.vertex(e,(float)bx,(float)by,(float)bz).color(red,green,blue,alpha);
  out.vertex(e,(float)cx,(float)cy,(float)cz).color(red,green,blue,alpha);
  out.vertex(e,(float)dx,(float)dy,(float)dz).color(red,green,blue,alpha);
 }

 private static void clearResults(){for(int i=0;i<count;i++)BOUNDS[i]=null;count=0;}
 public static void clearCache(){clearResults();age=0;listRevision=-1;scanCursor=0;scanDiameter=0;scanning=false;scanRange=-1;scanCenterChunkX=Integer.MIN_VALUE;scanCenterChunkZ=Integer.MIN_VALUE;}
}