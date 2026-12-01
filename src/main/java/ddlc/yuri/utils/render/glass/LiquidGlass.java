package ddlc.yuri.utils.render.glass;

import ddlc.yuri.managers.impl.ColorManager;
import ddlc.yuri.modules.impl.render.ClickGUIModule;
import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * Dark Tinted Liquid Glass renderer (port of the CSS kit v1.0).
 *
 * Glass surfaces sample a blurred, saturated copy of whatever is already on screen (the
 * "backdrop", captured lazily once per frame), then add the graphite tint, grain, inner glow,
 * specular rims, a lens bend at the edge, a cursor highlight and an outer drop shadow, all in one
 * SDF shader. Controls / groups / wells / knobs are flat SDF shapes ({@link Shape}).
 *
 * Everything takes GUI units in the current modelview transform (translate + uniform scale), so it
 * works inside ScaleUtils / GL-scaled HUD code. Style constants are "design px" = screen px at
 * 1080p (the reference kit's CSS px); see {@link #k()}.
 */
public final class LiquidGlass {
    // ---- tokens (from the kit) ----
    public static final float TINT_R = 58f / 255f, TINT_G = 58f / 255f, TINT_B = 66f / 255f;
    public static final float ALPHA_HI = 0.54f, ALPHA_LO = 0.42f; // kit: .34/.18; darker so text reads over bright scenes
    public static final float BLUR = 14f;          // backdrop stddev, design px
    public static final float SATURATE = 1.6f, BRIGHTNESS = 0.82f;
    public static final float REFRACTION = 30f;    // max lens offset, design px (kit: 60 displacement scale)
    public static final float BEZEL = 26f;
    public static final float SPECULAR = 0.10f;

    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_2 = 0xBDFFFFFF;    // white 74%
    public static final int CTRL_FG = 0xFF111111;
    public static final int ACCENT = 0xFF34C759;    // switch on
    public static final int HEART = 0xFFFF375F;
    public static final int DANGER = 0xFFFF8A8A;

    private static final Minecraft mc = Minecraft.getMinecraft();
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);

    private static boolean initialised;
    private static boolean broken;
    private static int glassProgram, shapeProgram, blurProgram, iconProgram;
    private static Framebuffer fbA, fbB;
    private static boolean captured;
    private static long capturedAt;

    private LiquidGlass() {
    }

    // =====================================================================================
    // frame / backdrop
    // =====================================================================================

    /** Forget the backdrop; the next glass surface re-captures the screen (new frame or overlay layer). */
    public static void invalidate() {
        captured = false;
    }

    /** Design px -> screen px. */
    public static float k() {
        return Math.max(0.75f, Math.min(3.0f, mc.displayHeight / 1080.0f));
    }

    public static boolean available() {
        init();
        return !broken;
    }

    private static void ensureBackdrop() {
        if (captured && System.currentTimeMillis() - capturedAt < 250L) {
            return;
        }
        captured = true;
        capturedAt = System.currentTimeMillis();
        if (broken || !OpenGlHelper.isFramebufferEnabled()) {
            return;
        }
        Framebuffer main = mc.getFramebuffer();
        if (main == null) {
            return;
        }
        int down = mc.displayHeight > 1500 ? 4 : 2;
        int w = Math.max(1, mc.displayWidth / down);
        int h = Math.max(1, mc.displayHeight / down);
        if (fbA == null) {
            fbA = new Framebuffer(w, h, false);
            fbB = new Framebuffer(w, h, false);
            fbA.setFramebufferFilter(9729);
            fbB.setFramebufferFilter(9729);
        } else if (fbA.framebufferWidth != w || fbA.framebufferHeight != h) {
            fbA.createBindFramebuffer(w, h);
            fbB.createBindFramebuffer(w, h);
            fbA.setFramebufferFilter(9729);
            fbB.setFramebufferFilter(9729);
        }
        State state = State.save();
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        GlStateManager.matrixMode(5889);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0.0, 1.0, 0.0, 1.0, -1.0, 1.0);
        GlStateManager.matrixMode(5888);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();

        // 1. downsample the screen
        fbA.bindFramebuffer(true);
        GlStateManager.bindTexture(main.framebufferTexture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        unitQuad();
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);

        // 2. separable gaussian, saturate + brightness on the last pass
        float sigma = Math.max(1.0f, frost()) * k() / down;
        GL20.glUseProgram(blurProgram);
        uniform1i(blurProgram, "tex", 0);
        uniform2f(blurProgram, "texel", 1f / w, 1f / h);
        uniform1f(blurProgram, "sigma", sigma);
        fbB.bindFramebuffer(true);
        uniform2f(blurProgram, "dir", 1f, 0f);
        uniform1f(blurProgram, "grade", 0f);
        GlStateManager.bindTexture(fbA.framebufferTexture);
        unitQuad();
        fbA.bindFramebuffer(true);
        uniform2f(blurProgram, "dir", 0f, 1f);
        uniform1f(blurProgram, "grade", 1f);
        uniform2f(blurProgram, "colour", SATURATE, BRIGHTNESS);
        GlStateManager.bindTexture(fbB.framebufferTexture);
        unitQuad();
        GL20.glUseProgram(0);

        GlStateManager.matrixMode(5889);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(5888);
        GlStateManager.popMatrix();
        main.bindFramebuffer(true);
        GlStateManager.bindTexture(0);
        if (scissor) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
        }
        state.restore();
    }

    private static void unitQuad() {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0f, 0f);
        GL11.glVertex2f(0f, 0f);
        GL11.glTexCoord2f(1f, 0f);
        GL11.glVertex2f(1f, 0f);
        GL11.glTexCoord2f(1f, 1f);
        GL11.glVertex2f(1f, 1f);
        GL11.glTexCoord2f(0f, 1f);
        GL11.glVertex2f(0f, 1f);
        GL11.glEnd();
    }

    // =====================================================================================
    // settings (ClickGUI module: Liquid Glass section)

    private static float setting(ddlc.yuri.api.properties.impl.NumberProperty property, float fallback) {
        try {
            return ((Double)property.getValue()).floatValue();
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static float frost() {
        return setting(ClickGUIModule.frost, BLUR);
    }

    /** RGB of the glass tint: graphite (kit), a dark shade of the theme, or a custom HSB. */
    public static int tint() {
        ClickGUIModule.GlassTint mode = ClickGUIModule.glassTint.getValue();
        if (mode == ClickGUIModule.GlassTint.THEME) {
            java.awt.Color c = ColorManager.getColors().getSecond();
            float[] hsb = java.awt.Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
            return java.awt.Color.HSBtoRGB(hsb[0], Math.min(0.45f, hsb[1]), 0.30f);
        }
        if (mode == ClickGUIModule.GlassTint.CUSTOM) {
            return java.awt.Color.HSBtoRGB(setting(ClickGUIModule.tintHue, 240f) / 360f, setting(ClickGUIModule.tintSaturation, 12f) / 100f, setting(ClickGUIModule.tintBrightness, 26f) / 100f);
        }
        return 0xFF3A3A42;
    }

    /** "On" colour of switches: the theme colour or the kit's green. */
    public static int accent() {
        if (ClickGUIModule.switchColor.getValue() == ClickGUIModule.SwitchColor.GREEN) {
            return ACCENT;
        }
        return ColorManager.getColor().getRGB() | 0xFF000000;
    }

    // =====================================================================================
    // theme tint for pictures (menu background): luminance -> theme gradient

    private static int tintProgram;

    public static void beginThemeTint(int first, int second) {
        init();
        if (broken) {
            return;
        }
        if (tintProgram == 0) {
            try {
                tintProgram = program(TINT_FRAG);
            } catch (Throwable error) {
                tintProgram = -1;
            }
        }
        if (tintProgram <= 0) {
            return;
        }
        GL20.glUseProgram(tintProgram);
        uniform1i(tintProgram, "tex", 0);
        uniformColor(tintProgram, "first", first | 0xFF000000);
        uniformColor(tintProgram, "second", second | 0xFF000000);
    }

    public static void endThemeTint() {
        if (tintProgram > 0) {
            GL20.glUseProgram(0);
        }
    }

    private static final String TINT_FRAG = "#version 120\n"
            + "uniform sampler2D tex; uniform vec4 first; uniform vec4 second;\n"
            + "void main() {\n"
            + "  vec2 st = gl_TexCoord[0].st;\n"
            + "  vec4 t = texture2D(tex, st);\n"
            + "  float v = max(t.r, max(t.g, t.b));\n"
            + "  vec3 grad = mix(second.rgb, first.rgb, clamp(st.x * 0.55 + (1.0 - st.y) * 0.45, 0.0, 1.0));\n"
            + "  float hi = pow(clamp((v - 0.55) / 0.45, 0.0, 1.0), 2.0);\n"
            + "  vec3 col = grad * v * 1.08 + vec3(1.0) * hi * 0.45;\n"
            + "  gl_FragColor = vec4(col, t.a) * gl_Color;\n"
            + "}\n";

    // =====================================================================================
    // glass surface
    // =====================================================================================

    public static void surface(float x, float y, float w, float h, float radius) {
        surface(x, y, w, h, radius, 1f, true);
    }

    public static void surface(float x, float y, float w, float h, float radius, float opacity) {
        surface(x, y, w, h, radius, opacity, true);
    }

    /** A glass panel (lg-surface). radius is in GUI units; pass h/2 for a pill. */
    public static void surface(float x, float y, float w, float h, float radius, float opacity, boolean shadow) {
        if (w <= 0f || h <= 0f || opacity <= 0.003f) {
            return;
        }
        init();
        if (broken) {
            fallbackRect(x, y, w, h, radius, 0xF0282830, opacity);
            return;
        }
        ensureBackdrop();
        boolean backdrop = fbA != null && OpenGlHelper.isFramebufferEnabled();
        float k = k();
        Xform t = Xform.read();
        float ppu = t.ppu;
        float shadowBlur = shadow ? 60f * k : 0f;
        float shadowY = shadow ? 24f * k : 0f;
        float margin = (shadowBlur + shadowY + 2f) / ppu;

        GL20.glUseProgram(glassProgram);
        uniform1i(glassProgram, "backdrop", 0);
        uniform2f(glassProgram, "size", w * ppu, h * ppu);
        uniform1f(glassProgram, "radius", Math.min(radius, Math.min(w, h) / 2f) * ppu);
        uniform1f(glassProgram, "ppu", ppu);
        uniform2f(glassProgram, "screen", mc.displayWidth, mc.displayHeight);
        uniform1f(glassProgram, "k", k);
        int tint = tint();
        uniform3f(glassProgram, "tint", (tint >> 16 & 0xFF) / 255f, (tint >> 8 & 0xFF) / 255f, (tint & 0xFF) / 255f);
        float strength = setting(ClickGUIModule.glassOpacity, 1f);
        if (backdrop) {
            uniform2f(glassProgram, "tintAlpha", Math.min(0.97f, ALPHA_HI * strength), Math.min(0.97f, ALPHA_LO * strength));
        } else {
            uniform2f(glassProgram, "tintAlpha", 0.94f, 0.94f);
        }
        uniform1f(glassProgram, "hasBackdrop", backdrop ? 1f : 0f);
        uniform1f(glassProgram, "opacity", Math.min(1f, opacity));
        float[] spec = t.specular(x, y, w, h);
        uniform2f(glassProgram, "spec", spec[0], spec[1]);
        uniform1f(glassProgram, "specAlpha", SPECULAR);
        uniform4f(glassProgram, "shadow", 0f, 0f, 0f, 0.30f);
        uniform2f(glassProgram, "shadowGeo", shadowBlur, shadowY);
        uniform1f(glassProgram, "refraction", setting(ClickGUIModule.refraction, REFRACTION) * k);
        uniform1f(glassProgram, "bezel", BEZEL * k);
        uniform1f(glassProgram, "rim", setting(ClickGUIModule.rimLight, 1f));
        uniform1f(glassProgram, "grain", 0.14f * setting(ClickGUIModule.grain, 1f));

        beginShaderDraw();
        if (backdrop) {
            GlStateManager.bindTexture(fbA.framebufferTexture);
        }
        localQuad(x, y, w, h, margin);
        endShaderDraw();
    }

    // =====================================================================================
    // flat SDF shapes (controls, groups, wells, knobs...)
    // =====================================================================================

    public static void shape(float x, float y, float w, float h, float radius, Shape s) {
        shape(x, y, w, h, radius, s, 1f);
    }

    public static void shape(float x, float y, float w, float h, float radius, Shape s, float opacity) {
        if (w <= 0f || h <= 0f || opacity <= 0.003f) {
            return;
        }
        init();
        if (broken) {
            fallbackRect(x, y, w, h, radius, s.fillTop, opacity);
            return;
        }
        float k = k();
        Xform t = Xform.read();
        float ppu = t.ppu;
        float margin = (s.shadowBlur * k + Math.abs(s.shadowY) * k + 2f) / ppu;
        int p = shapeProgram;
        GL20.glUseProgram(p);
        uniform2f(p, "size", w * ppu, h * ppu);
        uniform1f(p, "radius", Math.min(radius, Math.min(w, h) / 2f) * ppu);
        uniform1f(p, "ppu", ppu);
        uniform1f(p, "k", k);
        uniformColor(p, "fillTop", s.fillTop);
        uniformColor(p, "fillBot", s.fillBottom);
        uniformColor(p, "inTop", s.innerTop);
        uniformColor(p, "inBot", s.innerBottom);
        uniformColor(p, "inSide", s.innerSide);
        uniform1f(p, "inWidth", s.innerWidth);
        uniformColor(p, "ring", s.ring);
        uniformColor(p, "shadow", s.shadow);
        uniform2f(p, "shadowGeo", s.shadowBlur * k, s.shadowY * k);
        uniform1f(p, "opacity", Math.min(1f, opacity));
        beginShaderDraw();
        localQuad(x, y, w, h, margin);
        endShaderDraw();
    }

    public static void circle(float cx, float cy, float r, Shape s, float opacity) {
        shape(cx - r, cy - r, r * 2f, r * 2f, r, s, opacity);
    }

    /**
     * Draws only the coloured "ink" of a picture (pixels with chroma: e.g. the magenta glyphs of the
     * menu icons) as a flat colour, dropping its grey/black plate.
     */
    public static void inkIcon(ResourceLocation texture, float x, float y, float w, float h, int argb, float opacity) {
        init();
        if (broken) {
            return;
        }
        mc.getTextureManager().bindTexture(texture);
        GL20.glUseProgram(iconProgram);
        uniform1i(iconProgram, "tex", 0);
        uniformColor(iconProgram, "colour", argb);
        uniform1f(iconProgram, "opacity", Math.min(1f, opacity));
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771);
        GlStateManager.disableAlpha();
        GlStateManager.enableTexture2D();
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0f, 0f);
        GL11.glVertex2f(x, y);
        GL11.glTexCoord2f(0f, 1f);
        GL11.glVertex2f(x, y + h);
        GL11.glTexCoord2f(1f, 1f);
        GL11.glVertex2f(x + w, y + h);
        GL11.glTexCoord2f(1f, 0f);
        GL11.glVertex2f(x + w, y);
        GL11.glEnd();
        GL20.glUseProgram(0);
        GlStateManager.enableAlpha();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    // =====================================================================================
    // GL plumbing
    // =====================================================================================

    private static void beginShaderDraw() {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(1, 771, 1, 771); // premultiplied
        GlStateManager.disableAlpha();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    private static void endShaderDraw() {
        GL20.glUseProgram(0);
        GlStateManager.bindTexture(0);
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1f);
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1f, 1f, 1f, 1f);
    }

    /** Quad over the rect grown by margin; texcoords = position relative to the rect origin (units). */
    private static void localQuad(float x, float y, float w, float h, float m) {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(-m, -m);
        GL11.glVertex2f(x - m, y - m);
        GL11.glTexCoord2f(-m, h + m);
        GL11.glVertex2f(x - m, y + h + m);
        GL11.glTexCoord2f(w + m, h + m);
        GL11.glVertex2f(x + w + m, y + h + m);
        GL11.glTexCoord2f(w + m, -m);
        GL11.glVertex2f(x + w + m, y - m);
        GL11.glEnd();
    }

    private static void fallbackRect(float x, float y, float w, float h, float r, int argb, float opacity) {
        int a = Math.round((argb >>> 24) * Math.max(0f, Math.min(1f, opacity)));
        net.minecraft.client.gui.Gui.drawRect(Math.round(x), Math.round(y), Math.round(x + w), Math.round(y + h), a << 24 | argb & 0xFFFFFF);
    }

    private static void uniform1i(int p, String n, int v) {
        GL20.glUniform1i(GL20.glGetUniformLocation(p, n), v);
    }

    private static void uniform1f(int p, String n, float v) {
        GL20.glUniform1f(GL20.glGetUniformLocation(p, n), v);
    }

    private static void uniform2f(int p, String n, float a, float b) {
        GL20.glUniform2f(GL20.glGetUniformLocation(p, n), a, b);
    }

    private static void uniform3f(int p, String n, float a, float b, float c) {
        GL20.glUniform3f(GL20.glGetUniformLocation(p, n), a, b, c);
    }

    private static void uniform4f(int p, String n, float a, float b, float c, float d) {
        GL20.glUniform4f(GL20.glGetUniformLocation(p, n), a, b, c, d);
    }

    private static void uniformColor(int p, String n, int argb) {
        uniform4f(p, n, (argb >> 16 & 0xFF) / 255f, (argb >> 8 & 0xFF) / 255f, (argb & 0xFF) / 255f, (argb >>> 24) / 255f);
    }

    private static void init() {
        if (initialised) {
            return;
        }
        initialised = true;
        try {
            glassProgram = program(GLASS_FRAG);
            shapeProgram = program(SHAPE_FRAG);
            blurProgram = program(BLUR_FRAG);
            iconProgram = program(ICON_FRAG);
        } catch (Throwable error) {
            System.err.println("[Yuri] Liquid glass shaders unavailable, using flat fallback: " + error);
            broken = true;
        }
    }

    private static int program(String fragment) {
        int vs = compile(GL20.GL_VERTEX_SHADER, VERT);
        int fs = compile(GL20.GL_FRAGMENT_SHADER, fragment);
        int p = GL20.glCreateProgram();
        GL20.glAttachShader(p, vs);
        GL20.glAttachShader(p, fs);
        GL20.glLinkProgram(p);
        if (GL20.glGetProgrami(p, GL20.GL_LINK_STATUS) == 0) {
            throw new IllegalStateException("link: " + GL20.glGetProgramInfoLog(p, 4096));
        }
        return p;
    }

    private static int compile(int type, String src) {
        int s = GL20.glCreateShader(type);
        GL20.glShaderSource(s, src);
        GL20.glCompileShader(s);
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            throw new IllegalStateException("compile: " + GL20.glGetShaderInfoLog(s, 4096));
        }
        return s;
    }

    /** Current modelview (translate + uniform scale) -> pixels per GUI unit, and mouse in local space. */
    static final class Xform {
        float ppu;
        float scale;
        float tx;
        float ty;

        static Xform read() {
            MATRIX.clear();
            GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
            Xform t = new Xform();
            t.scale = MATRIX.get(0);
            if (t.scale == 0f) {
                t.scale = 1f;
            }
            t.tx = MATRIX.get(12);
            t.ty = MATRIX.get(13);
            t.ppu = t.scale * new ScaledResolution(mc).getScaleFactor();
            return t;
        }

        /** Specular centre in local px: the cursor when it is near the rect, else resting at 25% / 0%. */
        float[] specular(float x, float y, float w, float h) {
            ScaledResolution sr = new ScaledResolution(mc);
            float units = sr.getScaleFactor();
            float mx = Mouse.getX() / units;
            float my = (mc.displayHeight - Mouse.getY() - 1) / units;
            float lx = (mx - this.tx) / this.scale - x;
            float ly = (my - this.ty) / this.scale - y;
            float pad = 40f * k() / this.ppu;
            if (lx < -pad || ly < -pad || lx > w + pad || ly > h + pad || !Mouse.isInsideWindow()) {
                lx = w * 0.25f;
                ly = 0f;
            }
            return new float[]{lx * this.ppu, ly * this.ppu};
        }
    }

    private static final class State {
        boolean blend, alpha, depth, cull, texture;

        static State save() {
            State s = new State();
            s.blend = GL11.glIsEnabled(GL11.GL_BLEND);
            s.alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
            s.depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
            s.cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
            s.texture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
            return s;
        }

        void restore() {
            if (this.blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
            if (this.alpha) GlStateManager.enableAlpha(); else GlStateManager.disableAlpha();
            if (this.depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
            if (this.cull) GlStateManager.enableCull(); else GlStateManager.disableCull();
            if (this.texture) GlStateManager.enableTexture2D(); else GlStateManager.disableTexture2D();
            GlStateManager.depthMask(true);
        }
    }

    // =====================================================================================
    // shaders
    // =====================================================================================

    private static final String VERT = "#version 120\n"
            + "void main() { gl_TexCoord[0] = gl_MultiTexCoord0; gl_FrontColor = gl_Color; gl_Position = ftransform(); }\n";

    private static final String SDF = ""
            + "float sdRound(vec2 p, vec2 b, float r) { vec2 q = abs(p) - b + r; return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r; }\n"
            + "vec2 sdNormal(vec2 c, vec2 b, float r) {\n"
            + "  vec2 q = abs(c) - b + r;\n"
            + "  vec2 s = vec2(c.x < 0.0 ? -1.0 : 1.0, c.y < 0.0 ? -1.0 : 1.0);\n"
            + "  if (q.x > 0.0 && q.y > 0.0) return normalize(q) * s;\n"
            + "  return q.x > q.y ? vec2(s.x, 0.0) : vec2(0.0, s.y);\n"
            + "}\n"
            + "float band(float e, float w) { return 1.0 - smoothstep(0.0, max(w, 0.5), e); }\n";

    private static final String GLASS_FRAG = "#version 120\n"
            + "uniform sampler2D backdrop;\n"
            + "uniform vec2 size; uniform float radius; uniform float ppu; uniform vec2 screen; uniform float k;\n"
            + "uniform vec3 tint; uniform vec2 tintAlpha; uniform float hasBackdrop; uniform float opacity;\n"
            + "uniform vec2 spec; uniform float specAlpha;\n"
            + "uniform vec4 shadow; uniform vec2 shadowGeo;\n"
            + "uniform float refraction; uniform float bezel; uniform float rim; uniform float grain;\n"
            + SDF
            + "float hash(vec2 p) { vec3 p3 = fract(vec3(p.xyx) * 0.1031); p3 += dot(p3, p3.yzx + 33.33); return fract((p3.x + p3.y) * p3.z); }\n"
            + "void main() {\n"
            + "  vec2 local = gl_TexCoord[0].st * ppu;\n"
            + "  vec2 hs = size * 0.5;\n"
            + "  vec2 c = local - hs;\n"
            + "  float r = min(radius, min(hs.x, hs.y));\n"
            + "  float d = sdRound(c, hs, r);\n"
            + "  float cov = 1.0 - smoothstep(-0.6, 0.6, d);\n"
            + "  vec4 outc = vec4(0.0);\n"
            + "  if (shadow.a > 0.0 && shadowGeo.x > 0.0) {\n"
            + "    float sd = sdRound(c - vec2(0.0, shadowGeo.y), hs, r);\n"
            + "    float sa = shadow.a * (1.0 - smoothstep(-shadowGeo.x * 0.35, shadowGeo.x * 0.75, sd));\n"
            + "    outc = vec4(shadow.rgb * sa, sa) * (1.0 - cov);\n"
            + "  }\n"
            + "  if (cov > 0.0) {\n"
            + "    vec2 n = sdNormal(c, hs, r);\n"
            + "    float e = max(-d, 0.0);\n"
            + "    vec2 frag = gl_FragCoord.xy;\n"
            + "    vec3 col = tint;\n"
            + "    if (hasBackdrop > 0.5) {\n"
            + "      float lens = 1.0 - clamp(e / bezel, 0.0, 1.0);\n"
            + "      vec2 off = n * refraction * lens * lens * lens;\n"
            + "      col = texture2D(backdrop, (frag + vec2(off.x, -off.y)) / screen).rgb;\n"
            + "    }\n"
            + "    vec2 dir = vec2(0.5736, 0.8192);\n"
            + "    float t = clamp(dot(local / size - 0.5, dir) + 0.5, 0.0, 1.0);\n"
            + "    col = mix(col, tint, mix(tintAlpha.x, tintAlpha.y, t));\n"
            + "    float g = hash(floor(frag / max(1.0, floor(k + 0.25))));\n"
            + "    g = g * 0.6 + hash(floor(frag * 0.5) + 17.0) * 0.4;\n"
            + "    col = mix(col, vec3(1.0), grain * g);\n"
            + "    col = mix(col, vec3(1.0), rim * 0.08 * band(e, 24.0 * k));\n"
            + "    float wTop = clamp(-n.y, 0.0, 1.0), wBot = clamp(n.y, 0.0, 1.0), wSide = abs(n.x);\n"
            + "    float rims = 0.90 * wTop * band(e, 1.9 * k) + 0.40 * wBot * band(e, 1.3 * k) + 0.32 * wSide * band(e, 1.3 * k) + 0.22 * band(e, 0.7 * k);\n"
            + "    col = mix(col, vec3(1.0), clamp(rim * rims, 0.0, 1.0));\n"
            + "    float s = specAlpha * rim * (1.0 - smoothstep(0.0, 56.0 * k, length(local - spec)));\n"
            + "    col = mix(col, vec3(1.0), s);\n"
            + "    outc += vec4(col, 1.0) * cov;\n"
            + "  }\n"
            + "  gl_FragColor = outc * opacity;\n"
            + "}\n";

    private static final String SHAPE_FRAG = "#version 120\n"
            + "uniform vec2 size; uniform float radius; uniform float ppu; uniform float k;\n"
            + "uniform vec4 fillTop; uniform vec4 fillBot; uniform vec4 inTop; uniform vec4 inBot; uniform vec4 inSide; uniform float inWidth;\n"
            + "uniform vec4 ring; uniform vec4 shadow; uniform vec2 shadowGeo; uniform float opacity;\n"
            + SDF
            + "vec4 over(vec4 dst, vec4 src) { float a = src.a + dst.a * (1.0 - src.a); vec3 c = (src.rgb * src.a + dst.rgb * dst.a * (1.0 - src.a)) / max(a, 0.0001); return vec4(c, a); }\n"
            + "void main() {\n"
            + "  vec2 local = gl_TexCoord[0].st * ppu;\n"
            + "  vec2 hs = size * 0.5;\n"
            + "  vec2 c = local - hs;\n"
            + "  float r = min(radius, min(hs.x, hs.y));\n"
            + "  float d = sdRound(c, hs, r);\n"
            + "  float cov = 1.0 - smoothstep(-0.6, 0.6, d);\n"
            + "  vec4 outc = vec4(0.0);\n"
            + "  if (shadow.a > 0.0) {\n"
            + "    float sd = sdRound(c - vec2(0.0, shadowGeo.y), hs, r);\n"
            + "    float sa = shadow.a * (1.0 - smoothstep(-shadowGeo.x * 0.35, max(shadowGeo.x, 1.0) * 0.75, sd));\n"
            + "    outc = vec4(shadow.rgb * sa, sa) * (1.0 - cov);\n"
            + "  }\n"
            + "  if (cov > 0.0) {\n"
            + "    vec2 n = sdNormal(c, hs, r);\n"
            + "    float e = max(-d, 0.0);\n"
            + "    vec4 f = mix(fillTop, fillBot, clamp(local.y / size.y, 0.0, 1.0));\n"
            + "    float bw = inWidth * k;\n"
            + "    float wTop = clamp(-n.y, 0.0, 1.0), wBot = clamp(n.y, 0.0, 1.0), wSide = abs(n.x);\n"
            + "    f = over(f, vec4(inSide.rgb, inSide.a * wSide * band(e, bw)));\n"
            + "    f = over(f, vec4(inBot.rgb, inBot.a * wBot * band(e, bw)));\n"
            + "    f = over(f, vec4(inTop.rgb, inTop.a * wTop * band(e, bw * 1.3)));\n"
            + "    f = over(f, vec4(ring.rgb, ring.a * band(e, 0.8 * k)));\n"
            + "    outc += vec4(f.rgb * f.a, f.a) * cov;\n"
            + "  }\n"
            + "  gl_FragColor = outc * opacity;\n"
            + "}\n";

    private static final String BLUR_FRAG = "#version 120\n"
            + "uniform sampler2D tex; uniform vec2 texel; uniform vec2 dir; uniform float sigma; uniform float grade; uniform vec2 colour;\n"
            + "void main() {\n"
            + "  vec2 uv = gl_TexCoord[0].st;\n"
            + "  float stepPx = max(1.0, sigma * 3.0 / 24.0);\n"
            + "  vec3 acc = texture2D(tex, uv).rgb; float wsum = 1.0;\n"
            + "  for (int i = 1; i <= 24; i++) {\n"
            + "    float x = float(i) * stepPx;\n"
            + "    if (x > sigma * 3.0) break;\n"
            + "    float w = exp(-x * x / (2.0 * sigma * sigma));\n"
            + "    vec2 o = dir * texel * x;\n"
            + "    acc += (texture2D(tex, uv + o).rgb + texture2D(tex, uv - o).rgb) * w;\n"
            + "    wsum += 2.0 * w;\n"
            + "  }\n"
            + "  vec3 col = acc / wsum;\n"
            + "  if (grade > 0.5) { float l = dot(col, vec3(0.2126, 0.7152, 0.0722)); col = clamp(mix(vec3(l), col, colour.x) * colour.y, 0.0, 1.0); }\n"
            + "  gl_FragColor = vec4(col, 1.0);\n"
            + "}\n";

    private static final String ICON_FRAG = "#version 120\n"
            + "uniform sampler2D tex; uniform vec4 colour; uniform float opacity;\n"
            + "void main() {\n"
            + "  vec4 t = texture2D(tex, gl_TexCoord[0].st);\n"
            + "  float chroma = max(t.r, max(t.g, t.b)) - min(t.r, min(t.g, t.b));\n"
            + "  float a = clamp((chroma - 0.12) * 2.4, 0.0, 1.0) * t.a * colour.a * opacity;\n"
            + "  gl_FragColor = vec4(colour.rgb * a, a);\n"
            + "}\n";
}
