package com.necrozd.client.modules.misc;

import com.necrozd.client.core.ConfigManager;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;

/** Keeps module configuration and named profiles in memory without touching disk. */
public final class MemoryOnlyModule extends Module {
    public MemoryOnlyModule() {
        super("memory_only", "MemoryOnly", "Только RAM",
                "Stores module settings and profiles in memory only.",
                "Хранит настройки модулей и профили только в оперативной памяти.",
                ModuleCategory.MISC, false);
    }
    @Override public void onEnable() { ConfigManager.setMemoryOnly(true); }
    @Override public void onDisable() { if (!PanicModule.isPanicking()) ConfigManager.setMemoryOnly(false); }
}
