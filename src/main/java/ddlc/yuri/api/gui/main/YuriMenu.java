/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.api.gui.main;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.api.gui.alt.YuriAltMenu;
import ddlc.yuri.modules.impl.render.ClickGUIModule;
import ddlc.yuri.utils.render.FontUtils;
import ddlc.yuri.utils.render.glass.GlassWidgets;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import ddlc.yuri.utils.render.glass.Shape;
import ddlc.yuri.utils.render.glass.Spring;
import org.lwjgl.input.Mouse;
import ddlc.yuri.utils.render.RenderUtils;
import ddlc.yuri.utils.render.hud.AnimatedBackground;
import java.awt.Color;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Random;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSelectWorld;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public class YuriMenu
extends GuiScreen {
    public static final Color BASE_BG = new Color(10, 9, 13, 255);
    private static Color ACCENT = new Color(238, 152, 136);
    private static Color ACCENT_SOFT = new Color(214, 120, 120);
    private static final Color BUTTON_FILL = new Color(52, 50, 56);
    private static Color FOOTER = new Color(250, 205, 195);
    private static Color SHADE = new Color(36, 12, 14);

    /** Accent colours follow the theme (default: Sayori coral). */
    private static void refreshTheme() {
        Color first = ddlc.yuri.managers.impl.ColorManager.getColors().getFirst();
        Color second = ddlc.yuri.managers.impl.ColorManager.getColors().getSecond();
        ACCENT = first;
        ACCENT_SOFT = new Color((first.getRed() + second.getRed()) / 2, (first.getGreen() + second.getGreen()) / 2, (first.getBlue() + second.getBlue()) / 2);
        FOOTER = new Color(first.getRed() + (255 - first.getRed()) * 3 / 5, first.getGreen() + (255 - first.getGreen()) * 3 / 5, first.getBlue() + (255 - first.getBlue()) * 3 / 5);
        SHADE = new Color(second.getRed() / 5, second.getGreen() / 5, second.getBlue() / 5);
    }
    private static final ResourceLocation LOGO = new ResourceLocation("yuri/gui/menu/text_logo.png");
    private static final ResourceLocation YURI = new ResourceLocation("yuri/gui/logo.png");
    private static final ResourceLocation LINES = new ResourceLocation("yuri/gui/menu/splashes.txt");
    private static final ResourceLocation BACKGROUND = new ResourceLocation("yuri/gui/menu/background.jpg");
    private static final String[] LABELS = new String[]{"Singleplayer", "Multiplayer", "Account Manager", "Settings", "Exit"};
    private static final String[] ICONS = new String[]{"singleplayer.png", "multiplayer.png", "alt.png", "options.png", "shop.png"};
    private static final String[] FALLBACK = new String[]{"S", "M", "A", "O", "X"};
    private static final float RADIUS = 27.0f;
    private static final float GAP = 16.0f;
    private static final float LOGO_SIZE = 170.0f;
    private final AnimatedBackground animatedBackground = new AnimatedBackground(BACKGROUND);
    private long lastFrame;
    private final float[] hover = new float[5];
    private final boolean[] hasIcon = new boolean[5];
    private final ResourceLocation[] iconLocations = new ResourceLocation[5];
    private ScaledResolution sr;
    private float animX;
    private float animY;
    private long openTime;
    private String currentLine;

    @Override
    public void initGui() {
        this.sr = new ScaledResolution(this.mc);
        this.openTime = System.currentTimeMillis();
        Random rng = new Random();
        this.currentLine = this.pickLine(rng);
        this.lastFrame = System.nanoTime();
        for (int i = 0; i < ICONS.length; ++i) {
            this.iconLocations[i] = new ResourceLocation("yuri/gui/menu/" + ICONS[i]);
            this.hasIcon[i] = this.resourceExists(this.iconLocations[i]);
            this.hover[i] = 0.0f;
        }
    }

    private String pickLine(Random rng) {
        ArrayList<String> entries = new ArrayList<String>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(this.mc.getResourceManager().getResource(LINES).getInputStream(), StandardCharsets.UTF_8));){
            String line;
            while ((line = reader.readLine()) != null) {
                if ((line = line.trim()).isEmpty()) continue;
                entries.add(line);
            }
        }
        catch (Exception exception) {
            // empty catch block
        }
        if (entries.isEmpty()) {
            return null;
        }
        return (String)entries.get(rng.nextInt(entries.size()));
    }

    private boolean resourceExists(ResourceLocation location) {
        try {
            this.mc.getResourceManager().getResource(location);
            return true;
        }
        catch (Exception e) {
            return false;
        }
    }

    private void runAction(int index) {
        switch (index) {
            case 0: {
                this.mc.displayGuiScreen(new GuiSelectWorld(this));
                break;
            }
            case 1: {
                this.mc.displayGuiScreen(new GuiMultiplayer(this));
                break;
            }
            case 2: {
                this.mc.displayGuiScreen(new YuriAltMenu());
                break;
            }
            case 3: {
                this.mc.displayGuiScreen(new GuiOptions(this, this.mc.gameSettings));
                break;
            }
            case 4: {
                this.mc.shutdown();
            }
        }
    }

    private float buttonCenterX(float w, int index) {
        float total = (float)LABELS.length * 27.0f * 2.0f + (float)(LABELS.length - 1) * 16.0f;
        return w / 2.0f - total / 2.0f + 27.0f + (float)index * 70.0f;
    }

    private float buttonCenterY(float h) {
        return h / 2.0f + 52.0f;
    }

    private int argb(Color c, float alpha) {
        int a = (int)Math.max(0.0f, Math.min(255.0f, alpha * 255.0f));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a).getRGB();
    }

    private void setColor(int argb) {
        float a = (float)(argb >> 24 & 0xFF) / 255.0f;
        float r = (float)(argb >> 16 & 0xFF) / 255.0f;
        float g = (float)(argb >> 8 & 0xFF) / 255.0f;
        float b = (float)(argb & 0xFF) / 255.0f;
        GlStateManager.color(r, g, b, a);
    }

    private void fillCircle(float cx, float cy, float r, int argb) {
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        this.setColor(argb);
        GL11.glBegin(6);
        GL11.glVertex2f(cx, cy);
        for (int i = 0; i <= 64; ++i) {
            double ang = Math.PI * 2 * (double)i / 64.0;
            GL11.glVertex2f(cx + (float)Math.cos(ang) * r, cy + (float)Math.sin(ang) * r);
        }
        GL11.glEnd();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private void ringCircle(float cx, float cy, float r, float width, int argb) {
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glEnable(2848);
        GL11.glLineWidth(width);
        this.setColor(argb);
        GL11.glBegin(2);
        for (int i = 0; i < 64; ++i) {
            double ang = Math.PI * 2 * (double)i / 64.0;
            GL11.glVertex2f(cx + (float)Math.cos(ang) * r, cy + (float)Math.sin(ang) * r);
        }
        GL11.glEnd();
        GL11.glDisable(2848);
        GlStateManager.enableTexture2D();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        refreshTheme();
        this.sr = new ScaledResolution(this.mc);
        float w = this.sr.getScaledWidth();
        float h = this.sr.getScaledHeight();
        Gui.drawRect(0, 0, (int)w, (int)h, BASE_BG.getRGB());
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (float)(now - this.lastFrame) / 1.0E9f);
        this.lastFrame = now;
        float mx = w / 2.0f * 1.0E-5f;
        float my = h / 2.0f * 0.01f;
        this.animX += (mx - this.animX) * 0.05f;
        this.animY += (my - this.animY) * 0.05f;
        float t = Math.min(1.0f, (float)(System.currentTimeMillis() - this.openTime) / 700.0f);
        float fade = 1.0f - (float)Math.pow(1.0f - t, 3.0);
        this.drawBackground(w, h, mouseX, mouseY, dt, fade);
        if (ClickGUIModule.liquidGlass()) {
            this.drawGlassContent(w, h, mouseX, mouseY, fade);
        } else {
            this.drawContent(w, h, mouseX, mouseY, fade);
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawBackground(float w, float h, float mouseX, float mouseY, float dt, float fade) {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        this.animatedBackground.render(w, h, mouseX, mouseY, fade);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        Gui.drawRect(0, 0, (int)w, (int)h, this.argb(SHADE, 0.22f * fade));
    }

    private void drawContent(float w, float h, int mouseX, int mouseY, float fade) {
        float scale = (float)this.sr.getScaleFactor() / 2.0f;
        CustomFontRenderer small = FontUtils.getScaledFont("sf", 14, scale);
        CustomFontRenderer medium = FontUtils.getScaledFont("sf", 18, scale);
        if (small == null || medium == null) {
            return;
        }
        float cx = w / 2.0f;
        float logoY = h / 2.0f - 113.333336f + (1.0f - fade);
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1.0f, 1.0f, 1.0f, fade);
        RenderUtils.drawImage(LOGO, cx - 85.0f, logoY, 170.0f, 170.0f);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.popMatrix();
        float by = this.buttonCenterY(h) + (1.0f - fade) * 14.0f;
        int hovered = -1;
        for (int i = 0; i < LABELS.length; ++i) {
            float dy;
            boolean over;
            float bx = this.buttonCenterX(w, i);
            float dx = (float)mouseX - bx;
            boolean bl = over = dx * dx + (dy = (float)mouseY - this.buttonCenterY(h)) * dy <= 729.0f;
            if (over) {
                hovered = i;
            }
            int n = i;
            this.hover[n] = this.hover[n] + ((over ? 1.0f : 0.0f) - this.hover[i]) * 0.2f;
            float hv = this.hover[i];
            float r = 27.0f + hv * 2.5f;
            if (this.hasIcon[i]) {
                float size = r * 2.0f / 0.75f;
                GlStateManager.enableBlend();
                GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
                GlStateManager.color(1.0f, 1.0f, 1.0f, (0.8f + 0.12f * hv) * fade);
                GlStateManager.enableBlend();
                GlStateManager.blendFunc(770, 771);
                this.mc.getTextureManager().bindTexture(this.iconLocations[i]);
                Gui.drawModalRectWithCustomSizedTexture(bx - size / 2.0f, by - size / 2.0f, 0.0f, 0.0f, size, size, size, size);
                GlStateManager.disableBlend();
                GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
                continue;
            }
            this.fillCircle(bx, by, r, this.argb(BUTTON_FILL, (0.78f + 0.12f * hv) * fade));
            this.ringCircle(bx, by, r, 1.4f, this.argb(ACCENT_SOFT, (0.35f + 0.55f * hv) * fade));
            float gh = medium.getHeight();
            medium.drawCenteredString(FALLBACK[i], bx, by - gh / 2.0f, this.argb(ACCENT, (0.8f + 0.2f * hv) * fade));
        }
        if (hovered != -1) {
            small.drawCenteredString(LABELS[hovered], this.buttonCenterX(w, hovered), by + 27.0f + 10.0f, this.argb(Color.WHITE, 0.9f * fade));
        }
        if (this.currentLine != null) {
            medium.drawCenteredString(this.currentLine, cx, by + 27.0f + 34.0f, this.argb(Color.WHITE, 0.6f * fade));
        }
        float footerY = h - (float)small.getHeight() - 3.0f;
        small.drawString("Sayori 1.3.1 · a fork of Yuri by unlegit", 4.0f, footerY, this.argb(FOOTER, 0.8f * fade));
        String credits = "Brought to you by: unlegit!";
        small.drawString(credits, w - (float)small.getStringWidth(credits) - 4.0f, footerY, this.argb(FOOTER, 0.8f * fade));
    }

    // ===================================================================== liquid glass

    private static final float DOCK_BUTTON = 17.0f;
    private static final float DOCK_GAP = 9.0f;
    private static final float DOCK_PAD = 7.0f;
    private final Object[] dockKeys = new Object[]{new Object(), new Object(), new Object(), new Object(), new Object()};
    private final Spring labelSpring = Spring.spring();
    private int lastHovered = -1;

    private float dockWidth() {
        return (float)LABELS.length * DOCK_BUTTON * 2.0f + (float)(LABELS.length - 1) * DOCK_GAP + DOCK_PAD * 2.0f;
    }

    private float dockCenterX(float w, int index) {
        return w / 2.0f - this.dockWidth() / 2.0f + DOCK_PAD + DOCK_BUTTON + (float)index * (DOCK_BUTTON * 2.0f + DOCK_GAP);
    }

    private float dockCenterY(float h) {
        return h / 2.0f + 48.0f;
    }

    private int dockButtonAt(float w, float h, int mouseX, int mouseY) {
        for (int i = 0; i < LABELS.length; ++i) {
            float dx = (float)mouseX - this.dockCenterX(w, i);
            float dy = (float)mouseY - this.dockCenterY(h);
            if (dx * dx + dy * dy <= DOCK_BUTTON * DOCK_BUTTON) {
                return i;
            }
        }
        return -1;
    }

    private void drawGlassContent(float w, float h, int mouseX, int mouseY, float fade) {
        float scale = (float)this.sr.getScaleFactor() / 2.0f;
        CustomFontRenderer small = FontUtils.getScaledFont("sf", 14, scale);
        CustomFontRenderer medium = FontUtils.getScaledFont("sf", 18, scale);
        CustomFontRenderer bold = FontUtils.getScaledFont("sf-bold", 16, scale);
        if (small == null || medium == null || bold == null) {
            return;
        }
        float cx = w / 2.0f;
        float rise = (1.0f - fade) * 14.0f;
        float logoY = h / 2.0f - 128.0f + rise * 0.5f;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(1.0f, 1.0f, 1.0f, fade);
        RenderUtils.drawImage(LOGO, cx - 85.0f, logoY, 170.0f, 170.0f);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);

        float cy = this.dockCenterY(h) + rise;
        float dockW = this.dockWidth();
        float dockH = DOCK_BUTTON * 2.0f + DOCK_PAD * 2.0f;
        LiquidGlass.surface(cx - dockW / 2.0f, cy - dockH / 2.0f, dockW, dockH, dockH / 2.0f, fade);
        int hovered = this.dockButtonAt(w, h, mouseX, mouseY);
        boolean held = Mouse.isButtonDown(0);
        for (int i = 0; i < LABELS.length; ++i) {
            float bx = this.dockCenterX(w, i);
            float hv = GlassWidgets.hover(this.dockKeys[i], hovered == i);
            float[] sq = GlassWidgets.squish(this.dockKeys[i], hovered == i && held);
            float rw = DOCK_BUTTON * sq[0];
            float rh = DOCK_BUTTON * sq[1];
            LiquidGlass.shape(bx - rw, cy - rh, rw * 2.0f, rh * 2.0f, Math.min(rw, rh), Shape.CONTROL, fade * (1.0f - hv));
            LiquidGlass.shape(bx - rw, cy - rh, rw * 2.0f, rh * 2.0f, Math.min(rw, rh), Shape.CONTROL_HOVER, fade * hv);
            if (this.hasIcon[i]) {
                // the icon PNGs are magenta glyphs on a dark plate: keep only the glyph, in control ink
                float size = DOCK_BUTTON * 2.0f * 1.25f;
                LiquidGlass.inkIcon(this.iconLocations[i], bx - size / 2.0f, cy - size / 2.0f, size, size, LiquidGlass.CTRL_FG, fade);
            } else {
                medium.drawCenteredString(FALLBACK[i], bx, cy - (float)medium.getHeight() / 2.0f, this.argb(new Color(17, 17, 17), fade));
            }
        }
        // hovered label: a small glass pill that springs in under the dock
        if (hovered != -1) {
            this.lastHovered = hovered;
        }
        float shown = this.labelSpring.update(hovered != -1 ? 1.0f : 0.0f);
        if (this.lastHovered != -1 && shown > 0.01f) {
            String label = LABELS[this.lastHovered];
            float lw = (float)bold.getStringWidth(label) + 20.0f;
            float lh = (float)bold.getHeight() + 10.0f;
            float lx = this.dockCenterX(w, this.lastHovered) - lw / 2.0f;
            float ly = cy + dockH / 2.0f + 8.0f - (1.0f - shown) * 10.0f;
            float a = Math.max(0.0f, Math.min(1.0f, shown)) * fade;
            LiquidGlass.surface(lx, ly, lw, lh, lh / 2.0f, a, false);
            bold.drawCenteredString(label, lx + lw / 2.0f, ly + 5.5f, this.argb(Color.WHITE, a));
        }
        if (this.currentLine != null) {
            float lineY = Math.min(cy + dockH / 2.0f + 46.0f, h - (float)small.getHeight() - 8.0f - 16.0f - (float)medium.getHeight());
            if (lineY > cy + dockH / 2.0f + 4.0f) {
                medium.drawCenteredString(this.currentLine, cx, lineY, this.argb(Color.WHITE, 0.62f * fade));
            }
        }
        GlassWidgets.footerPills("Sayori 1.3.1  ·  a fork of Yuri by unlegit", null, "Brought to you by: unlegit!", w, h, fade);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mouseButton == 0 && ClickGUIModule.liquidGlass()) {
            int index = this.dockButtonAt(this.sr.getScaledWidth(), this.sr.getScaledHeight(), mouseX, mouseY);
            if (index != -1) {
                this.runAction(index);
                return;
            }
            super.mouseClicked(mouseX, mouseY, mouseButton);
            return;
        }
        if (mouseButton == 0) {
            float w = this.sr.getScaledWidth();
            float h = this.sr.getScaledHeight();
            for (int i = 0; i < LABELS.length; ++i) {
                float dy;
                float dx = (float)mouseX - this.buttonCenterX(w, i);
                if (!(dx * dx + (dy = (float)mouseY - this.buttonCenterY(h)) * dy <= 729.0f)) continue;
                this.runAction(i);
                return;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }
}

