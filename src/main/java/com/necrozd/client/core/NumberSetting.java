package com.necrozd.client.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.Locale;

public final class NumberSetting extends Setting {
    private static final double EPSILON = 1.0E-9D;

    private final double min;
    private final double max;
    private final double step;
    private final double defaultValue;
    private final boolean integer;
    private final String suffix;
    private double value;
    private String cachedText;

    public NumberSetting(String id, String nameEn, String nameRu, String descEn, String descRu,
                         double defaultValue, double min, double max, double step,
                         boolean integer, String suffix) {
        super(id, nameEn, nameRu, descEn, descRu);
        double lo = Math.min(min, max);
        double hi = Math.max(min, max);
        if (!Double.isFinite(lo) || !Double.isFinite(hi)) {
            throw new IllegalArgumentException("Number range must be finite: " + id);
        }
        this.min = lo;
        this.max = hi;
        this.step = (Double.isFinite(step) && step > 0) ? step : 1.0D;
        this.integer = integer;
        this.suffix = suffix == null ? "" : suffix;
        this.defaultValue = sanitize(defaultValue);
        this.value = this.defaultValue;
    }

    public static NumberSetting ofInt(String id, String nameEn, String nameRu, String descEn, String descRu,
                                      int defaultValue, int min, int max, String suffix) {
        return new NumberSetting(id, nameEn, nameRu, descEn, descRu,
                defaultValue, min, max, 1.0D, true, suffix);
    }

    public static NumberSetting ofDouble(String id, String nameEn, String nameRu, String descEn, String descRu,
                                         double defaultValue, double min, double max, double step, String suffix) {
        return new NumberSetting(id, nameEn, nameRu, descEn, descRu,
                defaultValue, min, max, step, false, suffix);
    }

    private double sanitize(double raw) {
        if (!Double.isFinite(raw)) return value;
        double clamped = Math.max(min, Math.min(max, raw));
        double snapped = min + Math.round((clamped - min) / step) * step;
        if (Math.abs(snapped - max) <= EPSILON) snapped = max;
        if (Math.abs(snapped - min) <= EPSILON) snapped = min;
        snapped = Math.max(min, Math.min(max, snapped));
        return integer ? Math.rint(snapped) : Math.round(snapped * 1.0E6D) / 1.0E6D;
    }

    public double get() { return value; }
    public int getInt() { return (int) Math.round(value); }

    public void set(double raw) {
        double sanitized = sanitize(raw);
        if (Math.abs(sanitized - value) <= EPSILON) return;
        value = sanitized;
        cachedText = null;
        notifyChanged();
    }

    public double getMin() { return min; }
    public double getMax() { return max; }
    public double getStep() { return step; }
    public boolean isInteger() { return integer; }

    public double getFraction() {
        double span = max - min;
        return span <= EPSILON ? 0.0D : (value - min) / span;
    }

    public void setFraction(double fraction) {
        if (!Double.isFinite(fraction)) return;
        set(min + Math.max(0.0D, Math.min(1.0D, fraction)) * (max - min));
    }

    public String format() {
        String text = cachedText;
        if (text == null) {
            if (integer) {
                text = Long.toString(Math.round(value));
            } else {
                String raw = String.format(Locale.ROOT, "%.2f", value);
                if (raw.contains(".")) {
                    int end = raw.length();
                    while (end > 0 && raw.charAt(end - 1) == '0') end--;
                    if (end > 0 && raw.charAt(end - 1) == '.') end--;
                    raw = raw.substring(0, end);
                }
                text = raw;
            }
            text = text + suffix;
            cachedText = text;
        }
        return text;
    }

    @Override
    public String type() {
        return integer ? "int" : "double";
    }

    @Override
    public void reset() {
        set(defaultValue);
    }

    @Override
    public JsonElement write() {
        return new JsonPrimitive(integer ? (double) Math.round(value) : value);
    }

    @Override
    public boolean read(JsonElement json) {
        if (json == null || !json.isJsonPrimitive() || !json.getAsJsonPrimitive().isNumber()) return false;
        double raw = json.getAsDouble();
        if (!Double.isFinite(raw)) return false;
        set(raw);
        return true;
    }
}