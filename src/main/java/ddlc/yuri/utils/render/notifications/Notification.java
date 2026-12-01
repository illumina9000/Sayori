/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  lombok.Generated
 */
package ddlc.yuri.utils.render.notifications;

import ddlc.yuri.utils.client.TimerUtils;
import lombok.Generated;
import net.minecraft.util.MathHelper;

public final class Notification {
    private final String message;
    final TimerUtils timer = new TimerUtils();
    boolean extending;
    boolean initialized;
    boolean entering = true;
    boolean exiting;
    public final int delay;
    private String callReason;
    public double x;
    public double y;
    /** Spring velocity for the glass toast slide (units/s). */
    public double vy;

    public Notification(String message, int delay) {
        this.message = message;
        this.x = 0.0;
        this.y = 0.0;
        this.delay = delay;
        this.extending = false;
    }

    public Notification(String callReason, String message, int delay) {
        this.message = message;
        this.x = 0.0;
        this.y = 0.0;
        this.delay = delay;
        this.extending = false;
        this.callReason = callReason;
    }

    public String getMessage() {
        return this.message;
    }

    public TimerUtils getTimer() {
        return this.timer;
    }

    public int getDelay() {
        return this.delay;
    }

    public double getX() {
        return this.x;
    }

    public double getY() {
        return this.y;
    }

    public boolean isExtending() {
        return this.extending;
    }

    public boolean isEntering() {
        return this.entering;
    }

    public boolean isExiting() {
        return this.exiting;
    }

    public boolean isInitialized() {
        return this.initialized;
    }

    public void setInitialized(boolean initialized) {
        this.initialized = initialized;
    }

    public void setEntering(boolean entering) {
        this.entering = entering;
    }

    public void setExiting(boolean exiting) {
        this.exiting = exiting;
    }

    public double getCount() {
        return MathHelper.clamp_float(System.currentTimeMillis() - this.getTimer().getTime(), 0.0f, this.getDelay());
    }

    public String getCallReason() {
        return this.callReason;
    }

    @Generated
    public void setExtending(boolean extending) {
        this.extending = extending;
    }

    @Generated
    public void setX(double x) {
        this.x = x;
    }

    @Generated
    public void setY(double y) {
        this.y = y;
    }
}

