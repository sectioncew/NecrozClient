package com.necrozd.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

/**
 * Visual rotation helper for ghost combat modules.
 *
 * <p>Modules request a target yaw/pitch. The camera mixin applies smoothed rotation
 * per-frame (real FPS) so movement looks natural. "Silent" mode keeps the camera
 * unchanged but still tracks target state for modules.</p>
 */
public final class RotationManager {

    private static volatile boolean active;
    private static volatile boolean silent;
    private static volatile float targetYaw;
    private static volatile float targetPitch;
    private static volatile float speedDegPerTick = 35.0f;
    private static volatile String mode = "Smooth";

    private static float visualYaw;
    private static float visualPitch;
    private static boolean initialized;
    private static long lastNanos;

    private RotationManager() {
    }

    /** Request visual rotation toward target. */
    public static synchronized void request(float yaw, float pitch, float speed, boolean silentMode, String modeName) {
        targetYaw = yaw;
        targetPitch = MathHelper.clamp(pitch, -90.0f, 90.0f);
        speedDegPerTick = Math.max(1.0f, speed);
        silent = silentMode;
        mode = modeName == null ? "Smooth" : modeName;
        active = true;
        ensureInitialized();
    }

    /** Legacy API used by older modules: smooth toward target on player (no camera-mixin activation). */
    public static void update(float targetYawDeg, float targetPitchDeg) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        ensureInitialized(mc.player.getYaw(), mc.player.getPitch());
        float[] next = step(visualYaw, visualPitch, targetYawDeg, targetPitchDeg, 35.0f, "Smooth", 1.0f / 20.0f);
        visualYaw = next[0];
        visualPitch = next[1];
        mc.player.setYaw(visualYaw);
        mc.player.setPitch(visualPitch);
    }

    public static synchronized void clearTarget() {
        active = false;
        silent = false;
    }

    public static synchronized void reset() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            visualYaw = mc.player.getYaw();
            visualPitch = mc.player.getPitch();
            initialized = true;
        } else {
            initialized = false;
        }
        active = false;
        silent = false;
        lastNanos = 0L;
    }

    public static synchronized boolean isActive() {
        return active && !silent;
    }

    /**
     * Called from Camera mixin every frame. Returns smoothed rotation to apply, or null.
     */
    public static synchronized float[] getCameraRotation(float cameraYaw, float cameraPitch) {
        if (!active || silent) {
            lastNanos = System.nanoTime();
            // Keep visual state synced when inactive so re-activation doesn't jump from old value.
            if (!active) {
                visualYaw = cameraYaw;
                visualPitch = cameraPitch;
                initialized = true;
            }
            return null;
        }
        ensureInitialized(cameraYaw, cameraPitch);

        long now = System.nanoTime();
        if (lastNanos == 0L) lastNanos = now;
        float dt = (now - lastNanos) / 1_000_000_000.0f;
        lastNanos = now;
        // Clamp delta to avoid huge jumps after pauses; also keeps behavior stable on low FPS.
        dt = MathHelper.clamp(dt, 1.0f / 240.0f, 0.1f);

        // If camera was changed externally (player moved mouse), follow it as base.
        // We only take over while active.
        float[] next = step(visualYaw, visualPitch, targetYaw, targetPitch, speedDegPerTick, mode, dt);
        visualYaw = next[0];
        visualPitch = next[1];
        return new float[] { visualYaw, visualPitch };
    }

    private static void ensureInitialized() {
        if (initialized) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            visualYaw = mc.player.getYaw();
            visualPitch = mc.player.getPitch();
            initialized = true;
        }
    }

    private static void ensureInitialized(float yaw, float pitch) {
        if (!initialized) {
            visualYaw = yaw;
            visualPitch = pitch;
            initialized = true;
        }
    }

    private static float[] step(float curYaw, float curPitch, float dstYaw, float dstPitch,
                                float speedPerTick, String modeName, float dtSeconds) {
        float yawDelta = MathHelper.wrapDegrees(dstYaw - curYaw);
        float pitchDelta = MathHelper.clamp(dstPitch, -90.0f, 90.0f) - curPitch;

        if ("Snap".equals(modeName)) {
            return new float[] { dstYaw, MathHelper.clamp(dstPitch, -90.0f, 90.0f) };
        }

        // speedDegPerTick is configured as degrees per tick; convert to per-second and apply dt.
        // This makes smoothing FPS-independent / real-time.
        float perSecond = speedPerTick * 20.0f;
        // For smoother feel, ease by remaining distance but cap by max speed.
        float maxStep = perSecond * dtSeconds;
        // A bit of adaptive smoothing to avoid robotic constant-speed turns.
        float adaptive = MathHelper.clamp(Math.abs(yawDelta) * 8.0f * dtSeconds, 0.0f, maxStep);
        float yawStep = MathHelper.clamp(yawDelta, -Math.max(maxStep, adaptive), Math.max(maxStep, adaptive));
        float pitchMax = Math.max(maxStep * 0.85f, Math.abs(pitchDelta) * 8.0f * dtSeconds);
        float pitchStep = MathHelper.clamp(pitchDelta, -pitchMax, pitchMax);

        float nextYaw = curYaw + yawStep;
        float nextPitch = MathHelper.clamp(curPitch + pitchStep, -90.0f, 90.0f);
        return new float[] { nextYaw, nextPitch };
    }
}
