package com.necrozd.client.modules.render;

import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.mixin.ClientWorldPropertiesAccessor;
import com.necrozd.client.mixin.ClientWorldWeatherAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;

/** Client-only time and weather overrides with exact per-world restoration. */
public final class AmbienceModule extends Module {
    private static final String[] TIMES = {"Ваниль","Рассвет","День","Закат","Ночь"};
    private static final String[] WEATHER = {"Ваниль","Ясно","Дождь","Гроза"};
    private final ModeSetting timeMode = add(new ModeSetting("time_mode","Time","Время",
            "Client-side time-of-day override.","Клиентское изменение времени суток.",0,TIMES));
    private final ModeSetting weatherMode = add(new ModeSetting("weather_mode","Weather","Погода",
            "Client-side weather override.","Клиентское изменение погоды.",0,WEATHER));

    private ClientWorld trackedWorld;
    private long originalTime;
    private long originalTimeOfDay;
    private float originalRain;
    private float originalThunder;
    private boolean originalRaining;
    private boolean captured;

    public AmbienceModule() {
        super("ambience","Ambience","Окружение",
                "Client-side time, weather and ambient lighting overrides.",
                "Клиентские настройки времени, погоды и освещения.",ModuleCategory.RENDER,false);
    }

    @Override public void onEnable() { capture(MinecraftClient.getInstance()); }

    @Override public void onTick(MinecraftClient client) {
        if (client == null || client.world == null || client.player == null) return;
        if (!captured || trackedWorld != client.world) capture(client);
        if (!captured) return;
        ClientWorld world = client.world;
        ClientWorld.Properties properties = ((ClientWorldPropertiesAccessor)(Object)world).necrozd$getProperties();

        long targetTime = switch (timeMode.getIndex()) {
            case 1 -> 23000L;
            case 2 -> 6000L;
            case 3 -> 12000L;
            case 4 -> 18000L;
            default -> originalTimeOfDay;
        };
        if (timeMode.getIndex() != 0) {
            properties.setTime(world.getTime());
            properties.setTimeOfDay(targetTime);
        }

        int weather = weatherMode.getIndex();
        if (weather != 0) {
            boolean raining = weather >= 2;
            ((ClientWorldWeatherAccessor)(Object)properties).necrozd$setRaining(raining);
            world.setRainGradient(raining ? 1.0F : 0.0F);
            world.setThunderGradient(weather == 3 ? 1.0F : 0.0F);
        }
    }

    @Override public void onDisable() { restore(); }
    @Override public void onShutdown() { restore(); }

    @Override public void onWorldChange() {
        captured = false;
        trackedWorld = null;
    }

    private void capture(MinecraftClient client) {
        if (client == null || client.world == null) return;
        ClientWorld world = client.world;
        ClientWorld.Properties properties = ((ClientWorldPropertiesAccessor)(Object)world).necrozd$getProperties();
        trackedWorld = world;
        originalTime = world.getTime();
        originalTimeOfDay = world.getTimeOfDay();
        originalRain = world.getRainGradient(1.0F);
        originalThunder = world.getThunderGradient(1.0F);
        originalRaining = ((ClientWorldWeatherAccessor)(Object)properties).necrozd$isRaining();
        captured = true;
    }

    private void restore() {
        if (!captured) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.world == trackedWorld) {
            ClientWorld world = trackedWorld;
            ClientWorld.Properties properties = ((ClientWorldPropertiesAccessor)(Object)world).necrozd$getProperties();
            properties.setTime(originalTime);
            properties.setTimeOfDay(originalTimeOfDay);
            ((ClientWorldWeatherAccessor)(Object)properties).necrozd$setRaining(originalRaining);
            world.setRainGradient(originalRain);
            world.setThunderGradient(originalThunder);
        }
        captured = false;
        trackedWorld = null;
    }
}
