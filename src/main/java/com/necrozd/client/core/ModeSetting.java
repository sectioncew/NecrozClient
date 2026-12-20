package com.necrozd.client.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;

public final class ModeSetting extends Setting {
    private final List<String> modes;
    private final int defaultIndex;
    private int index;

    public ModeSetting(String id, String nameEn, String nameRu, String descEn, String descRu,
                       int defaultIndex, String... modes) {
        super(id, nameEn, nameRu, descEn, descRu);
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        if (modes != null) {
            for (String mode : modes) {
                if (mode != null && !mode.isBlank()) {
                    unique.add(mode.trim());
                }
            }
        }
        if (unique.isEmpty()) {
            throw new IllegalArgumentException("ModeSetting needs at least one mode: " + id);
        }
        this.modes = List.copyOf(new ArrayList<>(unique));
        this.defaultIndex = Math.max(0, Math.min(this.modes.size() - 1, defaultIndex));
        this.index = this.defaultIndex;
    }

    public List<String> getModes() { return modes; }
    public String get() { return modes.get(index); }
    public int getIndex() { return index; }

    public boolean is(String mode) {
        return get().equalsIgnoreCase(mode);
    }

    public void setIndex(int newIndex) {
        int size = modes.size();
        int wrapped = ((newIndex % size) + size) % size;
        if (wrapped == index) return;
        index = wrapped;
        notifyChanged();
    }

    public void cycle(int direction) {
        setIndex(index + (direction >= 0 ? 1 : -1));
    }

    public boolean set(String mode) {
        if (mode == null) return false;
        String needle = mode.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < modes.size(); i++) {
            if (modes.get(i).toLowerCase(Locale.ROOT).equals(needle)) {
                setIndex(i);
                return true;
            }
        }
        return false;
    }

    @Override
    public String type() { return "mode"; }

    @Override
    public void reset() { setIndex(defaultIndex); }

    @Override
    public JsonElement write() { return new JsonPrimitive(get()); }

    @Override
    public boolean read(JsonElement json) {
        if (json == null || !json.isJsonPrimitive()) return false;
        JsonPrimitive primitive = json.getAsJsonPrimitive();
        if (primitive.isString()) return set(primitive.getAsString());
        if (primitive.isNumber()) {
            int raw = primitive.getAsInt();
            if (raw < 0 || raw >= modes.size()) return false;
            setIndex(raw);
            return true;
        }
        return false;
    }
}