package com.necrozd.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

/**
 * Visual rotation helper for ghost combat modules.
 * All state is reusable; the render hot path does not allocate temporary arrays.
 */
public final class RotationManager {

    private static volatile boolean active;
    private static volatile boolean silent;
    private static volatile float targetYaw;
    private static volatile float targetPitch;
    private static volatile float speedDegPerTick = 35.0F;
    private static volatile String mode = "Smooth";

    private static volatile float cameraYaw;
    private static volatile float cameraPitch;
    private static float visualYaw;
    private static float visualPitch;
    private static boolean initialized;
    private static long lastNanos;

    private RotationManager() {
    }

    public static synchronized void request(float yaw, float pitch, float speed,
                                             boolean silentMode, String modeName) {
        targetYaw = yaw;
        targetPitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
        speedDegPerTick = Math.max(1.0F, speed);
        silent = silentMode;
        mode = modeName == null ? "Smooth" : modeName;
        active = true;
        ensureInitialized();
    }

    public static synchronized void update(float targetYawDeg, float targetPitchDeg) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) {
            reset();
            return;
        }
        ensureInitialized(client.player.getYaw(), client.player.getPitch());
        step(targetYawDeg, targetPitchDeg, 35.0F, "Smooth", 1.0F / 20.0F);
        client.player.setYaw(visualYaw);
        client.player.setPitch(visualPitch);
    }

    public static synchronized void clearTarget() {
        active = false;
        silent = false;
        targetYaw = 0.0F;
        targetPitch = 0.0F;
        lastNanos = 0L;
    }

    public static synchronized void reset() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null && client.world != null) {
            visualYaw = client.player.getYaw();
            visualPitch = client.player.getPitch();
            initialized = true;
        } else {
            visualYaw = 0.0F;
            visualPitch = 0.0F;
            initialized = false;
        }
        cameraYaw = visualYaw;
        cameraPitch = visualPitch;
        clearTarget();
        speedDegPerTick = 35.0F;
        mode = "Smooth";
    }

    public static boolean isActive() {
        return active && !silent;
    }

    /**
     * Updates the cached camera rotation. The caller applies it through Camera#setRotation.
     *
     * @return true when the camera should use the cached rotation
     */
    public static synchronized boolean updateCameraRotation(float currentYaw, float currentPitch) {
        if (!active || silent) {
            lastNanos = 0L;
            if (!active) {
                visualYaw = currentYaw;
                visualPitch = currentPitch;
                initialized = true;
            }
            cameraYaw = currentYaw;
            cameraPitch = currentPitch;
            return false;
        }

        ensureInitialized(currentYaw, currentPitch);
        long now = System.nanoTime();
        if (lastNanos == 0L) lastNanos = now;
        float deltaSeconds = (now - lastNanos) / 1_000_000_000.0F;
        lastNanos = now;
        deltaSeconds = MathHelper.clamp(deltaSeconds, 1.0F / 240.0F, 0.1F);

        step(targetYaw, targetPitch, speedDegPerTick, mode, deltaSeconds);
        cameraYaw = visualYaw;
        cameraPitch = visualPitch;
        return true;
    }

    public static float cameraYaw() {
        return cameraYaw;
    }

    public static float cameraPitch() {
        return cameraPitch;
    }

    private static void ensureInitialized() {
        if (initialized) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null && client.world != null) {
            ensureInitialized(client.player.getYaw(), client.player.getPitch());
        }
    }

    private static void ensureInitialized(float yaw, float pitch) {
        if (initialized) return;
        visualYaw = yaw;
        visualPitch = pitch;
        initialized = true;
    }

    private static void step(float destinationYaw, float destinationPitch,
                             float speedPerTick, String modeName, float deltaSeconds) {
        float yawDelta = MathHelper.wrapDegrees(destinationYaw - visualYaw);
        float pitchDelta = MathHelper.clamp(destinationPitch, -90.0F, 90.0F) - visualPitch;

        if ("Snap".equals(modeName)) {
            visualYaw = destinationYaw;
            visualPitch = MathHelper.clamp(destinationPitch, -90.0F, 90.0F);
            return;
        }

        float maxStep = speedPerTick * 20.0F * deltaSeconds;
        float adaptive = MathHelper.clamp(Math.abs(yawDelta) * 8.0F * deltaSeconds, 0.0F, maxStep);
        float yawLimit = Math.max(maxStep, adaptive);
        float pitchLimit = Math.max(maxStep * 0.85F, Math.abs(pitchDelta) * 8.0F * deltaSeconds);

        visualYaw += MathHelper.clamp(yawDelta, -yawLimit, yawLimit);
        visualPitch = MathHelper.clamp(
                visualPitch + MathHelper.clamp(pitchDelta, -pitchLimit, pitchLimit),
                -90.0F, 90.0F);
    }
}
