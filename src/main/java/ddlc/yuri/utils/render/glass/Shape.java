package ddlc.yuri.utils.render.glass;

/**
 * Paint for a flat SDF shape drawn with {@link LiquidGlass#shape}. Colours are ARGB; widths and the
 * shadow are design px (see {@link LiquidGlass#k()}). Presets mirror the CSS kit's controls.
 */
public final class Shape {
    public int fillTop;
    public int fillBottom;
    public int innerTop;
    public int innerBottom;
    public int innerSide;
    public float innerWidth = 1.2f;
    public int ring;
    public int shadow;
    public float shadowBlur;
    public float shadowY;

    public Shape(int fill) {
        this.fillTop = fill;
        this.fillBottom = fill;
    }

    public Shape fill(int top, int bottom) {
        this.fillTop = top;
        this.fillBottom = bottom;
        return this;
    }

    public Shape inner(int top, int bottom, int side, float width) {
        this.innerTop = top;
        this.innerBottom = bottom;
        this.innerSide = side;
        this.innerWidth = width;
        return this;
    }

    public Shape ring(int ring) {
        this.ring = ring;
        return this;
    }

    public Shape shadow(int argb, float blur, float offsetY) {
        this.shadow = argb;
        this.shadowBlur = blur;
        this.shadowY = offsetY;
        return this;
    }

    public Shape copy() {
        Shape s = new Shape(this.fillTop);
        s.fillBottom = this.fillBottom;
        s.innerTop = this.innerTop;
        s.innerBottom = this.innerBottom;
        s.innerSide = this.innerSide;
        s.innerWidth = this.innerWidth;
        s.ring = this.ring;
        s.shadow = this.shadow;
        s.shadowBlur = this.shadowBlur;
        s.shadowY = this.shadowY;
        return s;
    }

    public static int argb(int alpha255, int rgb) {
        return Math.max(0, Math.min(255, alpha255)) << 24 | rgb & 0xFFFFFF;
    }

    public static int white(float alpha) {
        return argb(Math.round(alpha * 255f), 0xFFFFFF);
    }

    public static int black(float alpha) {
        return argb(Math.round(alpha * 255f), 0);
    }

    // lg-group: inset group inside a surface
    public static final Shape GROUP = new Shape(white(0.08f)).inner(white(0.50f), white(0.14f), 0, 1.0f);
    // hovered row inside a group / menu item hover
    public static final Shape HOVER = new Shape(white(0.12f)).inner(white(0.22f), 0, 0, 1.0f);
    // lg-btn / lg-icon-btn
    public static final Shape CONTROL = new Shape(white(0.62f)).inner(white(1f), white(0.30f), 0, 1.0f).shadow(black(0.16f), 12f, 4f);
    public static final Shape CONTROL_HOVER = new Shape(white(0.88f)).inner(white(1f), white(0.30f), 0, 1.0f).shadow(white(0.30f), 26f, 0f);
    // lg-primary
    public static final Shape PRIMARY = new Shape(white(0.72f)).inner(white(1f), white(0.60f), 0, 1.3f).shadow(black(0.22f), 26f, 10f);
    // sliding pill / active segment
    public static final Shape INDICATOR = new Shape(white(0.72f)).inner(white(1f), 0, 0, 1.0f).shadow(black(0.18f), 10f, 3f);
    // segmented well
    public static final Shape WELL = new Shape(white(0.10f)).inner(black(0.12f), white(0.25f), 0, 1.5f);
    // search / text field
    public static final Shape FIELD = new Shape(black(0.20f)).inner(black(0.20f), white(0.12f), 0, 1.5f);
    public static final Shape FIELD_FOCUS = new Shape(black(0.26f)).inner(black(0.20f), white(0.12f), 0, 1.5f).ring(white(0.55f));
    // switch
    public static final Shape SWITCH_OFF = new Shape(white(0.20f)).inner(black(0.15f), 0, 0, 2.0f);
    public static final Shape SWITCH_ON = new Shape(0xFF34C759).inner(black(0.15f), 0, 0, 2.0f);
    public static final Shape KNOB = new Shape(0xFFFFFFFF).shadow(black(0.25f), 6f, 2f);
    public static final Shape KNOB_PRESSED = new Shape(white(0.55f)).inner(white(1f), white(0.5f), 0, 1.0f).shadow(black(0.20f), 8f, 3f);
    // slider
    public static final Shape TRACK = new Shape(white(0.20f)).inner(black(0.12f), 0, 0, 2.0f);
    public static final Shape TRACK_FILL = new Shape(0xFFFFFFFF);
    public static final Shape SLIDER_KNOB = new Shape(0xFFFFFFFF).shadow(black(0.30f), 8f, 2f);
    // misc
    public static final Shape DIVIDER = new Shape(white(0.12f));
    public static final Shape SCROLL_THUMB = new Shape(white(0.40f));
    public static final Shape ART = new Shape(0).inner(white(0.45f), 0, 0, 1.0f).shadow(black(0.28f), 20f, 8f);

    /** Accent-tinted fill for a selected option, readable on glass. */
    public static Shape tinted(int rgb, float alpha) {
        return new Shape(argb(Math.round(alpha * 255f), rgb)).inner(white(0.35f), 0, 0, 1.0f);
    }
}
