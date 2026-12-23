package com.necrozd.client.gui.theme;

import com.necrozd.client.core.ClientPreferences;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Runtime source of truth for the selected GUI theme and blur preferences. */
public final class ThemeManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("necrozd/theme");

    private static Theme current = Theme.MIDNIGHT;
    private static float blurStrength = 8.0F;
    private static boolean blurEnabled = true;

    private ThemeManager() {
    }

    public static Theme current() {
        return current;
    }

    public static void set(Theme theme) {
        if (theme != null) current = theme;
    }

    public static void select(Theme theme) {
        set(theme);
    }

    public static Theme next() {
        cycle(1);
        return current;
    }

    public static void load() {
        try {
            ClientPreferences preferences = ClientPreferences.get();
            current = preferences.theme();
            blurStrength = (float) preferences.getDouble("blur_strength", 8.0D);
            blurEnabled = preferences.getBoolean("blur_enabled", true);
        } catch (RuntimeException exception) {
            current = Theme.MIDNIGHT;
            blurStrength = 8.0F;
            blurEnabled = true;
            LOGGER.warn("Could not load GUI theme preferences; defaults were restored.", exception);
        }
    }

    public static float blurStrength() {
        return blurStrength;
    }

    public static void setBlurStrength(float value) {
        blurStrength = Math.max(0.0F, Math.min(20.0F, value));
        ClientPreferences.get().setDouble("blur_strength", blurStrength);
    }

    public static boolean blurEnabled() {
        return blurEnabled;
    }

    public static void setBlurEnabled(boolean value) {
        blurEnabled = value;
        ClientPreferences.get().setBoolean("blur_enabled", value);
    }

    public static void cycle(int direction) {
        Theme[] themes = Theme.values();
        int index = 0;
        for (int i = 0; i < themes.length; i++) {
            if (themes[i] == current) {
                index = i;
                break;
            }
        }
        index = ((index + direction) % themes.length + themes.length) % themes.length;
        ClientPreferences.get().setThemeTransient(themes[index]);
    }
}
