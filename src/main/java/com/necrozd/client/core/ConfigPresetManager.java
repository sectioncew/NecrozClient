package com.necrozd.client.core;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.neural.NeuralCombatEngine;

import java.util.Locale;

/** Applies curated server and play-style profiles without disk I/O or a client restart. */
public final class ConfigPresetManager {
    private ConfigPresetManager() {}

    public static boolean apply(String rawName) {
        if (rawName == null) return false;
        String name = rawName.toLowerCase(Locale.ROOT);
        if (!name.equals("legit") && !name.equals("pvp") && !name.equals("blatant")
                && !name.equals("default") && !name.equals("funtime")
                && !name.equals("spookytime") && !name.equals("holyworld")) return false;

        if ("default".equals(name)) {
            for (Module module : NecrozDLCClient.MODULES.all()) module.resetToDefaultState();
            NeuralCombatEngine.applyPreset("default");
            ConfigManager.markDirty();
            return true;
        }

        set("anti_bot", true);
        set("auto_sprint", true);
        set("auto_totem", true);
        set("auto_potion", true);
        set("server_items", true);
        boolSetting("server_items", "inventory_refill", true);
        set("flag_detector", true);
        boolSetting("flag_detector", "auto_pause", true);
        set("disabler", false);
        boolSetting("disabler", "grim", false);
        boolSetting("disabler", "matrix", false);
        boolSetting("disabler", "polar", false);
        boolSetting("disabler", "sloth", false);
        set("hitboxes", false);
        set("kill_aura", false);
        mode("kill_aura", "sprint_reset", "Legit");
        set("speed", false);
        set("fly", false);

        switch (name) {
            case "funtime" -> {
                set("safe_walk", true);
                set("elytra_boost", false);
                set("disabler", true);
                boolSetting("disabler", "grim", true);
                boolSetting("disabler", "matrix", true);
                NeuralCombatEngine.applyPreset("legit");
            }
            case "spookytime" -> {
                set("safe_walk", false);
                set("kill_aura", true);
                mode("kill_aura", "sprint_reset", "Legit");
                set("auto_totem", true);
                set("disabler", true);
                boolSetting("disabler", "sloth", true);
                mode("kill_aura", "sprint_reset", "Legit");
                NeuralCombatEngine.applyPreset("legit");
            }
            case "holyworld" -> {
                set("safe_walk", true);
                set("elytra_boost", true);
                set("auto_totem", true);
                set("disabler", true);
                boolSetting("disabler", "polar", true);
                mode("kill_aura", "sprint_reset", "Fast");
                NeuralCombatEngine.applyPreset("pvp");
            }
            case "legit" -> {
                set("safe_walk", true);
                set("elytra_boost", true);
                number("hitboxes", "size", 0.02D);
                mode("kill_aura", "sprint_reset", "Legit");
                NeuralCombatEngine.applyPreset("legit");
            }
            case "pvp" -> {
                set("hitboxes", true);
                set("kill_aura", true);
                mode("kill_aura", "sprint_reset", "Fast");
                number("hitboxes", "size", 0.05D);
                NeuralCombatEngine.applyPreset("pvp");
            }
            case "blatant" -> {
                set("hitboxes", true);
                set("aim_assist", true);
                set("trigger_bot", true);
                set("kill_aura", true);
                mode("kill_aura", "sprint_reset", "Rage");
                set("speed", true);
                number("hitboxes", "size", 0.15D);
                NeuralCombatEngine.applyPreset("blatant");
            }
            default -> { return false; }
        }
        ConfigManager.markDirty();
        return true;
    }

    private static void set(String id, boolean enabled) {
        Module module = NecrozDLCClient.MODULES.byId(id);
        if (module != null) module.setEnabled(enabled);
    }

    private static void boolSetting(String moduleId, String settingId, boolean value) {
        Module module = NecrozDLCClient.MODULES.byId(moduleId);
        if (module == null) return;
        Setting setting = module.getSetting(settingId);
        if (setting instanceof BooleanSetting bool) bool.set(value);
    }

    private static void mode(String moduleId, String settingId, String value) {
        Module module = NecrozDLCClient.MODULES.byId(moduleId);
        if (module == null) return;
        Setting setting = module.getSetting(settingId);
        if (setting instanceof ModeSetting mode) mode.set(value);
    }

    private static void number(String moduleId, String settingId, double value) {
        Module module = NecrozDLCClient.MODULES.byId(moduleId);
        if (module == null) return;
        Setting setting = module.getSetting(settingId);
        if (setting instanceof NumberSetting number) number.set(value);
    }
}