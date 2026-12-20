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

    public void setKeyCode(int newKeyCode) {
        if (newKeyCode != KEY_NONE && (newKeyCode < GLFW.GLFW_KEY_SPACE || newKeyCode > GLFW.GLFW_KEY_LAST)) {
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
        if (value != KEY_NONE && (value < GLFW.GLFW_KEY_SPACE || value > GLFW.GLFW_KEY_LAST)) return false;
        setKeyCode(value);
        return true;
    }
}
