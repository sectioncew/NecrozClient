package com.necrozd.client.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class BooleanSetting extends Setting {
    private final boolean defaultValue;
    private boolean value;

    public BooleanSetting(String id, String nameEn, String nameRu,
                          String descEn, String descRu, boolean defaultValue) {
        super(id, nameEn, nameRu, descEn, descRu);
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public boolean get() {
        return value;
    }

    public void set(boolean newValue) {
        if (value == newValue) return;
        value = newValue;
        notifyChanged();
    }

    public void toggle() {
        set(!value);
    }

    @Override
    public String type() {
        return "boolean";
    }

    @Override
    public void reset() {
        set(defaultValue);
    }

    @Override
    public JsonElement write() {
        return new JsonPrimitive(value);
    }

    @Override
    public boolean read(JsonElement json) {
        if (json == null || !json.isJsonPrimitive()) return false;
        JsonPrimitive primitive = json.getAsJsonPrimitive();
        if (!primitive.isBoolean()) return false;
        set(primitive.getAsBoolean());
        return true;
    }
}