package com.necrozd.client.modules.render;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;

/** Camera-reprojection motion blur with a bounded 32-frame temporal history. */
public final class MotionBlurModule extends Module {
    private static volatile MotionBlurModule instance;
    private final NumberSetting strength=add(NumberSetting.ofDouble(
            "blur_strength","Blur Strength","Сила размытия",
            "Temporal camera blur intensity.","Интенсивность временного размытия камеры.",
            0.32D,0.0D,0.85D,0.01D,"x"));
    public MotionBlurModule(){
        super("motion_blur","Motion Blur","Размытие движения",
                "Camera reprojection blur with temporal discontinuity guards.",
                "Размытие с репроекцией камеры и защитой от временных разрывов.",
                ModuleCategory.RENDER,false);
        instance=this;
    }
    public static boolean isActive(){
        MotionBlurModule module=instance;
        return module!=null&&module.isEnabled()&&module.strength.get()>0.001D;
    }
    public static float strength(){
        MotionBlurModule module=instance;
        return module==null?0.0F:(float)module.strength.get();
    }
    @Override public void onEnable(){com.necrozd.client.gui.MotionBlurRenderer.initialize();}
    @Override public void onDisable(){com.necrozd.client.gui.MotionBlurRenderer.shutdown();}
    @Override public void onWorldChange(){com.necrozd.client.gui.MotionBlurRenderer.resetHistory();}
    @Override public void onShutdown(){
        com.necrozd.client.gui.MotionBlurRenderer.shutdown();
        if(instance==this)instance=null;
    }
}
