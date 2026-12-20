package com.necrozd.client.core;

/** Жизненный цикл модуля: включение, выключение, завершение работы клиента. */
public interface Lifecycle {

    /** Called when the module is enabled. */
    void onEnable();

    /** Called when the module is disabled. */
    void onDisable();

    /**
     * Called once during client shutdown, even while the module stays enabled.
     * Modules that temporarily override vanilla GameOptions MUST restore them here.
     */
    void onShutdown();
}
