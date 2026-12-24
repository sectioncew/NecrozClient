package com.necrozd.client.util;

/**
 * Frame-rate independent damped spring for UI motion.
 *
 * The integrator uses bounded semi-implicit Euler substeps. It performs no
 * allocations and is intended to be updated once per rendered frame.
 */
public final class SpringAnimation {
    private static final float MAX_FRAME_DELTA = 0.05F;
    private static final float MAX_STEP = 1.0F / 120.0F;
    private static final float SETTLE_EPSILON = 0.0005F;

    private float value;
    private float velocity;
    private float target;
    private float stiffness;
    private float damping;

    public SpringAnimation(float initialValue) {
        this(initialValue, 190.0F, 25.0F);
    }

    public SpringAnimation(float initialValue, float stiffness, float damping) {
        this.value = initialValue;
        this.target = initialValue;
        setPhysics(stiffness, damping);
    }

    public void setPhysics(float stiffness, float damping) {
        this.stiffness = Math.max(0.01F, stiffness);
        this.damping = Math.max(0.01F, damping);
    }

    public void setTarget(float target) {
        if (Float.isFinite(target)) this.target = target;
    }

    public float update(float deltaSeconds) {
        if (!Float.isFinite(deltaSeconds) || deltaSeconds <= 0.0F) return value;
        float remaining = Math.min(MAX_FRAME_DELTA, deltaSeconds);
        while (remaining > 0.0F) {
            float step = Math.min(MAX_STEP, remaining);
            float acceleration = (target - value) * stiffness - velocity * damping;
            velocity += acceleration * step;
            value += velocity * step;
            remaining -= step;
        }
        if (Math.abs(target - value) < SETTLE_EPSILON && Math.abs(velocity) < SETTLE_EPSILON) {
            value = target;
            velocity = 0.0F;
        }
        return value;
    }

    public void snap(float value) {
        this.value = value;
        this.target = value;
        this.velocity = 0.0F;
    }

    public float value() { return value; }
    public float target() { return target; }
    public float velocity() { return velocity; }
    public boolean isSettled() {
        return Math.abs(target - value) < SETTLE_EPSILON
                && Math.abs(velocity) < SETTLE_EPSILON;
    }
}
