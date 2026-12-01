package ddlc.yuri.utils.render.glass;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.modules.impl.render.ClickGUIModule;
import ddlc.yuri.modules.impl.render.CustomMinecraftModule;
import ddlc.yuri.utils.render.FontUtils;
import java.lang.reflect.Field;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiOptionSlider;
import net.minecraft.client.gui.GuiSlider;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/** Composite controls of the kit: switch, slider, chevrons/checks, and the glass vanilla GuiButton. */
public final class GlassWidgets {
    private static final Map<Object, float[]> HOVER = new WeakHashMap<Object, float[]>();
    private static final Map<Object, Spring> SQUISH = new WeakHashMap<Object, Spring>();
    private static final Map<Object, Spring> SWITCHES = new WeakHashMap<Object, Spring>();
    private static final Map<Object, Boolean> PRESSED = new WeakHashMap<Object, Boolean>();
    private static Field optionSliderValue;
    private static Field sliderPosition;

    private GlassWidgets() {
    }

    // ---------------------------------------------------------------- animation helpers

    /** Eased 0..1 hover amount for key. */
    public static float hover(Object key, boolean over) {
        float[] h = HOVER.get(key);
        if (h == null) {
            h = new float[]{over ? 1f : 0f};
            HOVER.put(key, h);
        }
        h[0] += ((over ? 1f : 0f) - h[0]) * 0.25f;
        return h[0];
    }

    /**
     * Liquid squish for a pressable thing: returns {scaleX, scaleY}. Held = scale(1.14, .86); on
     * release it wobbles back with the "goo" spring.
     */
    public static float[] squish(Object key, boolean held) {
        Spring s = SQUISH.get(key);
        if (s == null) {
            s = Spring.goo();
            SQUISH.put(key, s);
        }
        float v = s.update(held ? 0f : 1f); // 1 = rest, 0 = squished
        float amount = 1f - v;
        return new float[]{1f + 0.14f * amount, 1f - 0.14f * amount};
    }

    /** Spring-driven 0..1 position of a switch knob (overshoots like the kit). */
    public static float switchProgress(Object key, boolean on) {
        Spring s = SWITCHES.get(key);
        if (s == null) {
            s = Spring.spring().snap(on ? 1f : 0f);
            SWITCHES.put(key, s);
        }
        return s.update(on ? 1f : 0f);
    }

    // ---------------------------------------------------------------- switch

    /** iOS-style switch, 54x30 proportions; h = track height in units. */
    public static float switchWidth(float h) {
        return h * 1.8f;
    }

    public static void toggle(Object key, float x, float y, float h, boolean on, boolean pressed, float opacity) {
        float t = switchProgress(key, on);
        float w = switchWidth(h);
        float tc = Math.max(0f, Math.min(1f, t));
        LiquidGlass.shape(x, y, w, h, h / 2f, Shape.SWITCH_OFF, opacity * (1f - tc));
        int accent = LiquidGlass.accent();
        Shape.SWITCH_ON.fillTop = accent;
        Shape.SWITCH_ON.fillBottom = accent;
        LiquidGlass.shape(x, y, w, h, h / 2f, Shape.SWITCH_ON, opacity * tc);
        float inset = h * (2f / 30f);
        float d = h - inset * 2f;
        float grow = pressed ? 1.14f : 1f;
        float cx = x + inset + d / 2f + (w - inset * 2f - d) * t;
        float cy = y + h / 2f;
        float r = d / 2f * grow;
        LiquidGlass.shape(cx - r, cy - r, r * 2f, r * 2f, r, pressed ? Shape.KNOB_PRESSED : Shape.KNOB, opacity);
    }

    // ---------------------------------------------------------------- slider

    /** Track centred on cy; p = 0..1. */
    public static void slider(float x, float cy, float w, float trackH, float p, boolean hovered, boolean pressed, float opacity) {
        p = Math.max(0f, Math.min(1f, p));
        float y = cy - trackH / 2f;
        LiquidGlass.shape(x, y, w, trackH, trackH / 2f, Shape.TRACK, opacity);
        if (p > 0f) {
            LiquidGlass.shape(x, y, Math.max(trackH, w * p), trackH, trackH / 2f, Shape.TRACK_FILL, opacity);
        }
        float r = trackH * 1.17f * (pressed ? 1.6f : hovered ? 1.25f : 1f);
        LiquidGlass.shape(x + w * p - r, cy - r, r * 2f, r * 2f, r, Shape.SLIDER_KNOB, opacity);
    }

    // ---------------------------------------------------------------- tiny vector glyphs

    public static void chevron(float cx, float cy, float size, boolean down, int argb, float opacity) {
        float hw = size / 2f;
        float hh = size / 4f;
        float dir = down ? 1f : -1f;
        lines(argb, opacity, size * 0.22f, new float[]{cx - hw, cy - hh * dir, cx, cy + hh * dir, cx + hw, cy - hh * dir});
    }

    public static void chevronRight(float cx, float cy, float size, int argb, float opacity) {
        float hw = size / 4f;
        float hh = size / 2f;
        lines(argb, opacity, size * 0.22f, new float[]{cx - hw, cy - hh, cx + hw, cy, cx - hw, cy + hh});
    }

    public static void check(float cx, float cy, float size, int argb, float opacity) {
        float s = size / 2f;
        lines(argb, opacity, size * 0.2f, new float[]{cx - s, cy, cx - s * 0.3f, cy + s * 0.65f, cx + s, cy - s * 0.6f});
    }

    public static void plus(float cx, float cy, float size, int argb, float opacity) {
        float s = size / 2f;
        lines(argb, opacity, size * 0.18f, new float[]{cx - s, cy, cx + s, cy});
        lines(argb, opacity, size * 0.18f, new float[]{cx, cy - s, cx, cy + s});
    }

    public static void cross(float cx, float cy, float size, int argb, float opacity) {
        float s = size / 2f;
        lines(argb, opacity, size * 0.18f, new float[]{cx - s, cy - s, cx + s, cy + s});
        lines(argb, opacity, size * 0.18f, new float[]{cx - s, cy + s, cx + s, cy - s});
    }

    /** Magnifier: ring + handle, centred on (cx, cy). */
    public static void searchGlyph(float cx, float cy, float size, int argb) {
        float r = size * 0.36f;
        float ox = cx - size * 0.1f;
        float oy = cy - size * 0.1f;
        float[] ring = new float[2 * 25];
        for (int i = 0; i <= 24; ++i) {
            double a = Math.PI * 2.0 * i / 24.0;
            ring[i * 2] = ox + (float)Math.cos(a) * r;
            ring[i * 2 + 1] = oy + (float)Math.sin(a) * r;
        }
        lines(argb, 1f, size * 0.14f, ring);
        float d = r * 0.7071f;
        lines(argb, 1f, size * 0.16f, new float[]{ox + d, oy + d, cx + size * 0.45f, cy + size * 0.45f});
    }

    /** Smooth polyline; width in units. */
    public static void lines(int argb, float opacity, float width, float[] pts) {
        LiquidGlass.Xform t = LiquidGlass.Xform.read();
        float a = (argb >>> 24) / 255f * Math.max(0f, Math.min(1f, opacity));
        if (a <= 0f) {
            return;
        }
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);
        GL11.glLineWidth(Math.max(1f, width * t.ppu));
        GlStateManager.color((argb >> 16 & 0xFF) / 255f, (argb >> 8 & 0xFF) / 255f, (argb & 0xFF) / 255f, a);
        GL11.glBegin(GL11.GL_LINE_STRIP);
        for (int i = 0; i + 1 < pts.length; i += 2) {
            GL11.glVertex2f(pts[i], pts[i + 1]);
        }
        GL11.glEnd();
        // round the joints / caps
        GL11.glEnable(GL11.GL_POINT_SMOOTH);
        GL11.glPointSize(Math.max(1f, width * t.ppu));
        GL11.glBegin(GL11.GL_POINTS);
        for (int i = 0; i + 1 < pts.length; i += 2) {
            GL11.glVertex2f(pts[i], pts[i + 1]);
        }
        GL11.glEnd();
        GL11.glDisable(GL11.GL_POINT_SMOOTH);
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(1f);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    // ---------------------------------------------------------------- footer pills

    /**
     * Small glass caption pills along the bottom edge (left / centre / right, any may be null).
     * Drawn at a fixed on-screen size (as at GUI scale 2), so they stay small at large GUI scales.
     */
    public static void footerPills(String left, String centre, String right, float screenW, float screenH, float fade) {
        Minecraft mc = Minecraft.getMinecraft();
        int factor = new net.minecraft.client.gui.ScaledResolution(mc).getScaleFactor();
        float f = 2.0f / (float)Math.max(1, factor);
        CustomFontRenderer font = FontUtils.getFont("sf", 13);
        if (font == null) {
            return;
        }
        float w = screenW / f;
        float h = screenH / f;
        float ph = font.getHeight() + 6.0f;
        float py = h - ph - 5.0f;
        int text = Math.round(230.0f * Math.max(0f, Math.min(1f, fade))) << 24 | 0xFFFFFF;
        GlStateManager.pushMatrix();
        GlStateManager.scale(f, f, 1.0f);
        String[] labels = new String[]{left, centre, right};
        for (int i = 0; i < 3; ++i) {
            if (labels[i] == null) {
                continue;
            }
            float pw = font.getStringWidth(labels[i]) + 12.0f;
            float px = i == 0 ? 5.0f : (i == 1 ? (w - pw) / 2.0f : w - pw - 5.0f);
            LiquidGlass.surface(px, py, pw, ph, ph / 2.0f, fade, false);
            font.drawString(labels[i], px + 6.0f, py + 3.5f, i == 1 ? text & 0xB3FFFFFF : text);
        }
        GlStateManager.popMatrix();
    }

    // ---------------------------------------------------------------- vanilla GuiButton (hooked)

    /**
     * Called first thing in GuiButton.drawButton (HookPatcher). Draws the glass button body and
     * returns true when the custom style is on; the caller then runs mouseDragged with colour writes
     * masked (slider value updates still happen, the vanilla knob texture is not drawn) and calls
     * {@link #buttonForeground}.
     */
    public static boolean buttonBackground(GuiButton button, int x, int y, int w, int h, int mouseX, int mouseY) {
        if (!ClickGUIModule.liquidGlass() || !CustomMinecraftModule.isStyleActive(CustomMinecraftModule.guiButtons)) {
            return false;
        }
        boolean over = mouseX >= x && mouseY >= y && mouseX < x + w && mouseY < y + h;
        boolean slider = button instanceof GuiOptionSlider || button instanceof GuiSlider;
        float hv = hover(button, over && button.enabled);
        boolean held = over && button.enabled && Mouse.isButtonDown(0) && !slider;
        PRESSED.put(button, held);
        float[] sq = squish(button, held);
        float sw = w * sq[0];
        float sh = h * sq[1];
        float bx = x + (w - sw) / 2f;
        float by = y + (h - sh) / 2f;
        if (slider) {
            LiquidGlass.shape(x, y, w, h, h / 2f, Shape.FIELD, 1f);
            return true;
        }
        if (!button.enabled) {
            LiquidGlass.shape(bx, by, sw, sh, sh / 2f, Shape.WELL, 1f);
            return true;
        }
        LiquidGlass.shape(bx, by, sw, sh, sh / 2f, Shape.CONTROL, 1f - hv);
        LiquidGlass.shape(bx, by, sw, sh, sh / 2f, Shape.CONTROL_HOVER, hv);
        return true;
    }

    public static void beginMute() {
        GL11.glColorMask(false, false, false, false);
    }

    public static void endMute() {
        GL11.glColorMask(true, true, true, true);
    }

    public static void buttonForeground(GuiButton button, int x, int y, int w, int h) {
        boolean slider = button instanceof GuiOptionSlider || button instanceof GuiSlider;
        int textColor;
        if (slider) {
            float p = sliderValue(button);
            float inset = h * 0.18f;
            float knobW = h - inset * 2f;
            float travel = w - inset * 2f - knobW;
            float kx = x + inset + travel * p;
            boolean dragging = button instanceof GuiOptionSlider ? ((GuiOptionSlider)button).dragging : ((GuiSlider)button).isMouseDown;
            LiquidGlass.shape(x + inset, y + inset, Math.max(knobW, kx + knobW - (x + inset)), h - inset * 2f, (h - inset * 2f) / 2f, Shape.tinted(0xFFFFFF, 0.14f), 1f);
            Shape knob = dragging ? Shape.KNOB_PRESSED : Shape.INDICATOR;
            float grow = dragging ? 1.1f : 1f;
            float kw = knobW * grow;
            LiquidGlass.shape(kx + (knobW - kw) / 2f, y + inset - (kw - knobW) / 2f, kw, kw, kw / 2f, knob, 1f);
            textColor = button.enabled ? 0xFFFFFFFF : 0x80FFFFFF;
        } else {
            textColor = button.enabled ? LiquidGlass.CTRL_FG : 0x80FFFFFF;
        }
        CustomFontRenderer font = FontUtils.getFont("sf-bold", 18);
        String text = button.displayString == null ? "" : net.minecraft.util.EnumChatFormatting.getTextWithoutFormattingCodes(button.displayString);
        if (font != null) {
            float tx = x + (w - font.getStringWidth(text)) / 2f;
            float ty = y + (h - font.getHeight()) / 2f + 0.5f;
            font.drawString(text, tx, ty, textColor);
        } else {
            Minecraft mc = Minecraft.getMinecraft();
            mc.fontRendererObj.drawString(text, x + (w - mc.fontRendererObj.getStringWidth(text)) / 2, y + (h - 8) / 2, textColor);
        }
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    private static float sliderValue(GuiButton button) {
        try {
            if (button instanceof GuiOptionSlider) {
                if (optionSliderValue == null) {
                    optionSliderValue = GuiOptionSlider.class.getDeclaredField("sliderValue");
                    optionSliderValue.setAccessible(true);
                }
                return optionSliderValue.getFloat(button);
            }
            if (sliderPosition == null) {
                sliderPosition = GuiSlider.class.getDeclaredField("sliderPosition");
                sliderPosition.setAccessible(true);
            }
            return sliderPosition.getFloat(button);
        } catch (Exception ignored) {
            return 0f;
        }
    }
}
