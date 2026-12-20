package com.necrozd.client.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import org.lwjgl.glfw.GLFW;

/**
 * Keybind setting for a module. Stores a GLFW key code (-1 = none).
 */
public final class KeySetting extends Setting {
    private static final int KEY_NONE = -1;

    private final int defaultKey;
    private int keyCode;

    public KeySetting(String id, String nameEn, String nameRu,
                      String descEn, String descRu, int defaultKeyCode) {
        super(id, nameEn, nameRu, descEn, descRu);
        this.defaultKey = defaultKeyCode;
        this.keyCode = defaultKeyCode;
    }

    public int getKeyCode() {
        return keyCode;
    }

    public static boolean isValidKeyCode(int keyCode) {
        return keyCode == KEY_NONE || (keyCode >= GLFW.GLFW_KEY_SPACE && keyCode <= GLFW.GLFW_KEY_LAST)
                || (keyCode >= -4 && keyCode <= -2);
    }

    public void setKeyCode(int newKeyCode) {
        if (!isValidKeyCode(newKeyCode)) {
            return;
        }
        if (keyCode == newKeyCode) return;
        keyCode = newKeyCode;
        notifyChanged();
    }

    public boolean isNone() {
        return keyCode == KEY_NONE;
    }

    public String getKeyName() {
        if (isNone()) return "None";
        if (keyCode == -2) return "MOUSE3";
        if (keyCode == -3) return "MOUSE4";
        if (keyCode == -4) return "MOUSE5";
        String name = GLFW.glfwGetKeyName(keyCode, 0);
        if (name != null && !name.isBlank()) {
            return name.toUpperCase();
        }
        return "KEY_" + keyCode;
    }

    @Override
    public String type() {
        return "key";
    }

    @Override
    public void reset() {
        setKeyCode(defaultKey);
    }

    @Override
    public JsonElement write() {
        return new JsonPrimitive(keyCode);
    }

    @Override
    public boolean read(JsonElement json) {
        if (json == null || !json.isJsonPrimitive() || !json.getAsJsonPrimitive().isNumber()) return false;
        int value = json.getAsInt();
        if (!isValidKeyCode(value)) return false;
        setKeyCode(value);
        return true;
    }
}
