package com.necrozd.client.core;

import com.necrozd.client.NecrozDLCClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import com.necrozd.client.event.ClientEventBus;

import java.util.List;
import java.util.function.Consumer;

public abstract class Module implements Tickable, Renderable, Lifecycle, SettingContainer, HudElement {

    private final String id;
    private final String nameEn;
    private final String nameRu;
    private final String descEn;
    private final String descRu;
    private final ModuleCategory category;
    private final boolean defaultEnabled;

    private final Registry<Setting> settings = new Registry<>(Setting::getId);
    private volatile List<Setting> settingsView = List.of();

    private volatile boolean enabled;
    private Runnable changeListener;

    protected Module(String id, String nameEn, String nameRu, String descEn, String descRu,
                     ModuleCategory category, boolean defaultEnabled) {
        String normalized = toId(id);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Module id is empty after normalization: " + id);
        }
        this.id = normalized;
        this.nameEn = nameEn == null ? normalized : nameEn;
        this.nameRu = nameRu == null ? this.nameEn : nameRu;
        this.descEn = descEn == null ? "" : descEn;
        this.descRu = descRu == null ? this.descEn : descRu;
        this.category = category == null ? ModuleCategory.MISC : category;
        this.defaultEnabled = defaultEnabled;
        this.enabled = defaultEnabled;
    }

    public static String toId(String raw) {
        return Setting.normalizeId(raw);
    }

    public final String getId() {
        return id;
    }

    public final String getName() {
        return Lang.get(nameEn, nameRu);
    }

    public final String getEnglishName() {
        return nameEn;
    }

    public final String getDescription() {
        return Lang.get(descEn, descRu);
    }

    public final ModuleCategory getCategory() {
        return category;
    }

    @Override
    public final boolean isHud() {
        return category == ModuleCategory.HUD;
    }

    public final boolean isEnabled() {
        return enabled;
    }

    public final synchronized void setEnabled(boolean value) {
        if (enabled == value) {
            return;
        }
        boolean previous = enabled;
        enabled = value;
        try {
            if (value) {
                onEnable();
            } else {
                onDisable();
            }
        } catch (Exception e) {
            enabled = value ? previous : false;
            NecrozDLCClient.LOGGER.error("[necrozd] {} failed for module '{}', state {}",
                    value ? "onEnable" : "onDisable", id,
                    value ? "reverted" : "forced disabled", e);
        }
        // A reverted lifecycle callback is not a state change: do not persist it.
        if (!enabled) {
            // Also clean up subscriptions if onEnable failed after registering listeners.
            NecrozDLCClient.EVENTS.unsubscribeOwner(this);
        }
        if (enabled != previous) {
            notifyChanged();
            net.minecraft.client.MinecraftClient client = net.minecraft.client.MinecraftClient.getInstance();
            if (client != null && client.player != null && client.world != null
                    && com.necrozd.client.modules.hud.HudModule.moduleNotificationsEnabled()) {
                com.necrozd.client.util.Notifications.info(getName() + (enabled ? " enabled" : " disabled"));
            }
        }
    }

    public final synchronized void toggle() {
        setEnabled(!enabled);
    }

    /** Subscribes this module to the typed tick bus; the owner token is removed on disable. */
    protected final ClientEventBus.Subscription subscribeClientTick(
            int priority, Consumer<ClientEventBus.ClientTick> listener) {
        return NecrozDLCClient.EVENTS.subscribeClientTick(this, priority, listener);
    }

    @Override
    public final List<Setting> getSettings() {
        return settingsView;
    }

    @Override
    public final Setting getSetting(String settingId) {
        return settings.get(Setting.normalizeId(settingId));
    }

    protected final <T extends Setting> T add(T setting) {
        if (!settings.register(setting)) {
            throw new IllegalStateException("Duplicate setting id '" + setting.getId() + "' in module " + id);
        }
        setting.setChangeListener(this::notifyChanged);
        settingsView = settings.values();
        return setting;
    }

    /**
     * Ensures module has a keybind setting (used by GUI/keybind handler).
     * Existing modules that already define a key setting keep it.
     */
    public final void ensureKeybindSetting() {
        for (Setting setting : settingsView) {
            if (setting instanceof KeySetting) return;
        }
        KeySetting bind = new KeySetting(
                "bind", "Bind", "Клавиша",
                "Key to toggle this module.", "Клавиша для включения и выключения модуля.", -1);
        bind.setChangeListener(this::notifyChanged);
        settings.register(bind);
        settingsView = settings.values();
    }

    public final KeySetting keybindSetting() {
        for (Setting setting : settingsView) {
            if (setting instanceof KeySetting ks) return ks;
        }
        return null;
    }

    @Override
    public final void resetSettings() {
        for (Setting setting : settings.values()) {
            setting.reset();
        }
    }

    public final void resetToDefaultState() {
        resetSettings();
        setEnabled(defaultEnabled);
    }

    final void setChangeListener(Runnable listener) {
        this.changeListener = listener;
    }

    private void notifyChanged() {
        Runnable listener = this.changeListener;
        if (listener != null) {
            listener.run();
        }
    }

    @Override
    public void onEnable() {
    }

    @Override
    public void onDisable() {
    }

    public void onWorldChange() {
    }

    @Override
    public void onTick(MinecraftClient client) {
    }

    @Override
    public void onRender(DrawContext context, RenderTickCounter tickCounter) {
    }

    /**
     * Called once during client shutdown, even while the module stays enabled.
     * Modules that temporarily override vanilla GameOptions MUST restore them here,
     * otherwise the modified values get written into options.txt.
     */
    @Override
    public void onShutdown() {
    }

    @Override
    public String getDisplayInfo() {
        return "";
    }
}