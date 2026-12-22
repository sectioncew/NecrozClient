package com.necrozd.client.modules.misc;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Lang;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.util.Notifications;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.option.GraphicsMode;
import net.minecraft.client.option.SimpleOption;

/**
 * Applies safe vanilla option presets. Every changed option is captured first and
 * restored on disable or client shutdown, so options.txt keeps the user's own values.
 */
public final class OptimizationModule extends Module {

    private final ModeSetting mode = add(new ModeSetting("mode", "Mode", "Режим",
            "Auto picks a preset from CPU cores and available memory.",
            "Автоматически выбирает профиль по числу ядер процессора и доступной памяти.",
            0, "Auto", "Performance", "Balanced", "Quality"));

    private final BooleanSetting capFps = add(new BooleanSetting("cap_fps", "Cap FPS", "Ограничивать FPS",
            "Limits FPS to reduce heat/stutter on weak machines.",
            "Ограничивает FPS, чтобы снизить нагрев и рывки на слабых компьютерах.", true));

    private final BooleanSetting restoreOnDisable = add(new BooleanSetting("restore", "Restore on disable",
            "Восстанавливать при выключении",
            "Returns every changed option to its previous value.",
            "Возвращает изменённые параметры к исходным значениям.", true));

    private final BooleanSetting reduceParticles = add(new BooleanSetting("reduce_particles", "Reduce Particles", "Меньше частиц",
            "Sets particles to minimal/decreased in performance presets.",
            "Устанавливает минимальное или сниженное количество частиц в профилях производительности.", true));

    private boolean captured;
    private int origView;
    private int origSimulation;
    private int origMipmap;
    private int origBiome;
    private int origMaxFps;
    private boolean origShadows;
    private boolean origVsync;
    private double origEntityDistance;
    private GraphicsMode origGraphics;
    private CloudRenderMode origClouds;
    private net.minecraft.particle.ParticlesMode origParticles;

    private int lastAppliedPreset = -1;

    public OptimizationModule() {
        super("optimization", "Optimization", "Оптимизация",
                "Applies a safe vanilla preset matched to your hardware.",
                "Применяет безопасный профиль настроек под ваше оборудование.",
                ModuleCategory.MISC, false);
    }

    private static int probePreset() {
        int cores = Runtime.getRuntime().availableProcessors();
        long maxMb = Runtime.getRuntime().maxMemory() / 1048576L;
        if (cores <= 2 || maxMb <= 1024L) return 0;
        if (cores <= 4 || maxMb <= 2560L) return 1;
        return 2;
    }

    private int preset() {
        if (mode.is("Performance")) return 0;
        if (mode.is("Balanced")) return 1;
        if (mode.is("Quality")) return 2;
        return probePreset();
    }

    @Override
    public void onEnable() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.options == null) return;
        capture(client);
        apply(client, preset());
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return;
        if (client == null || client.options == null) return;
        int p = preset();
        if (p != lastAppliedPreset) {
            apply(client, p);
        }
    }

    @Override
    public void onDisable() {
        if (restoreOnDisable.get()) restore();
        lastAppliedPreset = -1;
    }

    @Override
    public void onShutdown() {
        restore();
        lastAppliedPreset = -1;
    }

    private void capture(MinecraftClient client) {
        if (captured) return;
        origView = client.options.getViewDistance().getValue();
        origSimulation = client.options.getSimulationDistance().getValue();
        origMipmap = client.options.getMipmapLevels().getValue();
        origBiome = client.options.getBiomeBlendRadius().getValue();
        origMaxFps = client.options.getMaxFps().getValue();
        origShadows = client.options.getEntityShadows().getValue();
        origVsync = client.options.getEnableVsync().getValue();
        origEntityDistance = client.options.getEntityDistanceScaling().getValue();
        origGraphics = client.options.getGraphicsMode().getValue();
        origClouds = client.options.getCloudRenderMode().getValue();
        origParticles = client.options.getParticles().getValue();
        captured = true;
    }

    private void apply(MinecraftClient client, int preset) {
        int[] view = {6, 8, 12};
        int[] simulation = {5, 8, 10};
        int[] mipmap = {0, 2, 4};
        int[] biome = {0, 2, 5};
        int[] fps = {60, 120, 260};
        boolean[] shadows = {false, true, true};
        double[] entityDistance = {0.5D, 0.85D, 1.0D};
        GraphicsMode[] graphics = {GraphicsMode.FAST, GraphicsMode.FANCY, GraphicsMode.FANCY};
        CloudRenderMode[] clouds = {CloudRenderMode.OFF, CloudRenderMode.FAST, CloudRenderMode.FANCY};
        net.minecraft.particle.ParticlesMode[] particles = {
                net.minecraft.particle.ParticlesMode.MINIMAL,
                net.minecraft.particle.ParticlesMode.DECREASED,
                net.minecraft.particle.ParticlesMode.ALL
        };

        set(client.options.getViewDistance(), view[preset]);
        set(client.options.getSimulationDistance(), simulation[preset]);
        set(client.options.getMipmapLevels(), mipmap[preset]);
        set(client.options.getBiomeBlendRadius(), biome[preset]);
        if (capFps.get() || preset == 0) set(client.options.getMaxFps(), fps[preset]);
        set(client.options.getEntityShadows(), shadows[preset]);
        set(client.options.getEntityDistanceScaling(), entityDistance[preset]);
        set(client.options.getGraphicsMode(), graphics[preset]);
        set(client.options.getCloudRenderMode(), clouds[preset]);
        if (reduceParticles.get()) set(client.options.getParticles(), particles[preset]);
        if (preset == 0) set(client.options.getEnableVsync(), false);

        lastAppliedPreset = preset;
        String[] names = {"Performance", "Balanced", "Quality"};
        int cores = Runtime.getRuntime().availableProcessors();
        long maxMb = Runtime.getRuntime().maxMemory() / 1048576L;
        Notifications.ok(Lang.get("Optimization: ", "Оптимизация: ") + names[preset]
                + " (" + cores + " cores, " + maxMb + " MB)");
    }

    private void restore() {
        if (!captured) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.options != null) {
            set(client.options.getViewDistance(), origView);
            set(client.options.getSimulationDistance(), origSimulation);
            set(client.options.getMipmapLevels(), origMipmap);
            set(client.options.getBiomeBlendRadius(), origBiome);
            set(client.options.getMaxFps(), origMaxFps);
            set(client.options.getEntityShadows(), origShadows);
            set(client.options.getEnableVsync(), origVsync);
            set(client.options.getEntityDistanceScaling(), origEntityDistance);
            set(client.options.getGraphicsMode(), origGraphics);
            set(client.options.getCloudRenderMode(), origClouds);
            set(client.options.getParticles(), origParticles);
        }
        captured = false;
    }

    private static <T> void set(SimpleOption<T> option, T value) {
        try { option.setValue(value); } catch (Exception ignored) { }
    }

    @Override
    public String getDisplayInfo() {
        return switch (preset()) {
            case 0 -> "Performance";
            case 1 -> "Balanced";
            default -> "Quality";
        };
    }
}
