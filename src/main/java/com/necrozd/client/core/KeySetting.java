package com.necrozd.client.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import org.lwjgl.glfw.GLFW;

/** Keyboard and mouse binding. Negative values encode mouse buttons; -1 means none. */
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

    public int getKeyCode() { return keyCode; }

    /** Legacy MOUSE3..5 encodings remain stable; all eight GLFW buttons are supported. */
    public static int encodeMouseButton(int button) {
        if (button < GLFW.GLFW_MOUSE_BUTTON_1 || button > GLFW.GLFW_MOUSE_BUTTON_8) return KEY_NONE;
        return switch (button) {
            case GLFW.GLFW_MOUSE_BUTTON_1 -> -8;
            case GLFW.GLFW_MOUSE_BUTTON_2 -> -9;
            default -> -button;
        };
    }

    public static int mouseButtonForKey(int key) {
        if (key == -8) return GLFW.GLFW_MOUSE_BUTTON_1;
        if (key == -9) return GLFW.GLFW_MOUSE_BUTTON_2;
        return key >= -7 && key <= -2 ? -key : -1;
    }

    public static boolean isMouseKey(int key) { return mouseButtonForKey(key) >= 0; }

    public static boolean isValidKeyCode(int keyCode) {
        return keyCode == KEY_NONE || (keyCode >= GLFW.GLFW_KEY_SPACE && keyCode <= GLFW.GLFW_KEY_LAST)
                || isMouseKey(keyCode);
    }

    public void setKeyCode(int newKeyCode) {
        if (!isValidKeyCode(newKeyCode) || keyCode == newKeyCode) return;
        keyCode = newKeyCode;
        notifyChanged();
    }

    public boolean isNone() { return keyCode == KEY_NONE; }

    public String getKeyName() {
        if (isNone()) return "None";
        int button = mouseButtonForKey(keyCode);
        if (button >= 0) return switch (button) {
            case GLFW.GLFW_MOUSE_BUTTON_1 -> "LMB";
            case GLFW.GLFW_MOUSE_BUTTON_2 -> "RMB";
            case GLFW.GLFW_MOUSE_BUTTON_3 -> "MMB";
            default -> "MOUSE" + (button + 1);
        };
        String name = GLFW.glfwGetKeyName(keyCode, 0);
        if (name != null && !name.isBlank()) return name.toUpperCase(java.util.Locale.ROOT);
        return "KEY_" + keyCode;
    }

    @Override public String type() { return "key"; }
    @Override public void reset() { setKeyCode(defaultKey); }
    @Override
    public JsonElement write() {
        if (isMouseKey(keyCode)) return new JsonPrimitive(getKeyName());
        return new JsonPrimitive(keyCode);
    }

    @Override
    public boolean read(JsonElement json) {
        if (json == null || !json.isJsonPrimitive()) return false;
        int value;
        if (json.getAsJsonPrimitive().isNumber()) {
            value = json.getAsInt();
        } else if (json.getAsJsonPrimitive().isString()) {
            value = parseMouseKey(json.getAsString());
        } else {
            return false;
        }
        if (!isValidKeyCode(value)) return false;
        setKeyCode(value);
        return true;
    }

    private static int parseMouseKey(String raw) {
        if (raw == null) return KEY_NONE;
        return switch (raw.trim().toUpperCase(java.util.Locale.ROOT)) {
            case "LMB", "MOUSE1" -> -8;
            case "RMB", "MOUSE2" -> -9;
            case "MMB", "MOUSE3" -> -2;
            case "MOUSE4" -> -3;
            case "MOUSE5" -> -4;
            case "MOUSE6" -> -5;
            case "MOUSE7" -> -6;
            case "MOUSE8" -> -7;
            default -> KEY_NONE;
        };
    }
}