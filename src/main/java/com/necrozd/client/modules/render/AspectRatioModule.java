package com.necrozd.client.modules.render;

import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;

/** Projection-only aspect ratio override. Never resizes the native window. */
public final class AspectRatioModule extends Module {
    private static volatile float projectionScale=1.0F;
    private final ModeSetting preset=add(new ModeSetting("preset","Preset","Профиль","Screen aspect preset.","Профиль соотношения сторон.",0,"4:3","5:4","Custom"));
    private final NumberSetting custom=add(NumberSetting.ofDouble("custom_ratio","Custom Ratio","Свои пропорции","Custom width divided by height.","Ширина, делённая на высоту.",1.5,1.0,2.5,0.01,""));
    public AspectRatioModule(){super("aspect_ratio","AspectRatio","Соотношение сторон","Adjusts the rendered projection aspect ratio.","Настраивает соотношение сторон проекции.",ModuleCategory.RENDER,false);}
    @Override public void onEnable(){sync();}
    @Override public void onTick(net.minecraft.client.MinecraftClient client){sync();}
    private void sync(){float ratio=preset.is("4:3")?4.0F/3.0F:preset.is("5:4")?5.0F/4.0F:(float)custom.get();projectionScale=Math.max(0.5F,Math.min(2.5F,ratio/(16.0F/9.0F)));}
    public static float projectionScale(){return projectionScale;}
    @Override public void onDisable(){projectionScale=1.0F;}
    @Override public void onWorldChange(){/* Projection state is independent of world lifetime. */}
}
