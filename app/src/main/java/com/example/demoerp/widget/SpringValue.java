package com.example.demoerp.widget;

/**
 * Solusi analitik eksak pegas teredam (underdamped spring) per frame.
 */
public class SpringValue {

    private float value;
    private float velocity;
    private float target;
    private float omega;
    private float zeta;

    public SpringValue(float initialValue, float omega, float zeta) {
        this.value = initialValue;
        this.target = initialValue;
        this.velocity = 0f;
        this.omega = omega;
        this.zeta = zeta;
    }

    public void setParams(float omega, float zeta) {
        this.omega = omega;
        this.zeta = zeta;
    }

    public void setTarget(float target) {
        this.target = target;
    }

    public void snapTo(float targetValue) {
        this.value = targetValue;
        this.target = targetValue;
        this.velocity = 0f;
    }

    /**
     * Update posisi dan kecepatan untuk selang waktu dt (detik).
     *
     * @return true jika pegas sudah diam dan di-snap ke target.
     */
    public boolean step(float dtSeconds) {
        float dt = Math.max(0f, Math.min(0.064f, dtSeconds));
        if (dt == 0f) {
            return isSettled();
        }

        double w = omega;
        double z = zeta;
        double x = value - target;
        double wd = w * Math.sqrt(Math.max(1e-6, 1.0 - z * z));
        double e = Math.exp(-z * w * dt);
        double b = (velocity + z * w * x) / wd;
        double c = Math.cos(wd * dt);
        double n = Math.sin(wd * dt);

        value = (float) (target + e * (x * c + b * n));
        velocity = (float) (e * ((b * wd - z * w * x) * c - (x * wd + z * w * b) * n));

        if (isSettled()) {
            value = target;
            velocity = 0f;
            return true;
        }
        return false;
    }

    public boolean isSettled() {
        return Math.abs(value - target) < 0.001f && Math.abs(velocity) < 0.01f;
    }

    public float getValue() {
        return value;
    }

    public float getVelocity() {
        return velocity;
    }

    public float getTarget() {
        return target;
    }
}
