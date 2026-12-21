package com.necrozd.client.neural;

import com.google.gson.JsonObject;
import com.necrozd.client.storage.ClientStorage;

/**
 * Small online adaptive controller for NeuroAura. The hot path only updates
 * primitive RAM state; persistence is explicit and goes through ClientStorage.
 */
public final class NeuralCombatEngine {
    private static final double DEFAULT_GAIN = 0.28D;
    private static final double DEFAULT_DAMPING = 0.42D;
    private static volatile double gain = DEFAULT_GAIN;
    private static volatile double damping = DEFAULT_DAMPING;
    private static volatile double errorAverage;
    private static volatile long samples;

    private NeuralCombatEngine() {}

    public static double stiffness(int targetAge, double currentError) {
        double ageFactor = targetAge < 6 ? 0.45D + 0.09D * targetAge : 1.0D;
        double errorFactor = 1.0D + Math.min(0.35D, Math.max(0.0D, currentError) * 0.006D);
        return gain * ageFactor * errorFactor;
    }

    public static double damping() {
        return damping;
    }

    public static void observeError(double error) {
        if (!Double.isFinite(error)) return;
        errorAverage = samples == 0 ? error : errorAverage * 0.94D + error * 0.06D;
        samples++;
        // Slow bounded adaptation; no allocations and no I/O on tick.
        double direction = errorAverage > 8.0D ? 1.0D : errorAverage < 2.0D ? -1.0D : 0.0D;
        gain = clamp(gain + direction * 0.00015D, 0.12D, 0.42D);
        damping = clamp(damping + (errorAverage > 10.0D ? 0.0001D : -0.00004D), 0.28D, 0.62D);
    }

    public static void load() {
        JsonObject model = ClientStorage.neural();
        if (model.has("gain") && model.has("damping")) {
            gain = clamp(model.get("gain").getAsDouble(), 0.12D, 0.42D);
            damping = clamp(model.get("damping").getAsDouble(), 0.28D, 0.62D);
        }
        samples = model.has("samples") ? Math.max(0L, model.get("samples").getAsLong()) : 0L;
        errorAverage = model.has("errorAverage") ? Math.max(0.0D, model.get("errorAverage").getAsDouble()) : 0.0D;
    }

    public static void save() {
        JsonObject model = new JsonObject();
        model.addProperty("schema", ClientStorage.SCHEMA);
        model.addProperty("samples", samples);
        model.addProperty("gain", gain);
        model.addProperty("damping", damping);
        model.addProperty("errorAverage", errorAverage);
        ClientStorage.replaceNeural(model, true);
    }

    public static void applyPreset(String preset) {\n        switch (preset) {\n            case "legit" -> { gain = 0.20D; damping = 0.52D; }\n            case "pvp" -> { gain = 0.28D; damping = 0.44D; }\n            case "blatant" -> { gain = 0.38D; damping = 0.30D; }\n            default -> { gain = DEFAULT_GAIN; damping = DEFAULT_DAMPING; }\n        }\n        errorAverage = 0.0D;\n        samples = 0L;\n    }\n\n    public static void reset() {
        gain = DEFAULT_GAIN;
        damping = DEFAULT_DAMPING;
        errorAverage = 0.0D;
        samples = 0L;
    }

    public static String status() {
        return "samples=" + samples + ", gain=" + String.format(java.util.Locale.ROOT, "%.3f", gain)
                + ", damping=" + String.format(java.util.Locale.ROOT, "%.3f", damping);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
