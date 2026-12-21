package com.necrozd.client.core;

import com.google.gson.JsonElement;

import java.util.Locale;

public abstract class Setting {
    private final String id;
    private final String nameEn;
    private final String nameRu;
    private final String descEn;
    private final String descRu;
    private Runnable changeListener;
    private BooleanSetting visibilityCondition;

    protected Setting(String id, String nameEn, String nameRu, String descEn, String descRu) {
        this.id = normalizeId(id);
        if (this.id.isEmpty()) {
            throw new IllegalArgumentException("Setting id is empty after normalization: " + id);
        }
        this.nameEn = nameEn == null ? this.id : nameEn;
        this.nameRu = nameRu == null ? this.nameEn : nameRu;
        this.descEn = descEn == null ? "" : descEn;
        this.descRu = descRu == null ? this.descEn : descRu;
    }

    public static String normalizeId(String raw) {
        if (raw == null) return "";
        String result = raw.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < result.length(); i++) {
            char c = result.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_') {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public final String getId() { return id; }
    public final String getName() { return Lang.get(nameEn, nameRu); }
    public final String getEnglishName() { return nameEn; }
    public final String getDescription() { return Lang.get(descEn, descRu); }

    /** Optional dependency used by compact ClickGUI setting groups. */
    @SuppressWarnings("unchecked")
    public final <T extends Setting> T visibleWhen(BooleanSetting condition) {
        this.visibilityCondition = condition;
        return (T) this;
    }

    public final boolean isVisible() {
        return visibilityCondition == null || visibilityCondition.get();
    }

    public final void setChangeListener(Runnable listener) {
        this.changeListener = listener;
    }

    protected final void notifyChanged() {
        Runnable listener = this.changeListener;
        if (listener != null) {
            listener.run();
        }
    }

    public abstract String type();
    public abstract void reset();
    public abstract JsonElement write();
    public abstract boolean read(JsonElement json);
}