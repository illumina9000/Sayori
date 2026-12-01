/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.api.gui.click.atmosphere;

import java.awt.Color;

public final class AtmospherePalette {
    // Mutable so the click GUI can switch between the classic look and Liquid Glass (see apply).
    public static Color PANEL = new Color(0, 0, 0, 205);
    public static Color HEADER = new Color(255, 255, 255, 30);
    public static Color BORDER = new Color(255, 255, 255, 40);
    public static Color DIVIDER = new Color(255, 255, 255, 30);
    public static Color ROW_HOVER = new Color(255, 255, 255, 16);
    public static Color ROW_OPEN = new Color(255, 255, 255, 30);
    public static Color TRACK = new Color(255, 255, 255, 34);
    public static Color SCROLLBAR = new Color(255, 255, 255, 90);
    public static Color TEXT = new Color(255, 255, 255, 216);
    public static Color TEXT_TITLE = new Color(255, 255, 255);
    public static Color TEXT_VALUE = new Color(255, 255, 255, 172);
    public static Color INDICATOR = new Color(255, 255, 255, 165);
    public static Color ROW_RAIL_OFF = new Color(255, 255, 255, 58);
    public static Color TOOLTIP = new Color(0, 0, 0, 210);
    public static final Color CONTROL_TEXT = new Color(17, 17, 17);
    private static boolean glassApplied;

    /** Swap the shared colours for the current UI style (cheap no-op when unchanged). */
    public static void apply(boolean glass) {
        if (glass == glassApplied) {
            return;
        }
        glassApplied = glass;
        PANEL = glass ? new Color(58, 58, 66, 200) : new Color(0, 0, 0, 205);
        HEADER = glass ? new Color(255, 255, 255, 0) : new Color(255, 255, 255, 30);
        BORDER = glass ? new Color(255, 255, 255, 56) : new Color(255, 255, 255, 40);
        DIVIDER = glass ? new Color(255, 255, 255, 31) : new Color(255, 255, 255, 30);
        ROW_HOVER = glass ? new Color(255, 255, 255, 20) : new Color(255, 255, 255, 16);
        ROW_OPEN = glass ? new Color(255, 255, 255, 20) : new Color(255, 255, 255, 30);
        TRACK = glass ? new Color(255, 255, 255, 51) : new Color(255, 255, 255, 34);
        SCROLLBAR = glass ? new Color(255, 255, 255, 102) : new Color(255, 255, 255, 90);
        TEXT = glass ? new Color(255, 255, 255, 189) : new Color(255, 255, 255, 216);
        TEXT_TITLE = glass ? new Color(255, 255, 255) : new Color(255, 255, 255);
        TEXT_VALUE = glass ? new Color(255, 255, 255, 150) : new Color(255, 255, 255, 172);
        INDICATOR = glass ? new Color(255, 255, 255, 170) : new Color(255, 255, 255, 165);
        ROW_RAIL_OFF = glass ? new Color(255, 255, 255, 100) : new Color(255, 255, 255, 58);
        TOOLTIP = glass ? new Color(30, 30, 36, 235) : new Color(0, 0, 0, 210);
    }

    public static int argb(Color color) {
        return color.getRGB();
    }

    public static int argb(Color color, float alpha) {
        return AtmospherePalette.fade(AtmospherePalette.argb(color), alpha);
    }

    public static int fade(int argb, float alpha) {
        if (alpha >= 1.0f) {
            return argb;
        }
        int scaled = Math.round((float)(argb >>> 24) * Math.max(0.0f, Math.min(1.0f, alpha)));
        return scaled << 24 | argb & 0xFFFFFF;
    }

    private AtmospherePalette() {
    }
}

