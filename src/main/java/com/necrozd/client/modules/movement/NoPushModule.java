package com.necrozd.client.modules.movement;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;

/** Disables selected local-player push sources through narrowly scoped mixins. */
public final class NoPushModule extends Module {

    private final BooleanSetting entities = add(new BooleanSetting(
            "entities", "Cancel entity push", "Блокировать толчки сущностей",
            "Prevent other players and mobs from pushing the local player.",
            "Не позволять игрокам и мобам толкать персонажа.", true));

    private final BooleanSetting fluids = add(new BooleanSetting(
            "fluids", "Cancel fluid push", "Блокировать толчки воды",
            "Prevent water flow from moving the local player.",
            "Не позволять течению воды сносить персонажа.", true));

    private final BooleanSetting blocks = add(new BooleanSetting(
            "blocks", "Cancel block push", "Блокировать толчки блоков",
            "Prevent the player from being pushed out of block collisions.",
            "Не позволять блокам выталкивать персонажа.", true));

    public NoPushModule() {
        super("no_push", "No Push", "Анти-толчки",
                "Disables push from entities, water and block collisions.",
                "Отключает отталкивание от сущностей, воды и блоков.",
                ModuleCategory.MOVEMENT, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        // Settings are read directly by MixinHelper; ticking also keeps module
        // lifecycle behaviour consistent if a setting changes while enabled.
    }
}
