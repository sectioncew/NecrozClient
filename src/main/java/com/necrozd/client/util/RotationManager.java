package com.necrozd.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;

/** Allocation-free camera and server rotation state. */
public final class RotationManager {
    private static volatile boolean active;
    private static volatile boolean silent;
    private static volatile float targetYaw;
    private static volatile float targetPitch;
    private static volatile float speedDegPerTick = 35.0F;
    private static volatile String mode = "Smooth";
    private static volatile String movementFixMode = "Silent";

    private static volatile float cameraYaw;
    private static volatile float cameraPitch;
    private static volatile float packetYaw;
    private static volatile float packetPitch;
    private static float visualYaw;
    private static float visualPitch;
    private static boolean initialized;
    private static boolean packetInitialized;
    private static boolean returning;
    private static volatile int activePriority = Integer.MIN_VALUE;
    private static long lastNanos;

    private RotationManager() {
    }

    public static synchronized void request(float yaw, float pitch, float speed,
                                             boolean silentMode, String modeName) {
        request(yaw, pitch, speed, silentMode, modeName, 0);
    }

    public static synchronized void request(float yaw, float pitch, float speed,
                                             boolean silentMode, String modeName, int priority) {
        if (active && priority < activePriority) return;
        activePriority = priority;
        MinecraftClient client = MinecraftClient.getInstance();
        if (!packetInitialized && client != null && client.player != null) {
            packetYaw = client.player.getYaw();
            packetPitch = client.player.getPitch();
            packetInitialized = true;
        }
        targetYaw = yaw;
        targetPitch = MathHelper.clamp(pitch, -90.0F, 90.0F);
        speedDegPerTick = Math.max(1.0F, speed);
        silent = silentMode;
        mode = modeName == null ? "Smooth" : modeName;
        active = true;
        returning = false;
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
        returning = returning || (active && silent && packetInitialized);
        active = false;
        silent = false;
        activePriority = Integer.MIN_VALUE;
        lastNanos = 0L;
    }

    public static synchronized void reset() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null && client.world != null) {
            visualYaw = client.player.getYaw();
            visualPitch = client.player.getPitch();
            packetYaw = visualYaw;
            packetPitch = visualPitch;
            initialized = true;
            packetInitialized = true;
        } else {
            visualYaw = 0.0F;
            visualPitch = 0.0F;
            packetYaw = 0.0F;
            packetPitch = 0.0F;
            initialized = false;
            packetInitialized = false;
        }
        cameraYaw = visualYaw;
        cameraPitch = visualPitch;
        active = false;
        silent = false;
        returning = false;
        activePriority = Integer.MIN_VALUE;
        targetYaw = 0.0F;
        targetPitch = 0.0F;
        speedDegPerTick = 35.0F;
        mode = "Smooth";
        movementFixMode = "Off";
        lastNanos = 0L;
    }

    public static void setMovementFixMode(String value) {
        movementFixMode = value == null ? "Off" : value;
    }

    /** Rotates keyboard input into the server-facing yaw basis without allocating. */
    public static void correctMovement(net.minecraft.client.input.Input input, float cameraYaw) {
        if (input == null || !active || !silent || "Off".equalsIgnoreCase(movementFixMode)) return;
        float delta = MathHelper.wrapDegrees(cameraYaw - serverYawOr(cameraYaw));
        if ("Focused".equalsIgnoreCase(movementFixMode) && Math.abs(delta) > 90.0F) return;
        float radians = delta * 0.017453292F;
        float sin = (float) Math.sin(radians);
        float cos = (float) Math.cos(radians);
        float forward = input.movementForward;
        float sideways = input.movementSideways;
        float correctedForward = forward * cos + sideways * sin;
        float correctedSideways = sideways * cos - forward * sin;
        if ("Strict".equalsIgnoreCase(movementFixMode)) {
            // Strict MoveFix keeps the eight discrete WASD directions expected by
            // vanilla input while rotating them into the server-facing yaw basis.
            input.movementForward = Math.max(-1.0F, Math.min(1.0F, Math.round(correctedForward)));
            input.movementSideways = Math.max(-1.0F, Math.min(1.0F, Math.round(correctedSideways)));
        } else {
            input.movementForward = correctedForward;
            input.movementSideways = correctedSideways;
        }
    }

    public static boolean isActive() {
        return active && !silent;
    }

    /** Called at the head of ClientPlayerEntity#sendMovementPackets. */
    public static synchronized boolean preparePacketRotation(float cameraBaseYaw, float cameraBasePitch) {
        if ((!active && !returning) || (active && !silent)) return false;
        if (!packetInitialized) {
            packetYaw = cameraBaseYaw;
            packetPitch = cameraBasePitch;
            packetInitialized = true;
        }

        float destinationYaw = active && silent ? targetYaw : cameraBaseYaw;
        float destinationPitch = active && silent ? targetPitch : cameraBasePitch;
        long now = System.nanoTime();
        if (lastNanos == 0L) lastNanos = now;
        float deltaSeconds = MathHelper.clamp((now - lastNanos) / 1_000_000_000.0F,
                1.0F / 240.0F, 0.1F);
        lastNanos = now;
        stepPacket(destinationYaw, destinationPitch, speedDegPerTick, mode, deltaSeconds);
        if (returning && Math.abs(MathHelper.wrapDegrees(destinationYaw - packetYaw)) < 0.35F
                && Math.abs(destinationPitch - packetPitch) < 0.35F) {
            packetYaw = cameraBaseYaw;
            packetPitch = cameraBasePitch;
            returning = false;
            lastNanos = 0L;
            return false;
        }
        return true;
    }

    public static synchronized float serverYawOr(float fallback) {
        return packetInitialized ? packetYaw : fallback;
    }

    public static synchronized float serverPitchOr(float fallback) {
        return packetInitialized ? packetPitch : fallback;
    }

    public static float serverYaw() {
        return packetYaw;
    }

    public static float serverPitch() {
        return packetPitch;
    }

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
        float deltaSeconds = MathHelper.clamp((now - lastNanos) / 1_000_000_000.0F,
                1.0F / 240.0F, 0.1F);
        lastNanos = now;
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

    private static void stepPacket(float destinationYaw, float destinationPitch,
                                   float speed, String modeName, float deltaSeconds) {
        float yawDelta = MathHelper.wrapDegrees(destinationYaw - packetYaw);
        float pitchDelta = MathHelper.clamp(destinationPitch, -90.0F, 90.0F) - packetPitch;
        float maxStep = Math.min(90.0F, speed * 20.0F * deltaSeconds);
        if ("Snap".equals(modeName)) {
            packetYaw += quantizeMouseGrid(MathHelper.clamp(yawDelta, -maxStep, maxStep));
            packetPitch = MathHelper.clamp(packetPitch
                    + quantizeMouseGrid(MathHelper.clamp(pitchDelta, -maxStep, maxStep)), -90.0F, 90.0F);
            return;
        }
        float progress = MathHelper.clamp(deltaSeconds * 8.0F, 0.0F, 1.0F);
        float ease = 1.0F - (1.0F - progress) * (1.0F - progress) * (1.0F - progress);
        float yawLimit = Math.min(maxStep, Math.abs(yawDelta) * ease);
        float pitchLimit = Math.min(maxStep, Math.abs(pitchDelta) * ease);
        packetYaw += quantizeMouseGrid(MathHelper.clamp(yawDelta, -yawLimit, yawLimit));
        packetPitch = MathHelper.clamp(packetPitch
                + quantizeMouseGrid(MathHelper.clamp(pitchDelta, -pitchLimit, pitchLimit)), -90.0F, 90.0F);
    }

    /** Quantizes packet rotations to the same angular quantum as vanilla mouse input. */
    private static float quantizeMouseGrid(float angle) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.options == null) return angle;
        float sensitivity = client.options.getMouseSensitivity().getValue().floatValue();
        float f = sensitivity * 0.6F + 0.2F;
        float quantum = f * f * f * 1.2F;
        if (!(quantum > 0.0F) || !Float.isFinite(quantum)) return angle;
        // Floor to the mouse grid: rounding could exceed the per-tick turn budget.
        return Math.copySign((float) Math.floor(Math.abs(angle) / quantum) * quantum, angle);
    }

    private static void step(float destinationYaw, float destinationPitch,
                             float speedPerTick, String modeName, float deltaSeconds) {
        float yawDelta = MathHelper.wrapDegrees(destinationYaw - visualYaw);
        float pitchDelta = MathHelper.clamp(destinationPitch, -90.0F, 90.0F) - visualPitch;
        float maxStep = Math.min(90.0F, speedPerTick * 20.0F * deltaSeconds);
        float normalizedTime = MathHelper.clamp(deltaSeconds * 8.0F, 0.0F, 1.0F);
        float ease = 1.0F - (1.0F - normalizedTime) * (1.0F - normalizedTime)
                * (1.0F - normalizedTime);
        float yawLimit = Math.min(maxStep, Math.abs(yawDelta) * ease);
        float pitchLimit = Math.min(maxStep, Math.abs(pitchDelta) * ease);
        visualYaw += quantizeMouseGrid(MathHelper.clamp(yawDelta, -yawLimit, yawLimit));
        visualPitch = MathHelper.clamp(visualPitch
                + quantizeMouseGrid(MathHelper.clamp(pitchDelta, -pitchLimit, pitchLimit)), -90.0F, 90.0F);
    }
}
