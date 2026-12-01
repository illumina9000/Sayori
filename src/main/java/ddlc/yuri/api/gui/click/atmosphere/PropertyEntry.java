/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.api.gui.click.atmosphere;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereDraw;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereLayout;
import ddlc.yuri.api.gui.click.atmosphere.AtmospherePalette;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.DescriptorProperty;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.MultiModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.utils.client.KeyUtil;
import ddlc.yuri.utils.render.glass.GlassWidgets;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import ddlc.yuri.utils.render.glass.Shape;
import org.lwjgl.input.Mouse;
import java.util.List;

public final class PropertyEntry {
    private final Property<?> property;
    private final Enum<?> option;
    private final int depth;
    private boolean gapBefore;
    private boolean modeOpen;
    private boolean focused;
    private boolean listening;
    private AtmosphereLayout layout;

    public PropertyEntry(Property<?> property) {
        this(property, null, 0);
    }

    public PropertyEntry(Property<?> property, Enum<?> option, int depth) {
        this.property = property;
        this.option = option;
        this.depth = depth;
    }

    public Property<?> getProperty() {
        return this.property;
    }

    public Enum<?> getOption() {
        return this.option;
    }

    public int getDepth() {
        return this.depth;
    }

    public boolean isOption() {
        return this.option != null;
    }

    public boolean isMode() {
        return this.option == null && (this.property instanceof ModeProperty || this.property instanceof MultiModeProperty);
    }

    public boolean isGapBefore() {
        return this.gapBefore;
    }

    public void setGapBefore(boolean gapBefore) {
        this.gapBefore = gapBefore;
    }

    public void setLayout(AtmosphereLayout layout) {
        this.layout = layout;
    }

    public void setModeOpen(boolean modeOpen) {
        this.modeOpen = modeOpen;
    }

    public void setFocused(boolean focused) {
        this.focused = focused;
    }

    public void setListening(boolean listening) {
        this.listening = listening;
    }

    public float height() {
        if (this.layout.glass && this.hasTrack()) {
            return this.layout.rowHeight * 1.4f;
        }
        return this.layout.rowHeight;
    }

    /** Slider extents, shared with CategoryTab's drag mapping. */
    public static float trackLeft(AtmosphereLayout l, float panelX) {
        return panelX + l.padX;
    }

    public static float trackRight(AtmosphereLayout l, float panelX, float width) {
        return panelX + width - l.padX;
    }

    public String value() {
        if (this.option != null || this.property instanceof DescriptorProperty) {
            return null;
        }
        Object value = this.property.getValue();
        if (value instanceof Boolean) {
            return null;
        }
        if (this.property instanceof NumberProperty) {
            return PropertyEntry.formatNumber((NumberProperty)this.property, (Double)((NumberProperty)this.property).getValue());
        }
        if (this.property instanceof ModeProperty) {
            return String.valueOf(this.property.getValue());
        }
        if (this.property instanceof MultiModeProperty) {
            List selected = (List)this.property.getValue();
            StringBuilder joined = new StringBuilder();
            for (Object entry : selected) {
                if (joined.length() > 0) {
                    joined.append(", ");
                }
                joined.append(entry);
            }
            return joined.toString();
        }
        if (value instanceof Integer) {
            return "[" + (this.listening ? ".." : KeyUtil.getKeyName((Integer)value)) + "]";
        }
        if (value instanceof String) {
            return (String)value;
        }
        return null;
    }

    public boolean hasTrack() {
        return this.option == null && this.property instanceof NumberProperty;
    }

    public float trackProgress() {
        if (!this.hasTrack()) {
            return -1.0f;
        }
        NumberProperty number = (NumberProperty)this.property;
        double span = number.getMax() - number.getMin();
        return span == 0.0 ? 0.0f : (float)(((Double)number.getValue() - number.getMin()) / span);
    }

    public boolean isOn() {
        return this.option == null && this.property.getValue() instanceof Boolean && (Boolean)this.property.getValue() != false;
    }

    public boolean isSelected() {
        if (this.option == null) {
            return false;
        }
        if (this.property instanceof ModeProperty) {
            return this.property.getValue() == this.option;
        }
        if (this.property instanceof MultiModeProperty) {
            return ((MultiModeProperty)this.property).isSelected(this.option);
        }
        return false;
    }

    public void render(float panelX, float rowY, float width, boolean hovered, int accent, float alpha) {
        if (this.layout.glass) {
            this.renderGlass(panelX, rowY, width, hovered, alpha);
        } else {
            this.renderClassic(panelX, rowY, width, hovered, accent, alpha);
        }
    }

    private void renderGlass(float panelX, float rowY, float width, boolean hovered, float alpha) {
        AtmosphereLayout l = this.layout;
        float s = l.scale;
        float rowHeight = this.height();
        CustomFontRenderer font = l.font();
        CustomFontRenderer small = l.smallFont();
        float left = panelX + l.padX;
        float right = panelX + width - l.padX;
        float pillX = panelX + l.inset * 2.0f;
        float pillW = width - l.inset * 4.0f;
        int text = AtmospherePalette.argb(hovered ? AtmospherePalette.TEXT_TITLE : AtmospherePalette.TEXT);
        if (this.option != null) {
            boolean selected = this.isSelected();
            float ph = rowHeight - 3.0f * s;
            float py = rowY + 1.5f * s;
            float hover = GlassWidgets.hover(this.option, hovered && !selected);
            if (selected) {
                LiquidGlass.shape(pillX, py, pillW, ph, ph / 2.0f, Shape.INDICATOR, alpha);
            } else if (hover > 0.01f) {
                LiquidGlass.shape(pillX, py, pillW, ph, ph / 2.0f, Shape.HOVER, alpha * hover);
            }
            int color = selected ? LiquidGlass.CTRL_FG : text;
            float labelLeft = left + 4.0f * s;
            font.drawString(AtmosphereDraw.truncate(font, this.label(), Math.max(0.0f, right - labelLeft - 10.0f * s)), labelLeft, AtmosphereDraw.labelY(font, rowY, rowHeight), AtmospherePalette.fade(color, alpha));
            if (selected) {
                GlassWidgets.check(right - 4.0f * s, rowY + rowHeight / 2.0f, 5.0f * s, LiquidGlass.CTRL_FG, alpha);
            }
            return;
        }
        if (this.property instanceof DescriptorProperty) {
            String caption = AtmosphereDraw.truncate(small, this.label(), Math.max(0.0f, right - left));
            small.drawString(caption, left, rowY + rowHeight - small.getHeight() - 2.0f * s, AtmospherePalette.argb(AtmospherePalette.TEXT_VALUE, alpha));
            return;
        }
        float hover = GlassWidgets.hover(this.property, hovered);
        if (hover > 0.01f) {
            float hh = rowHeight - 2.0f * s;
            LiquidGlass.shape(pillX, rowY + 1.0f * s, pillW, hh, Math.min(hh, l.rowHeight) / 2.0f, Shape.HOVER, alpha * hover * 0.7f);
        }
        Object value = this.property.getValue();
        float textY = AtmosphereDraw.labelY(font, rowY, l.rowHeight);
        String label = this.label();
        if (value instanceof Boolean) {
            float sh = l.switchHeight;
            float sw = GlassWidgets.switchWidth(sh);
            float sx = right - sw + 2.0f * s;
            boolean on = (Boolean)value;
            GlassWidgets.toggle(this.property, sx, rowY + (rowHeight - sh) / 2.0f, sh, on, hovered && Mouse.isButtonDown(0), alpha);
            font.drawString(AtmosphereDraw.truncate(font, label, Math.max(0.0f, sx - left - 4.0f * s)), left, textY, AtmospherePalette.fade(text, alpha));
            return;
        }
        if (this.hasTrack()) {
            String shown = this.value();
            float valueW = small.getStringWidth(shown);
            small.drawString(shown, right - valueW, AtmosphereDraw.labelY(small, rowY, l.rowHeight), AtmospherePalette.argb(AtmospherePalette.TEXT_VALUE, alpha));
            font.drawString(AtmosphereDraw.truncate(font, label, Math.max(0.0f, right - left - valueW - 4.0f * s)), left, textY, AtmospherePalette.fade(text, alpha));
            float cy = rowY + rowHeight - 5.5f * s;
            boolean pressed = hovered && Mouse.isButtonDown(0);
            GlassWidgets.slider(left, cy, right - left, l.trackHeight, this.trackProgress(), hovered, pressed, alpha);
            return;
        }
        if (this.isMode()) {
            float size = 4.0f * s;
            GlassWidgets.chevron(right - size / 2.0f, rowY + rowHeight / 2.0f, size, !this.modeOpen, AtmospherePalette.argb(AtmospherePalette.TEXT_VALUE, alpha), 1.0f);
            float valueRight = right - size - 4.0f * s;
            String shown = this.value();
            float labelW = Math.min(font.getStringWidth(label), (right - left) * 0.55f);
            String v = AtmosphereDraw.truncate(small, shown, Math.max(0.0f, valueRight - left - labelW - 6.0f * s));
            small.drawString(v, valueRight - small.getStringWidth(v), AtmosphereDraw.labelY(small, rowY, rowHeight), AtmospherePalette.argb(AtmospherePalette.TEXT_VALUE, alpha));
            font.drawString(AtmosphereDraw.truncate(font, label, Math.max(0.0f, valueRight - left - small.getStringWidth(v) - 6.0f * s)), left, textY, AtmospherePalette.fade(text, alpha));
            return;
        }
        if (value instanceof Integer || value instanceof String) {
            boolean key = value instanceof Integer;
            String shown = key ? (this.listening ? "Press a key" : KeyUtil.getKeyName((Integer)value)) : (String)value;
            boolean active = key ? this.listening : this.focused;
            if (!key && active && System.currentTimeMillis() / 400L % 2L == 0L) {
                shown = shown + "|";
            }
            float fh = small.getHeight() + 4.0f * s;
            float maxW = (right - left) * (key ? 0.45f : 0.6f);
            String v = key ? AtmosphereDraw.truncate(small, shown, maxW - 8.0f * s) : small.trimStringToWidth(shown, (int)Math.max(0.0f, maxW - 8.0f * s), true);
            float fw = Math.max(key ? 16.0f * s : maxW, small.getStringWidth(v) + 8.0f * s);
            float fx = right - fw + 2.0f * s;
            float fy = rowY + (rowHeight - fh) / 2.0f;
            LiquidGlass.shape(fx, fy, fw, fh, fh / 2.0f, active ? Shape.FIELD_FOCUS : (key ? Shape.WELL : Shape.FIELD), alpha);
            float vx = key ? fx + (fw - small.getStringWidth(v)) / 2.0f : fx + 4.0f * s;
            small.drawString(v, vx, AtmosphereDraw.labelY(small, fy, fh), AtmospherePalette.argb(AtmospherePalette.TEXT_TITLE, alpha));
            font.drawString(AtmosphereDraw.truncate(font, label, Math.max(0.0f, fx - left - 4.0f * s)), left, textY, AtmospherePalette.fade(text, alpha));
            return;
        }
        String v = this.value();
        if (v != null) {
            AtmosphereDraw.value(small, v, right, AtmosphereDraw.labelY(small, rowY, rowHeight), AtmospherePalette.argb(AtmospherePalette.TEXT_VALUE, alpha));
        }
        font.drawString(AtmosphereDraw.truncate(font, label, Math.max(0.0f, right - left - (v == null ? 0 : small.getStringWidth(v)) - 4.0f * s)), left, textY, AtmospherePalette.fade(text, alpha));
    }

    private void renderClassic(float panelX, float rowY, float width, boolean hovered, int accent, float alpha) {
        AtmosphereLayout l = this.layout;
        float rowHeight = this.height();
        CustomFontRenderer font = l.font();
        boolean selected = this.isSelected();
        if (selected) {
            AtmosphereDraw.fill(panelX, rowY, panelX + width, rowY + rowHeight, AtmospherePalette.fade(AtmospherePalette.fade(accent, 0.22f), alpha));
        } else if (hovered) {
            AtmosphereDraw.fill(panelX, rowY, panelX + width, rowY + rowHeight, AtmospherePalette.argb(AtmospherePalette.ROW_HOVER, alpha));
        }
        float left = panelX + l.padX + l.indent * (float)this.depth;
        float right = panelX + width - l.padX - (this.isMode() ? l.indicatorInset + l.indicatorWidth : 0.0f);
        boolean track = this.hasTrack();
        float textY = AtmosphereDraw.labelY(font, rowY, track ? rowHeight - l.trackRoom : rowHeight);
        String label = this.label();
        String value = this.value();
        if (this.property instanceof DescriptorProperty) {
            this.renderDescriptor(font, left, right, rowY, rowHeight, label, accent, alpha);
            return;
        }
        int labelColor = selected || this.isOn() ? accent : (hovered ? AtmospherePalette.argb(AtmospherePalette.TEXT_TITLE) : AtmospherePalette.argb(AtmospherePalette.TEXT));
        float labelRoom = value == null ? right - left : right - left - l.indent - (float)font.getStringWidth(value);
        font.drawString(AtmosphereDraw.truncate(font, label, Math.max(0.0f, labelRoom)), left, textY, AtmospherePalette.fade(labelColor, alpha));
        if (value != null) {
            AtmosphereDraw.value(font, value, right, textY, AtmospherePalette.fade(AtmospherePalette.argb(AtmospherePalette.TEXT_VALUE), alpha));
        }
        if (this.isMode()) {
            float centreX = panelX + width - l.indicatorInset - l.indicatorWidth / 2.0f;
            int indicator = AtmospherePalette.fade(AtmospherePalette.argb(AtmospherePalette.INDICATOR), alpha);
            if (this.modeOpen) {
                AtmosphereDraw.triangleDown(centreX, rowY + (rowHeight + l.indicatorHeight) / 2.0f, l.indicatorWidth, l.indicatorHeight, indicator);
            } else {
                AtmosphereDraw.triangleUp(centreX, rowY + (rowHeight - l.indicatorHeight) / 2.0f, l.indicatorWidth, l.indicatorHeight, indicator);
            }
        }
        if (track) {
            this.renderTrack(left, right, rowY, rowHeight, accent, alpha);
        }
    }

    private void renderDescriptor(CustomFontRenderer font, float left, float right, float rowY, float rowHeight, String label, int accent, float alpha) {
        int color = this.focused ? accent : AtmospherePalette.argb(AtmospherePalette.TEXT_VALUE);
        String caption = AtmosphereDraw.truncate(font, label, Math.max(0.0f, right - left));
        font.drawString(caption, left, AtmosphereDraw.labelY(font, rowY, rowHeight), AtmospherePalette.fade(color, alpha));
        AtmosphereDraw.fill(left, rowY + rowHeight - 1.5f, left + (float)font.getStringWidth(caption), rowY + rowHeight - 0.5f, AtmospherePalette.fade(accent, alpha));
    }

    private void renderTrack(float left, float right, float rowY, float rowHeight, int accent, float alpha) {
        float y = rowY + rowHeight - 2.0f;
        AtmosphereDraw.fill(left, y, right, y + 1.0f, AtmospherePalette.fade(AtmospherePalette.argb(AtmospherePalette.TRACK), alpha));
        float progress = Math.max(0.0f, Math.min(1.0f, this.trackProgress()));
        if (progress > 0.0f) {
            AtmosphereDraw.fill(left, y, left + (right - left) * progress, y + 1.0f, AtmospherePalette.fade(accent, alpha));
        }
        float knob = left + (right - left) * progress;
        AtmosphereDraw.fill(knob, rowY + rowHeight - 3.0f, knob + 1.0f, rowY + rowHeight, AtmospherePalette.fade(AtmospherePalette.argb(AtmospherePalette.TEXT_TITLE), alpha));
    }

    private String label() {
        return this.option != null ? this.option.toString() : this.property.getLabel();
    }

    private static String formatNumber(NumberProperty property, double value) {
        double rounded = (double)Math.round(value * 100.0) / 100.0;
        switch (property.getRepresentation()) {
            case INT: {
                return String.valueOf((int)rounded);
            }
            case PERCENTAGE: {
                return (int)(rounded * 100.0) + "%";
            }
            case MILLISECONDS: {
                return (int)rounded + "ms";
            }
            case DISTANCE: {
                return rounded + "m";
            }
        }
        return String.valueOf(rounded);
    }
}

