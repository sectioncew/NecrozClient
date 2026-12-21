package com.necrozd.client.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

/** A paired min/max setting rendered as one compact control. */
public final class RangeSetting extends Setting {
    private final double min;
    private final double max;
    private final double step;
    private final double defaultMin;
    private final double defaultMax;
    private double valueMin;
    private double valueMax;

    public RangeSetting(String id, String nameEn, String nameRu, String descEn, String descRu,
                        double defaultMin, double defaultMax, double min, double max, double step) {
        super(id, nameEn, nameRu, descEn, descRu);
        this.min = Math.min(min, max);
        this.max = Math.max(min, max);
        this.step = step > 0.0D ? step : 1.0D;
        this.defaultMin = snap(defaultMin);
        this.defaultMax = snap(Math.max(this.defaultMin, defaultMax));
        this.valueMin = this.defaultMin;
        this.valueMax = this.defaultMax;
    }

    private double snap(double value) {
        double bounded = Math.max(min, Math.min(max, value));
        return Math.max(min, Math.min(max, min + Math.round((bounded - min) / step) * step));
    }

    public double getMinValue() { return valueMin; }
    public double getMaxValue() { return valueMax; }
    public double getMinBound() { return min; }
    public double getMaxBound() { return max; }
    public double getStep() { return step; }
    public double getMinFraction() { return (valueMin - min) / Math.max(1.0E-9D, max - min); }
    public double getMaxFraction() { return (valueMax - min) / Math.max(1.0E-9D, max - min); }

    public void setMinValue(double value) {
        double next = Math.min(snap(value), valueMax);
        if (Double.compare(next, valueMin) == 0) return;
        valueMin = next;
        notifyChanged();
    }

    public void setMaxValue(double value) {
        double next = Math.max(snap(value), valueMin);
        if (Double.compare(next, valueMax) == 0) return;
        valueMax = next;
        notifyChanged();
    }

    @Override public String type() { return "range"; }

    @Override public void reset() {
        boolean changed = valueMin != defaultMin || valueMax != defaultMax;
        valueMin = defaultMin;
        valueMax = defaultMax;
        if (changed) notifyChanged();
    }

    @Override public JsonElement write() {
        JsonArray values = new JsonArray();
        values.add(valueMin);
        values.add(valueMax);
        return values;
    }

    @Override public boolean read(JsonElement json) {
        if (json == null || !json.isJsonArray() || json.getAsJsonArray().size() != 2) return false;
        JsonArray values = json.getAsJsonArray();
        if (!values.get(0).isJsonPrimitive() || !values.get(1).isJsonPrimitive()) return false;
        double low = values.get(0).getAsDouble();
        double high = values.get(1).getAsDouble();
        if (!Double.isFinite(low) || !Double.isFinite(high)) return false;
        double nextLow = snap(Math.min(low, high));
        double nextHigh = snap(Math.max(low, high));
        boolean changed = nextLow != valueMin || nextHigh != valueMax;
        valueMin = nextLow;
        valueMax = nextHigh;
        if (changed) notifyChanged();
        return true;
    }
}
