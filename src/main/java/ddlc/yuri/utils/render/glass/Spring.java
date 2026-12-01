package ddlc.yuri.utils.render.glass;

/**
 * Frame-rate independent damped spring. The kit's motion curves map to damping ratios:
 * {@link #spring()} = cubic-bezier(.34,1.56,.64,1) (small overshoot), {@link #goo()} = the liquid
 * wobble after a press, {@link #settle()} = no overshoot.
 */
public final class Spring {
    public float value;
    public float velocity;
    private final float stiffness;
    private final float damping;
    private long last = -1L;

    public Spring(float initial, float stiffness, float dampingRatio) {
        this.value = initial;
        this.stiffness = stiffness;
        this.damping = 2f * (float)Math.sqrt(stiffness) * dampingRatio;
    }

    public static Spring spring() {
        return new Spring(0f, 320f, 0.55f);
    }

    public static Spring goo() {
        return new Spring(1f, 520f, 0.28f);
    }

    public static Spring settle() {
        return new Spring(0f, 260f, 1.0f);
    }

    public Spring snap(float v) {
        this.value = v;
        this.velocity = 0f;
        this.last = System.nanoTime();
        return this;
    }

    public float update(float target) {
        long now = System.nanoTime();
        if (this.last < 0L) {
            this.last = now;
            return this.value;
        }
        float dt = Math.min(0.1f, (now - this.last) / 1.0E9f);
        this.last = now;
        int steps = Math.max(1, (int)Math.ceil(dt / 0.004f));
        float h = dt / steps;
        for (int i = 0; i < steps; ++i) {
            float accel = this.stiffness * (target - this.value) - this.damping * this.velocity;
            this.velocity += accel * h;
            this.value += this.velocity * h;
        }
        if (Math.abs(target - this.value) < 0.0005f && Math.abs(this.velocity) < 0.0005f) {
            this.value = target;
            this.velocity = 0f;
        }
        return this.value;
    }

    public boolean settled(float target) {
        return this.value == target && this.velocity == 0f;
    }
}
