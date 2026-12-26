package com.necrozd.client.gui;
import net.minecraft.registry.RegistryKey;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;

/** Fixed 32-slot temporal camera history. All mutable math objects are preallocated. */
public final class MotionHistory {
    public static final int CAPACITY=32;
    private static final long TARGET_INTERVAL_NANOS=16_600_000L, RESET_GAP_NANOS=250_000_000L;
    private static final double TELEPORT_DISTANCE_SQUARED=4096.0D;
    private static final Matrix4f[] VIEW_PROJECTIONS=new Matrix4f[CAPACITY];
    private static final Quaternionf[] ROTATIONS=new Quaternionf[CAPACITY];
    private static final Vector3d[] POSITIONS=new Vector3d[CAPACITY];
    private static final long[] TIMESTAMPS=new long[CAPACITY];
    private static int head=-1,count,width,height;
    private static long lastCaptureNanos;
    private static RegistryKey<World> dimension;
    static {
        for(int i=0;i<CAPACITY;i++){
            VIEW_PROJECTIONS[i]=new Matrix4f();
            ROTATIONS[i]=new Quaternionf();
            POSITIONS[i]=new Vector3d();
        }
    }
    private MotionHistory(){}
    public static boolean prepare(long now,Vector3d position,RegistryKey<World> worldKey,int framebufferWidth,int framebufferHeight){
        if(count==0)return true;
        if(now<=lastCaptureNanos||now-lastCaptureNanos>RESET_GAP_NANOS
                ||framebufferWidth!=width||framebufferHeight!=height||dimension==null||!dimension.equals(worldKey)){
            reset();return true;
        }
        Vector3d previous=POSITIONS[head];
        double dx=position.x-previous.x,dy=position.y-previous.y,dz=position.z-previous.z;
        if(dx*dx+dy*dy+dz*dz>TELEPORT_DISTANCE_SQUARED){reset();return true;}
        return now-lastCaptureNanos>=TARGET_INTERVAL_NANOS;
    }
    public static boolean hasHistory(){return count>0;}
    public static void copyPrevious(Matrix4f destination){if(count>0)destination.set(VIEW_PROJECTIONS[head]);}
    public static void capture(Matrix4f viewProjection,Quaternionf rotation,Vector3d position,long now,
                               int framebufferWidth,int framebufferHeight,RegistryKey<World> worldKey){
        head=(head+1)&(CAPACITY-1);
        VIEW_PROJECTIONS[head].set(viewProjection);
        ROTATIONS[head].set(rotation);
        POSITIONS[head].set(position);
        TIMESTAMPS[head]=now;
        if(count<CAPACITY)count++;
        lastCaptureNanos=now;width=framebufferWidth;height=framebufferHeight;dimension=worldKey;
    }
    public static long timestamp(int index){return index>=0&&index<CAPACITY?TIMESTAMPS[index]:0L;}
    public static int size(){return count;}
    public static void reset(){head=-1;count=0;width=height=0;lastCaptureNanos=0L;dimension=null;}
}
