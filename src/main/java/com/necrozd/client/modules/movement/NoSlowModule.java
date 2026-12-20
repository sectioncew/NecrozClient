package com.necrozd.client.modules.movement;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;

/**
 * Client-side convenience that ignores the vanilla slowdown while using an
 * item or standing in water. Purely visual/local: the server still simulates
 * the real movement, so this is not a server-side speed bypass.
 */
public final class NoSlowModule extends Module {

    private final BooleanSetting usingItem = add(new BooleanSetting(
            "using_item", "Ignore item slowdown", "Игнорировать замедление предметом",
            "Move at full speed while eating, drinking or blocking.",
            "Движение с полной скоростью во время еды, питья или блока.", true));

    private final BooleanSetting inWater = add(new BooleanSetting(
            "in_water", "Ignore water slowdown", "Игнорировать замедление в воде",
            "Move at full speed while touching water.",
            "Движение с полной скоростью при касании воды.", true));

    public NoSlowModule() {
        super("no_slow", "No Slow", "Без замедления",
                "Removes the client-side slowdown from items and water.",
                "Убирает клиентское замедление от предметов и воды.",
                ModuleCategory.MOVEMENT, false);
    }
}
