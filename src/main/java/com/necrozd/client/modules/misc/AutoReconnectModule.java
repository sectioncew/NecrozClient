package com.necrozd.client.modules.misc;
import com.necrozd.client.NecrozDLCClient;import com.necrozd.client.core.*;import net.minecraft.client.MinecraftClient;
/** Countdown state for the DisconnectedScreen mixin. */
public final class AutoReconnectModule extends Module{
 private static volatile int seconds=5;private static volatile boolean running;private static volatile long at;private final NumberSetting delay=add(NumberSetting.ofInt("delay","Delay","Задержка","Reconnect delay.","Задержка переподключения.",5,1,30,"s"));
 public AutoReconnectModule(){super("auto_reconnect","Auto Reconnect","Автопереподключение","Reconnect after temporary disconnect.","Переподключаться после временного разрыва.",ModuleCategory.MISC,false);}
 @Override public void onEnable(){seconds=delay.getInt();}@Override public void onDisable(){cancel();}@Override public void onShutdown(){cancel();}@Override public void onTick(MinecraftClient c){seconds=delay.getInt();}
 public static boolean enabled(){Module m=NecrozDLCClient.MODULES.byId("auto_reconnect");return m!=null&&m.isEnabled()&&!PanicModule.isPanicking();}
 public static synchronized void begin(){if(enabled()){running=true;at=System.currentTimeMillis()+seconds*1000L;}}public static synchronized void cancel(){running=false;at=0;}
 public static boolean running(){return running&&enabled();}public static long remaining(){return Math.max(0,at-System.currentTimeMillis());}public static boolean expired(){return running()&&remaining()==0;}
}