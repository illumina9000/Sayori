/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.utils.render.hud;

import ddlc.yuri.managers.impl.ColorManager;
import ddlc.yuri.modules.impl.render.ClickGUIModule;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import java.awt.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public class AnimatedBackground {
    private static final float TAU = (float)Math.PI * 2;
    private static final int SEGMENTS = 16;
    private final ResourceLocation image;
    private final float aspect;
    private float speed = 20.0f;
    private float parallaxStrength = 0.007f;
    private boolean glow = true;
    private boolean vignette = true;
    private boolean checked;
    private boolean available;
    private float time;
    private float parallaxX = 0.0f;
    private float parallaxY = 0.0f;
    private long lastFrame = -1L;

    public AnimatedBackground(ResourceLocation image) {
        this(image, 1.7777778f);
    }

    public AnimatedBackground(ResourceLocation image, float aspect) {
        this.image = image;
        this.aspect = aspect;
    }

    public AnimatedBackground setSpeed(float speed) {
        this.speed = speed;
        return this;
    }

    public AnimatedBackground setParallaxStrength(float strength) {
        this.parallaxStrength = strength;
        return this;
    }

    public AnimatedBackground setGlow(boolean glow) {
        this.glow = glow;
        return this;
    }

    public AnimatedBackground setVignette(boolean vignette) {
        this.vignette = vignette;
        return this;
    }

    public boolean isAvailable() {
        if (!this.checked) {
            this.checked = true;
            try {
                Minecraft.getMinecraft().getResourceManager().getResource(this.image);
                this.available = true;
            }
            catch (Exception e) {
                this.available = false;
            }
        }
        return this.available;
    }

    public void reset() {
        this.checked = false;
        this.time = 0.0f;
        this.parallaxX = 0.5f;
        this.parallaxY = 0.5f;
        this.lastFrame = -1L;
    }

    public void render(float w, float h, float mouseX, float mouseY, float alpha) {
        float coverH;
        float coverW;
        if (alpha <= 0.0f || !this.isAvailable()) {
            return;
        }
        long now = System.nanoTime();
        float dt = this.lastFrame < 0L ? 0.0f : Math.min(0.1f, (float)(now - this.lastFrame) / 1.0E9f);
        this.lastFrame = now;
        this.time += dt * this.speed;
        float follow = Math.min(1.0f, dt * 6.0f);
        this.parallaxX += (mouseX / w - this.parallaxX) * follow;
        this.parallaxY += (mouseY / h - this.parallaxY) * follow;
        float px = (this.parallaxX - 0.5f) * -2.0f * w * this.parallaxStrength;
        float py = (this.parallaxY - 0.5f) * -2.0f * h * this.parallaxStrength;
        if (w / h > this.aspect) {
            coverW = w;
            coverH = w / this.aspect;
        } else {
            coverH = h;
            coverW = h * this.aspect;
        }
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.enableTexture2D();
        Minecraft.getMinecraft().getTextureManager().bindTexture(this.image);
        float w1 = 0.044879895f;
        float w2 = (float)Math.PI / 90;
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        boolean themed = ClickGUIModule.menuBackground.getValue() == ClickGUIModule.MenuBackground.THEME;
        Color first = ColorManager.getColors().getFirst();
        Color second = ColorManager.getColors().getSecond();
        if (themed) {
            LiquidGlass.beginThemeTint(first.getRGB(), second.getRGB());
        }
        this.drawLayer(w, h, coverW, coverH, (float)Math.sin(this.time * w1) * 0.015f * w + px, (float)Math.cos(this.time * w1 * 0.7f) * 0.015f * h + py, 1.03f + 0.015f * (float)Math.sin(this.time * w1 * 0.5f), 0.0f, false, 1.0f, 1.0f, 1.0f, alpha);
        GlStateManager.tryBlendFuncSeparate(1, 769, 1, 0);
        this.drawLayer(w, h, coverW, coverH, (float)Math.cos(this.time * w2) * 0.02f * w + px * 1.2f, (float)Math.sin(this.time * w2 * 0.8f) * 0.02f * h + py * 1.2f, 1.06f + 0.02f * (float)Math.cos(this.time * w2 * 0.6f), 0.0f, false, themed ? (float)second.getRed() / 255.0f * 0.8f * alpha : 0.45f * alpha, themed ? (float)second.getGreen() / 255.0f * 0.8f * alpha : 0.2f * alpha, themed ? (float)second.getBlue() / 255.0f * 0.8f * alpha : 0.55f * alpha, 1.0f);
        if (themed) {
            LiquidGlass.endThemeTint();
        }
        this.glowColor = themed ? first : null;
        if (this.glow) {
            this.drawGlow(w, h, alpha);
        }
        if (this.vignette) {
            this.drawVignette(w, h, alpha);
        }
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        this.resetColor();
    }

    private Color glowColor;

    private void drawLayer(float w, float h, float coverW, float coverH, float dx, float dy, float scale, float rotation, boolean mirror, float r, float g, float b, float a) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(w / 2.0f + dx, h / 2.0f + dy, 0.0f);
        GlStateManager.rotate(rotation, 0.0f, 0.0f, 1.0f);
        GlStateManager.scale(scale, scale, 1.0f);
        GlStateManager.color(r, g, b, a);
        float hw = coverW / 2.0f;
        float hh = coverH / 2.0f;
        float u0 = mirror ? 1.0f : 0.0f;
        float u1 = mirror ? 0.0f : 1.0f;
        GL11.glBegin(7);
        GL11.glTexCoord2f(u0, 0.0f);
        GL11.glVertex2f(-hw, -hh);
        GL11.glTexCoord2f(u0, 1.0f);
        GL11.glVertex2f(-hw, hh);
        GL11.glTexCoord2f(u1, 1.0f);
        GL11.glVertex2f(hw, hh);
        GL11.glTexCoord2f(u1, 0.0f);
        GL11.glVertex2f(hw, -hh);
        GL11.glEnd();
        GlStateManager.popMatrix();
    }

    private void drawGlow(float w, float h, float alpha) {
        float pulse = 0.5f + 0.5f * (float)Math.sin(this.time / 10.0f * ((float)Math.PI * 2) / 9.0f);
        float a = (0.12f + 0.28f * pulse) * alpha;
        float grow = 1.0f + 0.15f * pulse;
        float cx = w * 0.55f;
        float cy = h * 0.45f;
        float rx = w * 0.6f * grow;
        float ry = h * 0.5f * grow;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(770, 1);
        GL11.glShadeModel(7425);
        GL11.glBegin(6);
        float gr = this.glowColor != null ? (float)this.glowColor.getRed() / 255.0f : 0.66f;
        float gg = this.glowColor != null ? (float)this.glowColor.getGreen() / 255.0f : 0.33f;
        float gb = this.glowColor != null ? (float)this.glowColor.getBlue() / 255.0f : 0.97f;
        GL11.glColor4f(gr, gg, gb, a);
        GL11.glVertex2f(cx, cy);
        GL11.glColor4f(gr, gg, gb, 0.0f);
        for (int i = 0; i <= 16; ++i) {
            float ang = (float)Math.PI * 2 * (float)i / 16.0f;
            GL11.glVertex2f(cx + (float)Math.cos(ang) * rx, cy + (float)Math.sin(ang) * ry);
        }
        GL11.glEnd();
        this.resetColor();
    }

    private void drawVignette(float w, float h, float alpha) {
        float cx = w / 2.0f;
        float cy = h / 2.0f;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glShadeModel(7425);
        GL11.glBegin(5);
        for (int i = 0; i <= 16; ++i) {
            float ang = (float)Math.PI * 2 * (float)i / 16.0f;
            float cos = (float)Math.cos(ang);
            float sin = (float)Math.sin(ang);
            GL11.glColor4f(0.0f, 0.0f, 0.0f, 0.0f);
            GL11.glVertex2f(cx + cos * w * 0.42f, cy + sin * h * 0.42f);
            GL11.glColor4f(0.0f, 0.0f, 0.0f, 0.7f * alpha);
            GL11.glVertex2f(cx + cos * w * 0.8f, cy + sin * h * 0.8f);
        }
        GL11.glEnd();
        this.resetColor();
    }

    private void resetColor() {
        GlStateManager.color(0.0f, 0.0f, 0.0f, 0.0f);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }
}

