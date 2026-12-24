package com.necrozd.client.neural;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * RAM-only neural rotation training. The training actor is a local ClientWorld
 * entity only; it is never registered with the network handler or sent to a server.
 */
public final class NeuroTrainingManager {
    private static final int BOT_ID = -731942;
    private static final Map<String, Profile> PROFILES = new LinkedHashMap<>();
    private static String activeProfile = "default";
    private static String trainingProfile;
    private static OtherClientPlayerEntity bot;
    private static long tick;
    private static long attackTicks;
    private static double yawTravel;
    private static double pitchTravel;
    private static double acceleration;
    private static double previousYawDelta;
    private static double previousPitchDelta;
    private static double gcdHits;
    private static double gcdSamples;
    private static float previousYaw;
    private static float previousPitch;
    private static boolean previousAttack;
    private static double orbit;

    static {
        PROFILES.put("default", new Profile(0, 0.28D, 0.42D, 0.0D, 0.0D));
    }

    private NeuroTrainingManager() {}

    public static boolean create(String rawName) {
        String name = normalize(rawName);
        if (!valid(name) || PROFILES.containsKey(name)) return false;
        PROFILES.put(name, new Profile(0, 0.28D, 0.42D, 0.0D, 0.0D));
        return true;
    }

    public static boolean start(String rawName, MinecraftClient client) {
        String name = normalize(rawName);
        if (trainingProfile != null) {
            stop(client);
            return false;
        }
        if (!PROFILES.containsKey(name) || client == null || client.player == null
                || !(client.world instanceof ClientWorld world)) return false;
        trainingProfile = name;
        tick = attackTicks = 0L;
        yawTravel = pitchTravel = acceleration = gcdHits = gcdSamples = 0.0D;
        previousYawDelta = previousPitchDelta = 0.0D;
        previousYaw = client.player.getYaw();
        previousPitch = client.player.getPitch();
        previousAttack = false;
        orbit = 0.0D;
        bot = new OtherClientPlayerEntity(world, client.player.getGameProfile());
        bot.setId(BOT_ID);
        bot.setCustomName(net.minecraft.text.Text.literal("NEURO TRAINER"));
        bot.setCustomNameVisible(true);
        bot.setPosition(client.player.getX() + 2.8D, client.player.getY(), client.player.getZ());
        world.addEntity(bot);
        return true;
    }

    /** Called once per END_CLIENT_TICK; fixed-size primitive statistics only. */
    public static void tick(MinecraftClient client) {
        if (trainingProfile == null) return;
        if (client == null || client.player == null || client.world == null
                || client.currentScreen != null || bot == null || bot.getWorld() != client.world) {
            stop(client);
            return;
        }
        tick++;
        orbit += 0.045D;
        double radius = 2.7D + Math.sin(orbit * 0.37D) * 0.42D;
        double height = Math.sin(orbit * 0.61D) * 0.48D;
        double x = client.player.getX() + Math.cos(orbit) * radius;
        double z = client.player.getZ() + Math.sin(orbit) * radius;
        double y = client.player.getY() + height;
        bot.setPosition(x, y, z);
        float botYaw = (float) (Math.toDegrees(orbit + Math.PI) - 90.0D);
        bot.setYaw(botYaw);
        bot.setPitch((float) (Math.sin(orbit * 0.8D) * 9.0D));

        float yawDelta = MathHelper.wrapDegrees(client.player.getYaw() - previousYaw);
        float pitchDelta = client.player.getPitch() - previousPitch;
        yawTravel += Math.abs(yawDelta);
        pitchTravel += Math.abs(pitchDelta);
        acceleration += Math.abs(yawDelta - previousYawDelta) + Math.abs(pitchDelta - previousPitchDelta);
        double sensitivity = client.options.getMouseSensitivity().getValue().doubleValue();
        double f = sensitivity * 0.6D + 0.2D;
        double gcd = f * f * f * 1.2D;
        if (Math.abs(yawDelta) > 0.0001D || Math.abs(pitchDelta) > 0.0001D) {
            gcdSamples++;
            if (gcd > 0.0D && nearMultiple(yawDelta, gcd) && nearMultiple(pitchDelta, gcd)) gcdHits++;
        }
        boolean attack = client.options.attackKey.isPressed();
        if (attack && !previousAttack) attackTicks++;
        previousAttack = attack;
        previousYawDelta = yawDelta;
        previousPitchDelta = pitchDelta;
        previousYaw = client.player.getYaw();
        previousPitch = client.player.getPitch();
    }

    public static void stop(MinecraftClient client) {
        if (trainingProfile == null && bot == null) return;
        if (bot != null) {
            try {
                if (client != null && client.world != null && bot.getWorld() == client.world) {
                    client.world.removeEntity(bot.getId(), net.minecraft.entity.Entity.RemovalReason.DISCARDED);
                }
            } catch (RuntimeException ignored) {
                // World teardown can race disconnect; clearing the reference is still mandatory.
            }
        }
        bot = null;
        if (trainingProfile != null) {
            double avgAcceleration = tick == 0 ? 0.0D : acceleration / tick;
            double gcdAccuracy = gcdSamples == 0 ? 0.0D : gcdHits / gcdSamples;
            double learnedGain = clamp(0.20D + Math.min(0.18D, avgAcceleration * 0.002D), 0.12D, 0.42D);
            double learnedDamping = clamp(0.54D - Math.min(0.22D, gcdAccuracy * 0.18D), 0.28D, 0.62D);
            double averageSpeed = tick == 0 ? 0.0D : (yawTravel + pitchTravel) / tick;
            PROFILES.put(trainingProfile, new Profile(tick, learnedGain, learnedDamping, gcdAccuracy, averageSpeed));
            activeProfile = trainingProfile;
        }
        trainingProfile = null;
        previousAttack = false;
    }

    public static void panicReset() {
        stop(MinecraftClient.getInstance());
        activeProfile = "default";
        PROFILES.entrySet().removeIf(entry -> !entry.getKey().equals("default"));
    }

    public static boolean delete(String rawName) {
        String name = normalize(rawName);
        if ("default".equals(name) || !PROFILES.containsKey(name)) return false;
        if (name.equals(trainingProfile)) stop(MinecraftClient.getInstance());
        PROFILES.remove(name);
        if (name.equals(activeProfile)) activeProfile = "default";
        return true;
    }

    public static boolean select(String rawName) {
        String name = normalize(rawName);
        if (!PROFILES.containsKey(name)) return false;
        activeProfile = name;
        return true;
    }

    public static String activeProfile() { return activeProfile; }
    public static boolean isTraining() { return trainingProfile != null; }
    public static String trainingName() { return trainingProfile; }
    public static String list() {
        StringBuilder out = new StringBuilder();
        for (String name : PROFILES.keySet()) {
            if (out.length() > 0) out.append(", ");
            if (name.equals(activeProfile)) out.append('[').append(name).append(']');
            else out.append(name);
        }
        return out.toString();
    }
    public static String info(String rawName) {
        Profile p = PROFILES.get(normalize(rawName));
        if (p == null) return null;
        return normalize(rawName) + ": ticks=" + p.ticks + ", speed="
                + String.format(Locale.ROOT, "%.2f°/tick", p.averageSpeed) + ", gain="
                + String.format(Locale.ROOT, "%.3f", p.gain) + ", damping="
                + String.format(Locale.ROOT, "%.3f", p.damping) + ", GCD="
                + String.format(Locale.ROOT, "%.1f%%", p.gcdAccuracy * 100.0D);
    }
    public static double gain() { Profile p = PROFILES.get(activeProfile); return p == null ? 0.28D : p.gain; }
    public static double damping() { Profile p = PROFILES.get(activeProfile); return p == null ? 0.42D : p.damping; }

    private static boolean nearMultiple(double value, double gcd) {
        double multiple = Math.rint(value / gcd) * gcd;
        return Math.abs(value - multiple) < 0.0005D;
    }
    private static String normalize(String value) {
        if (value == null) return "";
        return value.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "_");
    }
    private static boolean valid(String name) {
        return !name.isEmpty() && name.length() <= 24 && name.matches("[a-z0-9_-]+");
    }
    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
    private record Profile(long ticks, double gain, double damping, double gcdAccuracy, double averageSpeed) {}
}
