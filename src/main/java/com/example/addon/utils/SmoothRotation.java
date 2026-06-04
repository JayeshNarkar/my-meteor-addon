package com.example.addon.utils;

import net.minecraft.client.MinecraftClient;

public class SmoothRotation {
    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private float startYaw, startPitch;
    private float targetYaw, targetPitch;
    private int totalSteps;
    private int currentStep;
    private boolean active = false;
    private Runnable onComplete;

    // natural human jitter amount
    private static final float JITTER = 0.3f;
    private static final java.util.Random random = new java.util.Random();

    public void rotateTo(float yaw, float pitch, int steps, Runnable onComplete) {
        if (mc.player == null) return;

        this.startYaw = mc.player.getYaw();
        this.startPitch = mc.player.getPitch();
        this.targetYaw = normalizeAngle(yaw);
        this.targetPitch = Math.max(-90, Math.min(90, pitch));
        this.totalSteps = steps;
        this.currentStep = 0;
        this.active = true;
        this.onComplete = onComplete;
    }

    public void rotateTo(float yaw, float pitch, int steps) {
        rotateTo(yaw, pitch, steps, null);
    }

    // call this every tick from your module
    public void tick() {
        if (!active || mc.player == null) return;

        currentStep++;
        float t = (float) currentStep / totalSteps;

        // smoothstep easing: feels more human than linear
        t = t * t * (3 - 2 * t);

        // add tiny random jitter like a real human hand
        float jitterYaw = (random.nextFloat() - 0.5f) * JITTER * (1 - t); // jitter reduces near target
        float jitterPitch = (random.nextFloat() - 0.5f) * JITTER * (1 - t);

        float yawDiff = shortestAngleDiff(startYaw, targetYaw);
        float interpYaw = startYaw + (yawDiff * t) + jitterYaw;
        float interpPitch = startPitch + ((targetPitch - startPitch) * t) + jitterPitch;

        mc.player.setYaw(interpYaw);
        mc.player.setPitch(interpPitch);

        if (currentStep >= totalSteps) {
            // snap exactly to target at the end, no jitter
            mc.player.setYaw(targetYaw);
            mc.player.setPitch(targetPitch);
            active = false;
            if (onComplete != null) onComplete.run();
        }
    }

    public boolean isActive() {
        return active;
    }

    public void lookAt(double x, double y, double z, int steps, Runnable onComplete) {
        if (mc.player == null) return;
        double dx = x - mc.player.getX();
        double dy = y - mc.player.getEyeY();
        double dz = z - mc.player.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(Math.atan2(-dy, horizontal));
        rotateTo(yaw, pitch, steps, onComplete);
    }

    public void lookAt(double x, double y, double z, int steps) {
        lookAt(x, y, z, steps, null);
    }

    private float normalizeAngle(float angle) {
        while (angle > 180) angle -= 360;
        while (angle < -180) angle += 360;
        return angle;
    }

    private float shortestAngleDiff(float from, float to) {
        float diff = normalizeAngle(to - from);
        if (diff > 180) diff -= 360;
        if (diff < -180) diff += 360;
        return diff;
    }
}
