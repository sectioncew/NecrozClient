package com.necrozd.client.command;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.necrozd.client.modules.misc.PanicModule;
import com.necrozd.client.storage.ClientStorage;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class MacroManager {
    private static volatile Binding[] bindings = new Binding[0];

    private static final class Binding {
        private final String name;
        private final int key;
        private final String text;
        private boolean wasPressed;

        private Binding(String name, int key, String text) {
            this.name = name;
            this.key = key;
            this.text = text;
        }
    }

    private MacroManager() {
    }

    public static synchronized void load() {
        JsonElement element = ClientStorage.data("macros").get("items");
        if (element == null || !element.isJsonArray()) {
            bindings = new Binding[0];
            return;
        }
        List<Binding> loaded = new ArrayList<>();
        for (JsonElement item : element.getAsJsonArray()) {
            if (!item.isJsonObject()) continue;
            JsonObject object = item.getAsJsonObject();
            if (!object.has("name") || !object.has("key") || !object.has("text")) continue;
            String name = object.get("name").getAsString().trim().toLowerCase(Locale.ROOT);
            String text = object.get("text").getAsString();
            JsonElement keyElement = object.get("key");
            int key = keyElement.isJsonPrimitive() && keyElement.getAsJsonPrimitive().isString()
                    ? parseKey(keyElement.getAsString()) : keyElement.getAsInt();
            if (validName(name) && validKey(key) && validText(text)) {
                loaded.add(new Binding(name, key, text));
            }
        }
        bindings = loaded.toArray(Binding[]::new);
    }

    public static synchronized boolean add(String name, int key, String text) {
        String normalized = normalize(name);
        if (!validName(normalized) || !validKey(key) || !validText(text)) return false;
        Binding[] current = bindings;
        for (Binding binding : current) {
            if (binding.name.equals(normalized)) return false;
        }
        Binding[] next = java.util.Arrays.copyOf(current, current.length + 1);
        next[current.length] = new Binding(normalized, key, text);
        bindings = next;
        persist();
        return true;
    }

    public static synchronized boolean remove(String name) {
        String normalized = normalize(name);
        Binding[] current = bindings;
        int found = -1;
        for (int i = 0; i < current.length; i++) {
            if (current[i].name.equals(normalized)) {
                found = i;
                break;
            }
        }
        if (found < 0) return false;
        Binding[] next = new Binding[current.length - 1];
        System.arraycopy(current, 0, next, 0, found);
        System.arraycopy(current, found + 1, next, found, current.length - found - 1);
        bindings = next;
        persist();
        return true;
    }

    public static synchronized void clearInMemory() {
        bindings = new Binding[0];
    }

    public static synchronized void clear() {
        bindings = new Binding[0];
        persist();
    }

    public static List<String> list() {
        Binding[] current = bindings;
        List<String> result = new ArrayList<>(current.length);
        for (Binding binding : current) {
            result.add(binding.name + " [" + keyName(binding.key) + "] -> " + binding.text);
        }
        return result;
    }

    public static void tick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || client.currentScreen != null || PanicModule.isPanicking()) {
            resetEdges();
            return;
        }
        long window = client.getWindow() == null ? 0L : client.getWindow().getHandle();
        if (window == 0L) return;
        for (Binding binding : bindings) {
            boolean pressed = isPressed(window, binding.key);
            if (pressed && !binding.wasPressed) {
                if (binding.text.startsWith("/")) {
                    client.getNetworkHandler().sendChatCommand(binding.text.substring(1));
                } else {
                    client.getNetworkHandler().sendChatMessage(binding.text);
                }
            }
            binding.wasPressed = pressed;
        }
    }

    public static void resetEdges() {
        for (Binding binding : bindings) binding.wasPressed = false;
    }

    public static int parseKey(String value) {
        if (value == null || value.isBlank()) return -1;
        String key = value.trim().toUpperCase(Locale.ROOT);
        if (key.length() == 1) {
            char c = key.charAt(0);
            if (c >= 'A' && c <= 'Z') return GLFW.GLFW_KEY_A + c - 'A';
            if (c >= '0' && c <= '9') return c == '0' ? GLFW.GLFW_KEY_0 : GLFW.GLFW_KEY_1 + c - '1';
        }
        if (key.matches("F([1-9]|1[0-2])")) {
            int number = Integer.parseInt(key.substring(1));
            return GLFW.GLFW_KEY_F1 + number - 1;
        }
        return switch (key) {
            case "LMB", "MOUSE1" -> -8;
            case "RMB", "MOUSE2" -> -9;
            case "MMB", "MOUSE3" -> -2;
            case "MOUSE4" -> -3;
            case "MOUSE5" -> -4;
            case "MOUSE6" -> -5;
            case "MOUSE7" -> -6;
            case "MOUSE8" -> -7;
            case "SPACE" -> GLFW.GLFW_KEY_SPACE;
            case "ENTER", "RETURN" -> GLFW.GLFW_KEY_ENTER;
            case "RSHIFT" -> GLFW.GLFW_KEY_RIGHT_SHIFT;
            case "LSHIFT" -> GLFW.GLFW_KEY_LEFT_SHIFT;
            case "RCTRL" -> GLFW.GLFW_KEY_RIGHT_CONTROL;
            case "LCTRL" -> GLFW.GLFW_KEY_LEFT_CONTROL;
            case "RALT" -> GLFW.GLFW_KEY_RIGHT_ALT;
            case "LALT" -> GLFW.GLFW_KEY_LEFT_ALT;
            case "TAB" -> GLFW.GLFW_KEY_TAB;
            case "CAPSLOCK" -> GLFW.GLFW_KEY_CAPS_LOCK;
            case "INSERT" -> GLFW.GLFW_KEY_INSERT;
            case "DELETE" -> GLFW.GLFW_KEY_DELETE;
            case "HOME" -> GLFW.GLFW_KEY_HOME;
            case "END" -> GLFW.GLFW_KEY_END;
            case "UP" -> GLFW.GLFW_KEY_UP;
            case "DOWN" -> GLFW.GLFW_KEY_DOWN;
            case "LEFT" -> GLFW.GLFW_KEY_LEFT;
            case "RIGHT" -> GLFW.GLFW_KEY_RIGHT;
            default -> -1;
        };
    }

    public static String keyName(int key) {
        int mouseButton = com.necrozd.client.core.KeySetting.mouseButtonForKey(key);
        if (mouseButton >= 0) return switch (mouseButton) {
            case GLFW.GLFW_MOUSE_BUTTON_1 -> "LMB";
            case GLFW.GLFW_MOUSE_BUTTON_2 -> "RMB";
            case GLFW.GLFW_MOUSE_BUTTON_3 -> "MMB";
            default -> "MOUSE" + (mouseButton + 1);
        };
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F12) return "F" + (key - GLFW.GLFW_KEY_F1 + 1);
        String name = GLFW.glfwGetKeyName(key, 0);
        if (name != null && !name.isBlank()) return name.toUpperCase(Locale.ROOT);
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) return "RSHIFT";
        if (key == GLFW.GLFW_KEY_LEFT_SHIFT) return "LSHIFT";
        if (key == GLFW.GLFW_KEY_RIGHT_CONTROL) return "RCTRL";
        if (key == GLFW.GLFW_KEY_LEFT_CONTROL) return "LCTRL";
        return "KEY_" + key;
    }

    private static synchronized void persist() {
        JsonArray array = new JsonArray();
        for (Binding binding : bindings) {
            JsonObject object = new JsonObject();
            object.addProperty("name", binding.name);
            if (com.necrozd.client.core.KeySetting.isMouseKey(binding.key)) {
                object.addProperty("key", keyName(binding.key));
            } else {
                object.addProperty("key", binding.key);
            }
            object.addProperty("text", binding.text);
            array.add(object);
        }
        JsonObject data = ClientStorage.data("macros");
        data.add("items", array);
        ClientStorage.replaceData("macros", data, true);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean validName(String name) {
        return name.matches("[a-z0-9_-]{1,32}");
    }

    private static boolean validKey(int key) {
        return com.necrozd.client.core.KeySetting.isValidKeyCode(key) && key != -1;
    }

    private static boolean isPressed(long window, int key) {
        int button = com.necrozd.client.core.KeySetting.mouseButtonForKey(key);
        return button >= 0
                ? GLFW.glfwGetMouseButton(window, button) == GLFW.GLFW_PRESS
                : GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
    }

    private static boolean validText(String text) {
        return text != null && !text.isBlank() && text.length() <= 256 && !text.contains("\n") && !text.contains("\r");
    }
}
