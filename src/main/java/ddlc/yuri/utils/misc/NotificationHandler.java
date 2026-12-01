/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  lombok.NonNull
 */
package ddlc.yuri.utils.misc;

import ddlc.yuri.modules.impl.render.ClickGUIModule;
import ddlc.yuri.utils.render.notifications.Notification;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.annotation.Nullable;
import lombok.NonNull;

public class NotificationHandler {
    private final int DEFAULT_DELAY = 2000;
    private static final double ROW_SPACING = 4.0;
    private static final double ROW_HEIGHT = 28.0;
    private static final double ANIMATION_SPEED = 5.0;
    private static final double EXIT_ANIMATION_SPEED = 3.0;
    private final List<Notification> NOTIFICATIONS = new CopyOnWriteArrayList<Notification>();
    private long lastTime = System.currentTimeMillis();

    public void update() {
        long currentTime = System.currentTimeMillis();
        double delta = (double)(currentTime - this.lastTime) / 1000.0;
        this.lastTime = currentTime;
        if (delta <= 0.0) {
            delta = 0.001;
        } else if (delta > 0.05) {
            delta = 0.05;
        }
        double animation = 1.0 - Math.exp(-5.0 * delta);
        double exitAnimation = 1.0 - Math.exp(-3.0 * delta);
        double currentY = 2.0;
        for (int index = 0; index < this.NOTIFICATIONS.size(); ++index) {
            double targetY;
            Notification notification = this.NOTIFICATIONS.get(index);
            if (!notification.isInitialized()) {
                notification.setInitialized(true);
                notification.setY(-38.0);
                notification.getTimer().reset();
            }
            if (notification.isExiting()) {
                targetY = -38.0;
                NotificationHandler.move(notification, targetY, exitAnimation, delta);
                if (!(notification.getY() <= -33.0)) continue;
                this.remove(notification);
                continue;
            }
            targetY = currentY;
            currentY += ClickGUIModule.liquidGlass() ? 36.0 : 32.0;
            NotificationHandler.move(notification, targetY, animation, delta);
            if (notification.isEntering() && Math.abs(notification.getY() - targetY) < 0.5) {
                notification.setEntering(false);
                notification.getTimer().reset();
            }
            if (notification.isEntering() || !notification.getTimer().hasTimeElapsed(notification.getDelay())) continue;
            notification.setExiting(true);
        }
    }

    /** Glass: toasts drop in on an underdamped spring (kit: --lg-spring), classic: exponential ease. */
    private static void move(Notification n, double target, double amount, double delta) {
        if (!ClickGUIModule.liquidGlass()) {
            n.setY(NotificationHandler.approach(n.getY(), target, amount));
            return;
        }
        double stiffness = n.isExiting() ? 160.0 : 260.0;
        double damping = 2.0 * Math.sqrt(stiffness) * (n.isExiting() ? 0.9 : 0.55);
        int steps = Math.max(1, (int)Math.ceil(delta / 0.004));
        double h = delta / (double)steps;
        for (int i = 0; i < steps; ++i) {
            double accel = stiffness * (target - n.getY()) - damping * n.vy;
            n.vy += accel * h;
            n.setY(n.getY() + n.vy * h);
        }
    }

    private static double approach(double current, double target, double amount) {
        return current + (target - current) * amount;
    }

    public void pop(@NonNull String message, int delay) {
        if (message == null) {
            throw new NullPointerException("message is marked non-null but is null");
        }
        for (Notification prevNotification : this.NOTIFICATIONS) {
            if (!message.equalsIgnoreCase(prevNotification.getMessage())) continue;
            prevNotification.getTimer().reset();
            prevNotification.setExiting(false);
            return;
        }
        Notification notification = new Notification(message, delay);
        notification.setExtending(true);
        notification.getTimer().reset();
        this.add(notification);
    }

    public void pop(@NonNull String callReason, @NonNull String message, int delay) {
        if (callReason == null) {
            throw new NullPointerException("callReason is marked non-null but is null");
        }
        if (message == null) {
            throw new NullPointerException("message is marked non-null but is null");
        }
        for (Notification prevNotification : this.NOTIFICATIONS) {
            if (!message.equalsIgnoreCase(prevNotification.getMessage())) continue;
            prevNotification.getTimer().reset();
            prevNotification.setExiting(false);
            return;
        }
        Notification notification = new Notification(callReason, message, delay);
        notification.setExtending(true);
        notification.getTimer().reset();
        this.add(notification);
    }

    public void pop(@NonNull String message) {
        if (message == null) {
            throw new NullPointerException("message is marked non-null but is null");
        }
        this.pop(message, 2000);
    }

    public void pop(@NonNull String callReason, @NonNull String message) {
        if (callReason == null) {
            throw new NullPointerException("callReason is marked non-null but is null");
        }
        if (message == null) {
            throw new NullPointerException("message is marked non-null but is null");
        }
        this.pop(callReason, message, 2000);
    }

    public void add(@NonNull Notification notification) {
        if (notification == null) {
            throw new NullPointerException("notification is marked non-null but is null");
        }
        notification.setExtending(true);
        notification.getTimer().reset();
        this.NOTIFICATIONS.add(notification);
    }

    public void remove(@Nullable Notification notification) {
        if (notification != null) {
            this.NOTIFICATIONS.remove(notification);
        }
    }

    public List<Notification> getNotifications() {
        return this.NOTIFICATIONS;
    }
}

