package com.necrozd.client.modules.combat;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;

/** Client-side target-box adjustment used by the hitbox mixin. */
public final class HitBoxesModule extends Module {

    public static volatile double expansion = 0.1D;
    public static volatile boolean playersOnly = true;

    private final NumberSetting size = add(NumberSetting.ofDouble(
            "size", "Expansion", "Размер расширения",
            "Amount added to each side of an entity bounding box.", "Насколько расширяется каждая сторона хитбокса.",
            0.05, 0.0, 0.30, 0.01, "m"));
    private final BooleanSetting onlyPlayers = add(new BooleanSetting(
            "players_only", "Players Only", "Только игроки",
            "Expand player boxes only; otherwise expand all entity boxes.",
            "Расширять только хитбоксы игроков; иначе — всех сущностей.", true));

    public HitBoxesModule() {
        super("hitboxes", "HitBoxes", "Хитбоксы",
                "Adjusts entity bounding boxes on the client.", "Настраивает хитбоксы сущностей на клиенте.",
                ModuleCategory.COMBAT, false);
    }

    @Override
    public void onEnable() {
        sync();
    }

    @Override
    public void onDisable() {
        expansion = 0.0D;
        playersOnly = true;
    }

    @Override
    public void onWorldChange() {
        expansion = 0.0D;
        playersOnly = true;
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return;
        sync();
    }

    private void sync() {
        expansion = size.get();
        playersOnly = onlyPlayers.get();
    }
}
