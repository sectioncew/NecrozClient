package com.necrozd.client.gui;

import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/**
 * Self-contained single-line editor: caret, selection, clipboard, length bound.
 * Deliberately not a vanilla widget so the visual style is fully under our control.
 */
public final class TextInput {

    private final StringBuilder text = new StringBuilder();
    private final int maxLength;
    private final boolean numeric;

    private int caret;
    private int anchor = -1;
    private String cached = "";
    private Runnable changeListener;

    public TextInput(int maxLength, boolean numeric) {
        this.maxLength = Math.max(1, maxLength);
        this.numeric = numeric;
    }

    public void setChangeListener(Runnable listener) {
        this.changeListener = listener;
    }

    public String getText() {
        return cached;
    }

    public boolean isEmpty() {
        return text.length() == 0;
    }

    public int caret() {
        return caret;
    }

    public int length() {
        return text.length();
    }

    public boolean hasSelection() {
        return anchor >= 0 && anchor != caret;
    }

    public int selectionStart() {
        return hasSelection() ? Math.min(anchor, caret) : caret;
    }

    public int selectionEnd() {
        return hasSelection() ? Math.max(anchor, caret) : caret;
    }

    public void selectAll() {
        if (text.length() == 0) {
            return;
        }
        anchor = 0;
        caret = text.length();
    }

    public void clearSelection() {
        anchor = -1;
    }

    public void clear() {
        if (text.length() == 0) {
            caret = 0;
            anchor = -1;
            return;
        }
        text.setLength(0);
        caret = 0;
        anchor = -1;
        sync();
    }

    public void setText(String value) {
        text.setLength(0);
        if (value != null) {
            for (int i = 0; i < value.length() && text.length() < maxLength; i++) {
                char c = sanitize(value.charAt(i));
                if (c != 0) {
                    text.append(c);
                }
            }
        }
        caret = text.length();
        anchor = -1;
        sync();
    }

    private char sanitize(char c) {
        if (c == ',' && numeric) {
            return '.';
        }
        if (Character.isISOControl(c) || c < 32) {
            return 0;
        }
        if (numeric) {
            boolean ok = (c >= '0' && c <= '9') || c == '.' || c == '-';
            return ok ? c : 0;
        }
        return c;
    }

    public void insert(String raw) {
        if (raw == null || raw.isEmpty()) {
            return;
        }
        deleteSelection();
        boolean changed = false;
        for (int i = 0; i < raw.length() && text.length() < maxLength; i++) {
            char c = sanitize(raw.charAt(i));
            if (c != 0) {
                text.insert(caret++, c);
                changed = true;
            }
        }
        if (changed) {
            sync();
        }
    }

    public boolean charTyped(char chr) {
        char c = sanitize(chr);
        if (c == 0 || text.length() >= maxLength) {
            return false;
        }
        deleteSelection();
        text.insert(caret++, c);
        sync();
        return true;
    }

    private void deleteSelection() {
        if (!hasSelection()) {
            return;
        }
        int from = selectionStart();
        int to = selectionEnd();
        text.delete(from, to);
        caret = from;
        anchor = -1;
    }

    private void moveCaret(int position, boolean select) {
        int clamped = Math.max(0, Math.min(text.length(), position));
        if (select) {
            if (anchor < 0) {
                anchor = caret;
            }
        } else {
            anchor = -1;
        }
        caret = clamped;
        if (anchor == caret) {
            anchor = -1;
        }
    }

    public boolean keyPressed(int key, int modifiers) {
        boolean control = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;

        if (control) {
            switch (key) {
                case GLFW.GLFW_KEY_A -> {
                    selectAll();
                    return true;
                }
                case GLFW.GLFW_KEY_C -> {
                    if (hasSelection()) {
                        clipboardSet(text.substring(selectionStart(), selectionEnd()));
                    }
                    return true;
                }
                case GLFW.GLFW_KEY_X -> {
                    if (hasSelection()) {
                        clipboardSet(text.substring(selectionStart(), selectionEnd()));
                        deleteSelection();
                        sync();
                    }
                    return true;
                }
                case GLFW.GLFW_KEY_V -> {
                    insert(clipboardGet());
                    return true;
                }
                default -> {
                }
            }
        }

        switch (key) {
            case GLFW.GLFW_KEY_LEFT -> {
                moveCaret(hasSelection() && !shift ? selectionStart() : caret - 1, shift);
                return true;
            }
            case GLFW.GLFW_KEY_RIGHT -> {
                moveCaret(hasSelection() && !shift ? selectionEnd() : caret + 1, shift);
                return true;
            }
            case GLFW.GLFW_KEY_HOME -> {
                moveCaret(0, shift);
                return true;
            }
            case GLFW.GLFW_KEY_END -> {
                moveCaret(text.length(), shift);
                return true;
            }
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (hasSelection()) {
                    deleteSelection();
                    sync();
                } else if (caret > 0) {
                    text.deleteCharAt(--caret);
                    sync();
                }
                return true;
            }
            case GLFW.GLFW_KEY_DELETE -> {
                if (hasSelection()) {
                    deleteSelection();
                    sync();
                } else if (caret < text.length()) {
                    text.deleteCharAt(caret);
                    sync();
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private void sync() {
        caret = Math.max(0, Math.min(text.length(), caret));
        cached = text.toString();
        Runnable listener = changeListener;
        if (listener != null) {
            listener.run();
        }
    }

    private static long windowHandle() {
        MinecraftClient client = MinecraftClient.getInstance();
        return client == null || client.getWindow() == null ? 0L : client.getWindow().getHandle();
    }

    private static String clipboardGet() {
        long handle = windowHandle();
        return handle == 0L ? null : GLFW.glfwGetClipboardString(handle);
    }

    private static void clipboardSet(String value) {
        long handle = windowHandle();
        if (handle != 0L && value != null) {
            GLFW.glfwSetClipboardString(handle, value);
        }
    }
}