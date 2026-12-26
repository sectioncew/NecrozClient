package com.necrozd.client.modules.render;

import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.fabricmc.loader.api.FabricLoader;
import org.joml.Vector4f;

/** Tick-interpolated atmospheric palettes. Render hooks only read cached primitives. */
public final class AtmosphereModule extends Module {
    private static final boolean IRIS_PRESENT = FabricLoader.getInstance().isModLoaded("iris");
    private static final String[] PRESETS = {"Рассвет","День","Закат","Ночь","Пыль","Снег","Пепел","Сакура","Хэллоуин","Осень","Аквамир","Новогодняя"};
    private static final float[][] FOG = {
        {0.83F,0.65F,0.52F},{0.72F,0.82F,0.94F},{0.78F,0.37F,0.23F},{0.035F,0.045F,0.085F},
        {0.48F,0.39F,0.29F},{0.68F,0.78F,0.91F},{0.30F,0.32F,0.34F},{0.91F,0.68F,0.77F},
        {0.37F,0.16F,0.11F},{0.67F,0.35F,0.17F},{0.12F,0.53F,0.56F},{0.38F,0.61F,0.78F}
    };
    private static final float[][] ZENITH = {
        {0.20F,0.25F,0.48F},{0.18F,0.42F,0.78F},{0.24F,0.15F,0.39F},{0.008F,0.012F,0.045F},
        {0.35F,0.30F,0.24F},{0.48F,0.65F,0.82F},{0.16F,0.18F,0.21F},{0.35F,0.25F,0.48F},
        {0.12F,0.045F,0.09F},{0.19F,0.24F,0.32F},{0.025F,0.20F,0.29F},{0.10F,0.24F,0.48F}
    };
    private static final float[][] SUN = {
        {1.0F,0.61F,0.34F},{1.0F,0.94F,0.78F},{1.0F,0.39F,0.16F},{0.35F,0.43F,0.72F},
        {0.86F,0.65F,0.38F},{0.82F,0.91F,1.0F},{0.56F,0.58F,0.61F},{1.0F,0.66F,0.81F},
        {1.0F,0.27F,0.06F},{0.96F,0.55F,0.22F},{0.25F,0.92F,0.85F},{0.70F,0.88F,1.0F}
    };
    private static final float[][] LMS = new float[12][3];
    private static final float[][] SUN_LMS = new float[12][3];
    private static final float[][] ZENITH_LMS = new float[12][3];
    private static final float[] CURRENT = new float[3];
    private static final float[] TARGET = new float[3];
    private static final float[] SUN_CURRENT = new float[3];
    private static final float[] ZENITH_CURRENT = new float[3];
    private static volatile boolean active;
    private static volatile float intensity = 0.72F;
    private static volatile float fogR, fogG, fogB, sunR, sunG, sunB, zenithR, zenithG, zenithB;
    private static volatile int selected;
    private static volatile float sunDirX, sunDirY = 1.0F, sunDirZ;
    private static volatile float lightR = 1.0F, lightG = 1.0F, lightB = 1.0F;

    private final ModeSetting preset = add(new ModeSetting("preset","Atmosphere","Атмосфера",
            "Twelve atmospheric palettes.","Двенадцать палитр атмосферы.",0,PRESETS));
    private final NumberSetting strength = add(NumberSetting.ofDouble("intensity","Intensity","Интенсивность",
            "Atmosphere blend strength.","Сила смешивания атмосферы.",0.72D,0.0D,1.0D,0.02D,"x"));

    static {
        for (int i=0;i<12;i++) { toLms(FOG[i],LMS[i]); toLms(SUN[i],SUN_LMS[i]); toLms(ZENITH[i],ZENITH_LMS[i]); }
        copy(LMS[0],CURRENT); copy(SUN_LMS[0],SUN_CURRENT); copy(ZENITH_LMS[0],ZENITH_CURRENT);
        updateRgb();
    }

    public AtmosphereModule() {
        super("atmosphere","Atmosphere","Атмосфера","LMS blended world atmosphere presets.",
                "Палитры мира со смешиванием в LMS.",ModuleCategory.RENDER,false);
    }

    @Override public void onEnable() { active=true; selected=preset.getIndex(); }
    @Override public void onDisable() { active=false; intensity=0.0F; }
    @Override public void onWorldChange() { resetPalette(); }
    @Override public void onShutdown() { resetPalette(); }

    @Override public void onTick(MinecraftClient client) {
        if (!isEnabled() || client==null || client.world==null || client.player==null) { active=false; return; }
        active=true;
        selected=Math.max(0,Math.min(11,preset.getIndex()));
        intensity=(float)strength.get();
        float sunAngle = client.world.getSkyAngle(1.0F) * 6.28318530718F;
        sunDirX = (float)Math.sin(sunAngle);
        sunDirY = (float)-Math.cos(sunAngle);
        sunDirZ = 0.0F;
        blend(CURRENT,LMS[selected],0.14F);
        blend(SUN_CURRENT,SUN_LMS[selected],0.14F);
        blend(ZENITH_CURRENT,ZENITH_LMS[selected],0.14F);
        updateRgb();
        lightR = fogR * 0.32F + sunR * 0.68F;
        lightG = fogG * 0.32F + sunG * 0.68F;
        lightB = fogB * 0.32F + sunB * 0.68F;
    }

    public static boolean irisPresent() { return IRIS_PRESENT; }
    public static boolean isActive() { return active && intensity > 0.001F; }
    public static float intensity() { return intensity; }
    public static float sunDirX() { return sunDirX; }
    public static float sunDirY() { return sunDirY; }
    public static float sunDirZ() { return sunDirZ; }
    public static float lightTintRed() { return lightR; }
    public static float lightTintGreen() { return lightG; }
    public static float lightTintBlue() { return lightB; }
    public static boolean hasSeasonalEmission() {
        int p = selected;
        return active && (p == 7 || p == 8 || p == 9 || p == 11);
    }
    public static int seasonalParticleColor() {
        return switch (selected) {
            case 7 -> 0xDFFF9FCB;
            case 8 -> 0xFFFF7138;
            case 9 -> 0xDFFF9A38;
            case 11 -> 0xDFF0FAFF;
            default -> 0;
        };
    }

    public static void modifyFogColor(Vector4f color) {
        if (!active || color==null || intensity<=0.001F) return;
        float a=intensity;
        color.set(color.x+(fogR-color.x)*a,color.y+(fogG-color.y)*a,color.z+(fogB-color.z)*a,color.w);
    }
    public static int selectedPreset() { return selected; }
    public static float fogRed() { return fogR; }
    public static float fogGreen() { return fogG; }
    public static float fogBlue() { return fogB; }
    public static float sunRed() { return sunR; }
    public static float sunGreen() { return sunG; }
    public static float sunBlue() { return sunB; }
    public static float zenithRed() { return zenithR; }
    public static float zenithGreen() { return zenithG; }
    public static float zenithBlue() { return zenithB; }
    public static int tintParticle(int argb) {
        if (!active || selected<7 || selected==10) return argb;
        int r=(argb>>>16)&255, g=(argb>>>8)&255, b=argb&255;
        return (argb&0xFF000000)|((int)(r*0.55F+sunR*114.75F)<<16)
                |((int)(g*0.55F+sunG*114.75F)<<8)|(int)(b*0.55F+sunB*114.75F);
    }
    private static void resetPalette() {
        active=false; intensity=0.0F; selected=0;
        sunDirX=0.0F; sunDirY=1.0F; sunDirZ=0.0F;
        lightR=lightG=lightB=1.0F;
        copy(LMS[0],CURRENT); copy(SUN_LMS[0],SUN_CURRENT); copy(ZENITH_LMS[0],ZENITH_CURRENT); updateRgb();
    }
    private static void blend(float[] from,float[] to,float amount) { for(int i=0;i<3;i++) from[i]+=(to[i]-from[i])*amount; }
    private static void copy(float[] from,float[] to) { for(int i=0;i<3;i++) to[i]=from[i]; }
    private static void updateRgb() {
        fromLms(CURRENT,TARGET); fogR=TARGET[0]; fogG=TARGET[1]; fogB=TARGET[2];
        fromLms(SUN_CURRENT,TARGET); sunR=TARGET[0]; sunG=TARGET[1]; sunB=TARGET[2];
        fromLms(ZENITH_CURRENT,TARGET); zenithR=TARGET[0]; zenithG=TARGET[1]; zenithB=TARGET[2];
    }
    private static void toLms(float[] rgb,float[] out) {
        double r=rgb[0],g=rgb[1],b=rgb[2];
        double l=Math.cbrt(0.4122214708*r+0.5363325363*g+0.0514459929*b);
        double m=Math.cbrt(0.2119034982*r+0.6806995451*g+0.1073969566*b);
        double s=Math.cbrt(0.0883024619*r+0.2817188376*g+0.6299787005*b);
        out[0]=(float)(0.2104542553*l+0.7936177850*m-0.0040720468*s);
        out[1]=(float)(1.9779984951*l-2.4285922050*m+0.4505937099*s);
        out[2]=(float)(0.0259040371*l+0.7827717662*m-0.8086757660*s);
    }
    private static void fromLms(float[] in,float[] out) {
        double l=in[0]+0.3963377774*in[1]+0.2158037573*in[2];
        double m=in[0]-0.1055613458*in[1]-0.0638541728*in[2];
        double s=in[0]-0.0894841775*in[1]-1.2914855480*in[2];
        l=l*l*l; m=m*m*m; s=s*s*s;
        out[0]=clamp((float)(4.0767416621*l-3.3077115913*m+0.2309699292*s));
        out[1]=clamp((float)(-1.2684380046*l+2.6097574011*m-0.3413193965*s));
        out[2]=clamp((float)(-0.0041960863*l-0.7034186147*m+1.7076147010*s));
    }
    private static float clamp(float v) { return Math.max(0.0F,Math.min(1.0F,v)); }
}
