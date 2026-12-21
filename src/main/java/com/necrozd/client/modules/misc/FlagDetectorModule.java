package com.necrozd.client.modules.misc;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.Notifications;
import net.minecraft.client.MinecraftClient;

/** Detects server corrections and briefly suppresses aggressive combat/movement ticks. */
public final class FlagDetectorModule extends Module {
    private final BooleanSetting autoPause=add(new BooleanSetting(
            "auto_pause","Auto-Pause","Авто-пауза",
            "Temporarily pauses aggressive combat and movement modules after a server correction.",
            "Временно приостанавливает агрессивные боевые и двигательные модули после коррекции сервера.",true));
    private final NumberSetting pauseMillis=add(NumberSetting.ofInt(
            "pause_time","Pause Time","Время паузы",
            "Pause duration in milliseconds.","Длительность паузы в миллисекундах.",1500,250,10000,"ms"));
    private static volatile long pauseUntil;
    private static volatile long lastCorrection;
    public FlagDetectorModule(){
        super("flag_detector","Flag Detector","Детектор флагов",
                "Detects server position corrections and pauses aggressive modules.",
                "Обнаруживает серверные коррекции и приостанавливает агрессивные модули.",ModuleCategory.MISC,false);
    }
    public static void onServerCorrection(){ report("Server correction detected"); }
    public static void onSlotDesync(){ report("Slot synchronization mismatch"); }
    private static void report(String message){
        long now=System.currentTimeMillis();
        if(now-lastCorrection<250L) return;
        lastCorrection=now;
        Notifications.show("Flag Detector",message,Notifications.Kind.WARN);
        Module module=NecrozDLCClient.MODULES.byId("flag_detector");
        if(module instanceof FlagDetectorModule detector && detector.isEnabled() && detector.autoPause.get())
            pauseUntil=now+detector.pauseMillis.getInt();
    }
    public static boolean shouldPause(String id){
        if(System.currentTimeMillis()>=pauseUntil) return false;
        return switch(id){
            case "neuro_aura","aim_assist","trigger_bot","speed","fly","elytra_boost","air_stuck" -> true;
            default -> false;
        };
    }
    public static void clearPause(){ pauseUntil=0L; }
    @Override public void onDisable(){ clearPause(); }
}
