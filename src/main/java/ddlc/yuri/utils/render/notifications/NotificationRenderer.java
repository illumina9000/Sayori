/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.utils.render.notifications;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.managers.impl.ColorManager;
import ddlc.yuri.utils.misc.IMinecraft;
import ddlc.yuri.utils.misc.NotificationHandler;
import ddlc.yuri.utils.render.FontUtils;
import ddlc.yuri.modules.impl.render.ClickGUIModule;
import ddlc.yuri.utils.render.RoundedUtils;
import ddlc.yuri.utils.render.glass.GlassWidgets;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import ddlc.yuri.utils.render.glass.Shape;
import ddlc.yuri.utils.render.notifications.Notification;
import java.awt.Color;
import net.minecraft.client.gui.ScaledResolution;

public final class NotificationRenderer
implements IMinecraft {
    private static final NotificationHandler notificationManager = Yuri.INSTANCE.getNotificationHandler();
    private static final Color BG_COLOR = new Color(0, 0, 0, 130);
    private static final Color SUB_COLOR = new Color(190, 190, 190);
    private static final float RADIUS = 6.0f;

    // set by update() (Render2D); draw() calls without it come from the Shader2D blur/bloom passes
    private static boolean renderPass;

    public static void update() {
        renderPass = true;
        if (!notificationManager.getNotifications().isEmpty()) {
            notificationManager.update();
        }
    }

    public static void draw() {
        if (ClickGUIModule.liquidGlass()) {
            // glass does its own blur; never draw it into the post-processing masks
            if (!renderPass) {
                return;
            }
            renderPass = false;
            ScaledResolution resolution = new ScaledResolution(mc);
            for (Notification notification : notificationManager.getNotifications()) {
                NotificationRenderer.renderGlass(notification, resolution);
            }
            return;
        }
        renderPass = false;
        ScaledResolution resolution = new ScaledResolution(mc);
        for (Notification notification : notificationManager.getNotifications()) {
            NotificationRenderer.renderNotification(notification, resolution);
        }
    }

    /** lg-toast: glass pill with a status badge, title and message. */
    private static void renderGlass(Notification notification, ScaledResolution resolution) {
        String title = notification.getCallReason() == null ? "Notification" : notification.getCallReason();
        String message = notification.getMessage();
        CustomFontRenderer nameFont = FontUtils.getFont("sf-bold", 16);
        CustomFontRenderer bodyFont = FontUtils.getFont("sf", 14);
        if (nameFont == null || bodyFont == null) {
            return;
        }
        float height = 30.0f;
        float badge = 22.0f;
        float textW = Math.max(nameFont.getStringWidth(title), bodyFont.getStringWidth(message));
        float width = Math.max(120.0f, 4.0f + badge + 9.0f + textW + 16.0f);
        float x = ((float)resolution.getScaledWidth() - width) / 2.0f;
        float y = (float)notification.getY();
        float visible = (float)Math.max(0.0, Math.min(1.0, (y + 34.0) / 34.0));
        if (visible <= 0.0f) {
            return;
        }
        LiquidGlass.surface(x, y, width, height, height / 2.0f, visible);
        String lower = (title + " " + message).toLowerCase();
        boolean negative = lower.contains("disabl") || lower.contains("fail") || lower.contains("error") || lower.contains("delet") || lower.contains("danger");
        float bx = x + 4.0f;
        float by = y + (height - badge) / 2.0f;
        Shape plate = Shape.tinted(negative ? 0xFF453A : 0x34C759, 1.0f);
        LiquidGlass.shape(bx, by, badge, badge, badge / 2.0f, plate, visible);
        float cx = bx + badge / 2.0f;
        float cy = by + badge / 2.0f;
        if (negative) {
            GlassWidgets.cross(cx, cy, 7.0f, -1, visible);
        } else {
            GlassWidgets.check(cx, cy, 10.0f, -1, visible);
        }
        float tx = bx + badge + 9.0f;
        int alpha = Math.round(255.0f * visible);
        nameFont.drawString(title, tx, y + 4.5f, alpha << 24 | 0xFFFFFF);
        bodyFont.drawString(message, tx, y + 16.0f, Math.round(189.0f * visible) << 24 | 0xFFFFFF);
    }

    private static void renderNotification(Notification notification, ScaledResolution resolution) {
        float padding = 12.0f;
        float height = 28.0f;
        String title = notification.getCallReason() == null ? "Notification" : notification.getCallReason();
        String message = notification.getMessage();
        CustomFontRenderer nameFont = FontUtils.getFont("sf-bold", 16);
        CustomFontRenderer bodyFont = FontUtils.getFont("sf", 14);
        if (nameFont == null || bodyFont == null) {
            return;
        }
        float titleWidth = nameFont.getStringWidth(title);
        float messageWidth = bodyFont.getStringWidth(message);
        float width = Math.max(130.0f, Math.max(titleWidth, messageWidth) + padding * 2.0f);
        float x = ((float)resolution.getScaledWidth() - width) / 2.0f;
        float y = (float)notification.getY();
        Color accentColor = ColorManager.getColor();
        RoundedUtils.drawRoundOutline(x, y, width, height, 6.0f, -0.4f, BG_COLOR, accentColor);
        float titleX = x + (width - titleWidth) / 2.0f;
        float messageX = x + (width - messageWidth) / 2.0f;
        nameFont.drawStringWithShadow(title, titleX, y + 4.0f, Color.WHITE.getRGB());
        bodyFont.drawStringWithShadow(message, messageX, y + 15.0f, SUB_COLOR.getRGB());
    }
}

