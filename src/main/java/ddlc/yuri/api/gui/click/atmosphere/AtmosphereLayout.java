/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.api.gui.click.atmosphere;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.modules.impl.render.ClickGUIModule;
import ddlc.yuri.utils.render.FontUtils;

public final class AtmosphereLayout {
    public static final float BASE_PANEL_WIDTH = 154.0f;
    public static final float BASE_HEADER_HEIGHT = 20.0f;
    public static final float BASE_ROW_HEIGHT = 18.0f;
    public static final int BASE_FONT_SIZE = 20;
    public static final float BASE_GAP = 2.0f;
    private static final float MIN_SCALE = 0.1f;
    private static final float WIDTH_MARGIN = 0.96f;
    private static final float SCALE_STEPS = 64.0f;
    public final float scale;
    /** Liquid Glass metrics (false = classic Atmosphere metrics). */
    public final boolean glass;
    public final float panelWidth;
    public final float headerHeight;
    public final float rowHeight;
    public final float fontSize;
    public final float gap;
    public final float padX;
    public final float indent;
    public final float groupGap;
    public final float trackRoom;
    public final float indicatorWidth;
    public final float indicatorHeight;
    public final float indicatorInset;
    public final float railWidth;
    public final float washWidth;
    public final float headerLineHeight;
    // liquid glass
    public final float radius;
    public final float inset;
    public final float bottomPad;
    public final float switchHeight;
    public final float trackHeight;

    public AtmosphereLayout(float scale) {
        this.scale = scale;
        this.glass = ClickGUIModule.liquidGlass();
        this.panelWidth = 154.0f * scale;
        this.headerHeight = (this.glass ? 26.0f : 20.0f) * scale;
        this.rowHeight = (this.glass ? 19.0f : 18.0f) * scale;
        this.fontSize = 20.0f * scale;
        this.gap = AtmosphereLayout.gap() * scale;
        this.padX = (this.glass ? 13.0f : 7.0f) * scale;
        this.indent = 0.0f * scale;
        this.groupGap = 1.0f * scale;
        this.trackRoom = 4.0f * scale;
        this.indicatorWidth = 7.0f * scale;
        this.indicatorHeight = 3.0f * scale;
        this.indicatorInset = 7.0f * scale;
        this.railWidth = 2.0f * scale;
        this.washWidth = 308.0f * scale;
        this.headerLineHeight = 1.0f * scale;
        this.radius = 18.0f * scale;
        this.inset = 5.0f * scale;
        this.bottomPad = (this.glass ? 6.0f : 0.0f) * scale;
        this.switchHeight = 10.0f * scale;
        this.trackHeight = 2.6f * scale;
    }

    public CustomFontRenderer font() {
        CustomFontRenderer metrics = FontUtils.getScaledFont("sf", 20, this.scale);
        // glyphs are rasterised for 2 screen pixels per unit; render sharper ones when there are more
        return AtmosphereFont.get("sf", 20.0f * this.scale, AtmosphereDraw.pixelsPerUnit() / 2.0f, metrics);
    }

    public CustomFontRenderer titleFont() {
        CustomFontRenderer metrics = FontUtils.getScaledFont("sf-bold", 21, this.scale);
        return AtmosphereFont.get("sf-bold", 21.0f * this.scale, AtmosphereDraw.pixelsPerUnit() / 2.0f, metrics);
    }

    public CustomFontRenderer smallFont() {
        CustomFontRenderer metrics = FontUtils.getScaledFont("sf", 17, this.scale);
        return AtmosphereFont.get("sf", 17.0f * this.scale, AtmosphereDraw.pixelsPerUnit() / 2.0f, metrics);
    }

    private static float gap() {
        return ClickGUIModule.liquidGlass() ? 10.0f : 2.0f;
    }

    public static float fitScale(float screenWidth, int panelCount) {
        float available = screenWidth * 0.96f;
        float fit = available / AtmosphereLayout.stripWidth(panelCount, 1.0f);
        float clamped = Math.max(0.1f, Math.min(1.0f, fit));
        float stepped = (float)(Math.floor(clamped * 64.0f) / 64.0);
        return stepped < 0.1f ? 0.1f : stepped;
    }

    public static float stripWidth(int panelCount, float scale) {
        return (float)panelCount * 154.0f * scale + (float)Math.max(0, panelCount - 1) * AtmosphereLayout.gap() * scale;
    }
}

