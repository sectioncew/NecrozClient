package com.necrozd.client.core;

/**
 * Language manager. English is the default; Russian is opt-in and is driven
 * by ClientPreferences (GUI button or .lang ru).
 */
public final class Lang {

    private static volatile boolean russian;

    private Lang() {}

    public static boolean isRussian() {
        return russian;
    }

    public static void setRussian(boolean value) {
        russian = value;
    }

    public static String get(String english, String russianText) {
        return russian && russianText != null && !russianText.isBlank() ? russianText : english;
    }
}
