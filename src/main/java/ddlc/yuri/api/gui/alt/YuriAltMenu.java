/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.api.gui.alt;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.api.gui.alt.comp.CustomTextBox;
import ddlc.yuri.api.gui.alt.comp.MicrosoftOAuthTranslation;
import ddlc.yuri.api.gui.alt.comp.SessionChanger;
import ddlc.yuri.api.gui.alt.comp.TokenEncryption;
import ddlc.yuri.api.gui.main.YuriMenu;
import ddlc.yuri.utils.render.FontUtils;
import ddlc.yuri.modules.impl.render.ClickGUIModule;
import ddlc.yuri.utils.render.RoundedUtils;
import ddlc.yuri.utils.render.glass.GlassWidgets;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import ddlc.yuri.utils.render.glass.Shape;
import org.lwjgl.input.Mouse;
import ddlc.yuri.utils.render.hud.AnimatedBackground;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Scanner;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Session;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public class YuriAltMenu
extends GuiScreen {
    private static final Color BASE_BG = YuriMenu.BASE_BG;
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
    private static final Color DANGER = new Color(232, 90, 90);
    private static final Color SUCCESS = new Color(90, 210, 130);
    private static final Color MUTED = new Color(170, 160, 185);
    private static final Color PANEL_FILL = new Color(10, 9, 13, 175);
    private static final ResourceLocation BACKGROUND = new ResourceLocation("yuri/gui/menu/background.jpg");
    private static final ResourceLocation PLACEHOLDER_HEAD = new ResourceLocation("yuri/gui/steve.png");
    private static final String NUMBERS = "0123456789";
    private static final String LETTERS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final SecureRandom RANDOM_SOURCE = new SecureRandom();
    private final AnimatedBackground animatedBackground = new AnimatedBackground(BACKGROUND);
    private static final float PANEL_RADIUS = 12.0f;
    private static final float BUTTON_RADIUS = 6.0f;
    private static final float BACK_RADIUS = 11.0f;
    private static final int MAX_PANEL_WIDTH = 360;
    private static final int PANEL_PADDING = 14;
    private static final int FIELD_HEIGHT = 22;
    private static final int GAP = 6;
    private static final int SMALL_BUTTON_WIDTH = 56;
    private static final int ROW_HEIGHT = 26;
    private static final int ROW_STRIDE = 28;
    private static final int HEAD_SIZE = 18;
    private static final int BTN_LOGIN = 0;
    private static final int BTN_RANDOM = 1;
    private static final int BTN_TOKEN = 2;
    private static final int BTN_MS = 3;
    private static final int BTN_BACK = 4;
    private final float[] hover = new float[5];
    private float parallaxX = 0.5f;
    private float parallaxY = 0.5f;
    private long lastFrame;
    private long openTime;
    private float fade = 1.0f;
    private boolean hasBackground;
    private final ArrayList<Integer> selectedAlts = new ArrayList();
    private final ArrayList<String> alts = new ArrayList();
    private final Map<String, ResourceLocation> headCache = new HashMap<String, ResourceLocation>();
    private final Map<String, Boolean> headLoading = new HashMap<String, Boolean>();
    private final Map<String, Integer> headTries = new HashMap<String, Integer>();
    private CustomTextBox username;
    private CustomTextBox tokenField;
    private int scrollOffset = 0;
    private float scrollAnim = 0.0f;
    private String statusString = "";
    private boolean statusIsError = false;
    private boolean isLoggingIn = false;
    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;
    private int colX;
    private int colW;
    private int titleY;
    private int statusY;
    private int userRowY;
    private int tokenRowY;
    private int msRowY;
    private int loginBtnX;
    private int randomBtnX;
    private int tokenBtnX;
    private int listY;
    private int listH;
    private int deleteX;
    private int deleteW;
    private int backCx;
    private int backCy;

    @Override
    public void initGui() {
        this.alts.clear();
        this.loadAltsFromFile();
        this.selectedAlts.clear();
        this.buttonList.clear();
        this.scrollOffset = 0;
        this.scrollAnim = 0.0f;
        this.username = new CustomTextBox(0, 0, 0, 22);
        this.username.setPlaceholder("Username");
        this.tokenField = new CustomTextBox(0, 0, 0, 22);
        this.tokenField.setPlaceholder("Access / Refresh token");
        ScaledResolution sr = new ScaledResolution(this.mc);
        for (int i = 0; i < this.hover.length; ++i) {
            this.hover[i] = 0.0f;
        }
        this.parallaxX = 0.5f;
        this.parallaxY = 0.5f;
        this.lastFrame = System.nanoTime();
        this.openTime = System.currentTimeMillis();
        this.hasBackground = this.resourceExists(BACKGROUND);
        super.initGui();
        this.computeLayout();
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

    private File getYuriDir() {
        File dir = new File(Minecraft.getMinecraft().mcDataDir, "Yuri");
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    private void appendLine(String fileName, String line) {
        File file = new File(this.getYuriDir(), fileName);
        try (FileWriter fw = new FileWriter(file, true);
             PrintWriter out = new PrintWriter(fw);){
            out.println(line);
        }
        catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void loadAltsFromFile() {
        File file = new File(this.getYuriDir(), "alts.txt");
        if (!file.exists()) {
            try {
                file.createNewFile();
            }
            catch (IOException e) {
                e.printStackTrace();
                return;
            }
        }
        try (BufferedReader br = new BufferedReader(new FileReader(file));){
            String line;
            while ((line = br.readLine()) != null) {
                if ((line = line.trim()).isEmpty() || !line.startsWith("cracked|") && !line.startsWith("microsoftOAuth|") && !line.startsWith("token|")) continue;
                this.alts.add(line);
            }
        }
        catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void saveAltsToFile() {
        File file = new File(this.getYuriDir(), "alts.txt");
        try (PrintWriter out = new PrintWriter(file);){
            for (String alt : this.alts) {
                out.println(alt);
            }
        }
        catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void computeLayout() {
        CustomFontRenderer regular = FontUtils.getFont("sf", 18);
        CustomFontRenderer small = FontUtils.getFont("sf", 14);
        this.panelW = Math.min(360, this.width - 24);
        this.panelX = (this.width - this.panelW) / 2;
        this.panelY = 40;
        this.panelH = Math.max(120, this.height - this.panelY - 26);
        this.colW = this.panelW - 28;
        this.colX = this.panelX + 14;
        this.backCx = 24;
        this.backCy = 22;
        this.titleY = this.panelY + 14;
        this.statusY = this.titleY + regular.getHeight() + 4;
        this.userRowY = this.statusY + small.getHeight() + 12;
        this.tokenRowY = this.userRowY + 22 + 6;
        this.msRowY = this.tokenRowY + 22 + 6;
        int userFieldW = this.colW - 112 - 12;
        this.username.xPosition = this.colX;
        this.username.yPosition = this.userRowY;
        this.username.setWidth(userFieldW);
        this.loginBtnX = this.colX + userFieldW + 6;
        this.randomBtnX = this.loginBtnX + 56 + 6;
        int tokenFieldW = this.colW - 56 - 6;
        this.tokenField.xPosition = this.colX;
        this.tokenField.yPosition = this.tokenRowY;
        this.tokenField.setWidth(tokenFieldW);
        this.tokenBtnX = this.colX + tokenFieldW + 6;
        this.listY = this.msRowY + 22 + 16;
        this.listH = Math.max(28, this.panelY + this.panelH - 14 - this.listY);
        this.deleteW = small.getStringWidth("Delete " + this.selectedAlts.size()) + 4;
        this.deleteX = this.colX + this.colW - this.deleteW;
    }

    private int visibleRows() {
        return Math.max(1, this.listH / 28);
    }

    private int maxScroll() {
        return Math.max(0, this.alts.size() - this.visibleRows());
    }

    private void updateScroll() {
        this.scrollOffset = Math.min(this.maxScroll(), Math.max(0, this.scrollOffset));
        float diff = (float)this.scrollOffset - this.scrollAnim;
        this.scrollAnim = Math.abs(diff) < 0.005f ? (float)this.scrollOffset : (this.scrollAnim += diff * 0.25f);
        this.scrollAnim = Math.min((float)this.maxScroll(), Math.max(0.0f, this.scrollAnim));
    }

    private int argb(Color c, float alpha) {
        int a = (int)Math.max(0.0f, Math.min(255.0f, alpha * 255.0f));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a).getRGB();
    }

    private Color colorA(Color c, float alpha) {
        int a = (int)Math.max(0.0f, Math.min(255.0f, alpha * 255.0f));
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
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

    private void ringCircle(float cx, float cy, float r, float lineWidth, int argb) {
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glEnable(2848);
        GL11.glLineWidth(lineWidth);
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

    private void drawBackground(float mouseX, float mouseY, float dt, float fade) {
        float w = this.width;
        float h = this.height;
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        if (this.hasBackground) {
            this.animatedBackground.render(w, h, mouseX, mouseY, fade);
        }
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        Gui.drawRect(0, 0, (int)w, (int)h, this.argb(SHADE, 0.22f * fade));
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        refreshTheme();
        Gui.drawRect(0, 0, this.width, this.height, BASE_BG.getRGB());
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (float)(now - this.lastFrame) / 1.0E9f);
        this.lastFrame = now;
        this.parallaxX += ((float)mouseX / (float)this.width - this.parallaxX) * Math.min(1.0f, dt * 6.0f);
        this.parallaxY += ((float)mouseY / (float)this.height - this.parallaxY) * Math.min(1.0f, dt * 6.0f);
        float t = Math.min(1.0f, (float)(System.currentTimeMillis() - this.openTime) / 700.0f);
        this.fade = 1.0f - (float)Math.pow(1.0f - t, 3.0);
        this.drawBackground(dt, mouseX, mouseY, this.fade);
        this.computeLayout();
        this.updateScroll();
        CustomFontRenderer bold = FontUtils.getFont("sf-bold", 18);
        CustomFontRenderer regular = FontUtils.getFont("sf", 18);
        CustomFontRenderer small = FontUtils.getFont("sf", 14);
        boolean glass = ClickGUIModule.liquidGlass();
        if (glass) {
            LiquidGlass.surface(this.panelX, this.panelY, this.panelW, this.panelH, 22.0f, this.fade);
        } else {
            RoundedUtils.drawRoundOutline(this.panelX, this.panelY, this.panelW, this.panelH, 12.0f, -0.4f, this.colorA(PANEL_FILL, (float)PANEL_FILL.getAlpha() / 255.0f * this.fade), this.colorA(ACCENT_SOFT, 0.45f * this.fade));
        }
        this.drawBackButton(mouseX, mouseY);
        bold.drawString("Accounts", this.colX, this.titleY, this.argb(glass ? Color.WHITE : ACCENT, this.fade));
        String signed = Minecraft.getMinecraft().getSession().getUsername();
        small.drawString(signed, this.colX + this.colW - small.getStringWidth(signed), (float)this.titleY + (float)(regular.getHeight() - small.getHeight()) / 2.0f, this.argb(MUTED, this.fade));
        if (!this.selectedAlts.isEmpty()) {
            boolean deleteHovered = this.isMouseOverButton(mouseX, mouseY, this.deleteX, this.statusY - 2, this.deleteW, small.getHeight() + 4);
            small.drawString("Delete " + this.selectedAlts.size(), this.deleteX, this.statusY, this.argb(deleteHovered ? Color.WHITE : DANGER, this.fade));
        }
        if (this.statusString != null && !this.statusString.isEmpty()) {
            int statusMax = this.colW - (this.selectedAlts.isEmpty() ? 0 : this.deleteW + 6);
            small.drawString(this.fit(small, this.statusString, statusMax), this.colX, this.statusY, this.argb(this.statusIsError ? DANGER : MUTED, this.fade));
        }
        this.username.drawTextBox();
        this.tokenField.drawTextBox();
        this.drawButton(0, this.loginBtnX, this.userRowY, 56, "Login", mouseX, mouseY, !this.isLoggingIn, true);
        this.drawButton(1, this.randomBtnX, this.userRowY, 56, "Random", mouseX, mouseY, true, false);
        this.drawButton(2, this.tokenBtnX, this.tokenRowY, 56, "Token", mouseX, mouseY, !this.isLoggingIn, false);
        this.drawButton(3, this.colX, this.msRowY, this.colW, "Microsoft", mouseX, mouseY, !this.isLoggingIn, false);
        this.drawList(mouseX, mouseY);
        float footerY = (float)(this.height - small.getHeight()) - 3.0f;
        if (glass) {
            this.drawGlassFooter(small);
            super.drawScreen(mouseX, mouseY, partialTicks);
            return;
        }
        small.drawString("Sayori 1.3.1", 4.0f, footerY, this.argb(FOOTER, 0.8f * this.fade));
        String tips = "Alt+Click select  \u00b7  Alt+A all  \u00b7  Alt+Backspace delete";
        small.drawString(tips, (float)this.width / 2.0f - (float)small.getStringWidth(tips) / 2.0f, footerY, this.argb(FOOTER, 0.55f * this.fade));
        String credits = "Brought to you by: unlegit!";
        small.drawString(credits, (float)(this.width - small.getStringWidth(credits)) - 4.0f, footerY, this.argb(FOOTER, 0.8f * this.fade));
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private final Object[] buttonKeys = new Object[]{new Object(), new Object(), new Object(), new Object(), new Object()};

    private void drawGlassFooter(CustomFontRenderer small) {
        GlassWidgets.footerPills("Sayori 1.3.1", "Alt+Click select  ·  Alt+A all  ·  Alt+Backspace delete", "Brought to you by: unlegit!", (float)this.width, (float)this.height, this.fade);
    }

    private boolean overBack(int mouseX, int mouseY) {
        float dx = mouseX - this.backCx;
        float dy = mouseY - this.backCy;
        return dx * dx + dy * dy <= 121.0f;
    }

    private void drawBackButton(int mouseX, int mouseY) {
        boolean over = this.overBack(mouseX, mouseY);
        this.hover[4] = this.hover[4] + ((over ? 1.0f : 0.0f) - this.hover[4]) * 0.2f;
        float hv = this.hover[4];
        float r = 11.0f + hv * 2.0f;
        CustomFontRenderer medium = FontUtils.getFont("sf", 18);
        if (ClickGUIModule.liquidGlass()) {
            float[] sq = GlassWidgets.squish(this.hover, over && Mouse.isButtonDown(0));
            float rw = 11.0f * sq[0];
            float rh = 11.0f * sq[1];
            LiquidGlass.shape(this.backCx - rw, this.backCy - rh, rw * 2.0f, rh * 2.0f, Math.min(rw, rh), Shape.CONTROL, this.fade * (1.0f - hv));
            LiquidGlass.shape(this.backCx - rw, this.backCy - rh, rw * 2.0f, rh * 2.0f, Math.min(rw, rh), Shape.CONTROL_HOVER, this.fade * hv);
            float c = 3.2f;
            GlassWidgets.lines(LiquidGlass.CTRL_FG, this.fade, 1.6f, new float[]{this.backCx + c * 0.5f, this.backCy - c, this.backCx - c * 0.5f, this.backCy, this.backCx + c * 0.5f, this.backCy + c});
            return;
        }
        this.fillCircle(this.backCx, this.backCy, r, this.argb(BUTTON_FILL, (0.78f + 0.12f * hv) * this.fade));
        this.ringCircle(this.backCx, this.backCy, r, 1.4f, this.argb(ACCENT_SOFT, (0.35f + 0.55f * hv) * this.fade));
        medium.drawCenteredString("<", this.backCx - 2, (float)this.backCy - (float)medium.getHeight() / 2.0f, this.argb(ACCENT, (0.8f + 0.2f * hv) * this.fade));
    }

    private String fit(CustomFontRenderer font, String text, int maxWidth) {
        if (font.getStringWidth(text) <= maxWidth) {
            return text;
        }
        String cut = text;
        while (cut.length() > 1 && font.getStringWidth(cut + "..") > maxWidth) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "..";
    }

    private void drawButton(int idx, int x, int y, int w, String label, int mouseX, int mouseY, boolean enabled, boolean primary) {
        boolean over = enabled && this.isMouseOverButton(mouseX, mouseY, x, y, w, 22);
        int n = idx;
        this.hover[n] = this.hover[n] + ((over ? 1.0f : 0.0f) - this.hover[idx]) * 0.2f;
        float hv = this.hover[idx];
        float fillAlpha = (enabled ? 0.55f + 0.3f * hv : 0.35f) * this.fade;
        float ringAlpha = (enabled ? 0.35f + 0.55f * hv : 0.2f) * this.fade;
        if (ClickGUIModule.liquidGlass()) {
            boolean held = over && Mouse.isButtonDown(0);
            float[] sq = GlassWidgets.squish(this.buttonKeys[idx], held);
            float sw = (float)w * sq[0];
            float sh = 22.0f * sq[1];
            float bx = (float)x + ((float)w - sw) / 2.0f;
            float by = (float)y + (22.0f - sh) / 2.0f;
            if (!enabled) {
                LiquidGlass.shape(bx, by, sw, sh, sh / 2.0f, Shape.WELL, this.fade);
            } else {
                LiquidGlass.shape(bx, by, sw, sh, sh / 2.0f, primary ? Shape.PRIMARY : Shape.CONTROL, this.fade * (1.0f - hv));
                LiquidGlass.shape(bx, by, sw, sh, sh / 2.0f, Shape.CONTROL_HOVER, this.fade * hv);
            }
            CustomFontRenderer boldFont = FontUtils.getFont("sf-bold", 18);
            String text = this.fit(boldFont, label, w - 10);
            int ink = enabled ? 0xFF111111 : 0x99FFFFFF;
            boldFont.drawString(text, (float)x + (float)(w - boldFont.getStringWidth(text)) / 2.0f, (float)y + (float)(22 - boldFont.getHeight()) / 2.0f + 0.5f, this.argb(new Color(ink, true), (float)(ink >>> 24) / 255.0f * this.fade));
            return;
        }
        Color ring = primary ? ACCENT : ACCENT_SOFT;
        RoundedUtils.drawRoundOutline(x, y, w, 22.0f, 6.0f, -0.4f, this.colorA(BUTTON_FILL, fillAlpha), this.colorA(ring, ringAlpha));
        CustomFontRenderer font = FontUtils.getFont("sf", 18);
        String text = this.fit(font, label, w - 8);
        Color textColor = !enabled ? MUTED : (primary || hv > 0.5f ? ACCENT : Color.WHITE);
        float textAlpha = (enabled ? 0.8f + 0.2f * hv : 0.6f) * this.fade;
        font.drawString(text, (float)x + (float)(w - font.getStringWidth(text)) / 2.0f, (float)y + (float)(22 - font.getHeight()) / 2.0f, this.argb(textColor, textAlpha));
    }

    private static String typeLabel(String type) {
        switch (type) {
            case "microsoftOAuth": {
                return "Microsoft";
            }
            case "token": {
                return "Token";
            }
        }
        return "Cracked";
    }

    private void drawList(int mouseX, int mouseY) {
        int index;
        CustomFontRenderer regular = FontUtils.getFont("sf", 18);
        CustomFontRenderer small = FontUtils.getFont("sf", 14);
        boolean glass = ClickGUIModule.liquidGlass();
        if (glass) {
            LiquidGlass.shape(this.colX + 4, this.listY - 8, this.colW - 8, 0.75f, 0.0f, Shape.DIVIDER, this.fade);
        } else {
            Gui.drawRect(this.colX, this.listY - 8, this.colX + this.colW, this.listY - 7, this.argb(ACCENT_SOFT, 0.3f * this.fade));
        }
        if (this.alts.isEmpty()) {
            regular.drawCenteredStringWithShadow("No accounts", (float)this.width / 2.0f, this.listY + 10, this.argb(glass ? new Color(255, 255, 255, 190) : MUTED, this.fade));
            return;
        }
        this.enableScissor(this.colX, this.listY, this.colW, this.listH);
        int firstRow = (int)Math.floor(this.scrollAnim);
        int shift = (int)((this.scrollAnim - (float)firstRow) * 28.0f);
        String current = Minecraft.getMinecraft().getSession().getUsername();
        for (int row = 0; row < this.visibleRows() + 2 && (index = firstRow + row) < this.alts.size(); ++row) {
            String altName;
            int y = this.listY + row * 28 - shift;
            String[] parts = this.alts.get(index).split("\\|", 4);
            String type = parts[0];
            boolean premium = type.equals("microsoftOAuth") || type.equals("token");
            String string = altName = parts.length > 1 ? parts[1] : "Unknown";
            String uuid = type.equals("token") && parts.length > 2 ? parts[2] : (premium ? altName : "");
            boolean selected = this.selectedAlts.contains(index);
            boolean hovered = mouseX >= this.colX && mouseX <= this.colX + this.colW && mouseY >= Math.max(y, this.listY) && mouseY <= Math.min(y + 26, this.listY + this.listH);
            boolean active = altName.equals(current);
            if (glass) {
                if (selected) {
                    LiquidGlass.shape(this.colX, y, this.colW, 26.0f, 13.0f, Shape.INDICATOR, this.fade);
                } else if (hovered) {
                    LiquidGlass.shape(this.colX, y, this.colW, 26.0f, 13.0f, Shape.HOVER, this.fade);
                }
            } else if (selected || hovered) {
                RoundedUtils.drawRoundOutline(this.colX, y, this.colW, 26.0f, 6.0f, -0.4f, this.colorA(selected ? ACCENT : BUTTON_FILL, (selected ? 0.18f : 0.55f) * this.fade), this.colorA(selected ? ACCENT : ACCENT_SOFT, (selected ? 0.8f : 0.35f) * this.fade));
            }
            this.loadHead(uuid);
            this.drawHead(this.colX + 6, y + 4, uuid, 18);
            String label = YuriAltMenu.typeLabel(type);
            int labelWidth = small.getStringWidth(label);
            int labelX = this.colX + this.colW - 10 - labelWidth;
            small.drawString(label, labelX, (float)y + (float)(26 - small.getHeight()) / 2.0f, this.argb(glass ? (selected ? new Color(17, 17, 17) : new Color(255, 255, 255)) : MUTED, glass ? (selected ? 0.7f : 0.6f) * this.fade : this.fade));
            int nameX = this.colX + 6 + 18 + 8;
            int nameMax = labelX - 8 - nameX;
            Color nameColor = glass ? (selected ? new Color(17, 17, 17) : (active ? new Color(52, 199, 89) : Color.WHITE)) : (selected ? ACCENT : (active ? SUCCESS : Color.WHITE));
            regular.drawString(this.fit(regular, altName, nameMax), nameX, (float)y + (float)(26 - regular.getHeight()) / 2.0f, this.argb(nameColor, this.fade));
        }
        this.disableScissor();
        if (this.maxScroll() > 0) {
            int trackX = this.colX + this.colW + 5;
            int thumbH = Math.max(16, this.listH * this.visibleRows() / this.alts.size());
            int thumbY = this.listY + (int)((float)(this.listH - thumbH) * this.scrollAnim / (float)this.maxScroll());
            if (glass) {
                LiquidGlass.shape(trackX, thumbY, 2.5f, thumbH, 1.25f, Shape.SCROLL_THUMB, this.fade);
            } else {
                Gui.drawRect(trackX, thumbY, trackX + 2, thumbY + thumbH, this.argb(ACCENT, 0.6f * this.fade));
            }
        }
    }

    public void loadHead(String uuid) {
        if (uuid == null || uuid.isEmpty()) {
            return;
        }
        if (this.headCache.containsKey(uuid)) {
            return;
        }
        if (this.headLoading.getOrDefault(uuid, false).booleanValue()) {
            return;
        }
        if (this.headTries.getOrDefault(uuid, 0) > 5) {
            return;
        }
        this.headLoading.put(uuid, true);
        this.headTries.put(uuid, this.headTries.getOrDefault(uuid, 0) + 1);
        this.headCache.put(uuid, PLACEHOLDER_HEAD);
        new Thread(() -> {
            try {
                URI uri = URI.create("https://mc-heads.net/avatar/" + uuid);
                URLConnection connection = uri.toURL().openConnection();
                connection.setRequestProperty("User-Agent", "Mozilla/5.0");
                connection.setRequestProperty("Accept", "image/png");
                BufferedImage image = ImageIO.read(connection.getInputStream());
                if (image == null) {
                    throw new IOException("Failed to read image");
                }
                this.mc.addScheduledTask(() -> {
                    DynamicTexture texture = new DynamicTexture(image);
                    ResourceLocation head = this.mc.getTextureManager().getDynamicTextureLocation("HEAD-" + uuid, texture);
                    this.headCache.put(uuid, head);
                    this.headLoading.put(uuid, false);
                });
            }
            catch (IOException e) {
                e.printStackTrace();
                this.headLoading.put(uuid, false);
            }
        }).start();
    }

    public void drawHead(int x, int y, String uuid, int size) {
        ResourceLocation head = uuid == null || uuid.isEmpty() ? PLACEHOLDER_HEAD : this.headCache.getOrDefault(uuid, PLACEHOLDER_HEAD);
        GlStateManager.color(1.0f, 1.0f, 1.0f, this.fade);
        RoundedUtils.drawRoundedImage(head, x, y, size, size, 3.0f);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private void enableScissor(int x, int y, int w, int h) {
        ScaledResolution sr = new ScaledResolution(this.mc);
        int scale = sr.getScaleFactor();
        GL11.glEnable(3089);
        GL11.glScissor(x * scale, (sr.getScaledHeight() - y - h) * scale, w * scale, h * scale);
    }

    private void disableScissor() {
        GL11.glDisable(3089);
    }

    private boolean isMouseOverButton(int mouseX, int mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
    }

    private void setStatus(String message, boolean isError) {
        this.statusString = message;
        this.statusIsError = isError;
    }

    private void deleteSelected() {
        if (this.selectedAlts.isEmpty()) {
            return;
        }
        this.selectedAlts.sort((a, b) -> b - a);
        for (int index : this.selectedAlts) {
            if (index < 0 || index >= this.alts.size()) continue;
            this.alts.remove(index);
        }
        this.selectedAlts.clear();
        this.saveAltsToFile();
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        boolean inList;
        this.username.mouseClicked(mouseX, mouseY, mouseButton);
        this.tokenField.mouseClicked(mouseX, mouseY, mouseButton);
        super.mouseClicked(mouseX, mouseY, mouseButton);
        CustomFontRenderer small = FontUtils.getFont("sf", 14);
        if (mouseButton == 0 && this.overBack(mouseX, mouseY)) {
            this.mc.displayGuiScreen(new YuriMenu());
            return;
        }
        if (!this.isLoggingIn && this.isMouseOverButton(mouseX, mouseY, this.loginBtnX, this.userRowY, 56, 22)) {
            this.handleCrackedLogin(this.username.getText());
            return;
        }
        if (this.isMouseOverButton(mouseX, mouseY, this.randomBtnX, this.userRowY, 56, 22)) {
            this.handleCrackedLogin(YuriAltMenu.generateRandomString());
            return;
        }
        if (!this.isLoggingIn && this.isMouseOverButton(mouseX, mouseY, this.tokenBtnX, this.tokenRowY, 56, 22)) {
            this.handleTokenLogin();
            return;
        }
        if (!this.isLoggingIn && this.isMouseOverButton(mouseX, mouseY, this.colX, this.msRowY, this.colW, 22)) {
            this.handleOAuthLogin();
            return;
        }
        if (!this.selectedAlts.isEmpty() && this.isMouseOverButton(mouseX, mouseY, this.deleteX, this.statusY - 2, this.deleteW, small.getHeight() + 4)) {
            this.deleteSelected();
            return;
        }
        boolean bl = inList = mouseX >= this.colX && mouseX < this.colX + this.colW && mouseY >= this.listY && mouseY < this.listY + this.listH;
        if (inList) {
            boolean inRow;
            int relY = mouseY - this.listY + (int)(this.scrollAnim * 28.0f);
            int index = relY / 28;
            boolean bl2 = inRow = relY % 28 < 26;
            if (inRow && index >= 0 && index < this.alts.size()) {
                if (GuiScreen.isAltKeyDown()) {
                    if (this.selectedAlts.contains(index)) {
                        this.selectedAlts.remove((Object)index);
                    } else {
                        this.selectedAlts.add(index);
                    }
                } else if (!this.isLoggingIn) {
                    this.loginWithAlt(this.alts.get(index));
                }
            }
        }
    }

    private void loginWithAlt(String alt) {
        String[] parts = alt.split("\\|");
        if (alt.startsWith("cracked|")) {
            SessionChanger.getInstance().setUserOffline(parts[1]);
            this.setStatus("Logged in with " + parts[1] + "!", false);
        } else if (alt.startsWith("microsoftOAuth|")) {
            this.loginWithStoredMicrosoftAlt(parts[1]);
        } else if (alt.startsWith("token|") && parts.length >= 4) {
            this.mc.setSession(new Session(parts[1], parts[2], parts[3], "mojang"));
            this.setStatus("Logged in with " + parts[1] + "!", false);
        }
    }

    private void loginWithStoredMicrosoftAlt(String user) {
        String refreshToken = this.loadRefreshToken(user);
        if (refreshToken == null) {
            this.setStatus("No stored token for " + user + "!", true);
            return;
        }
        this.isLoggingIn = true;
        this.setStatus("Authenticating " + user + "...", false);
        new Thread(() -> {
            try {
                MicrosoftOAuthTranslation.LoginData login = MicrosoftOAuthTranslation.login(refreshToken);
                this.mc.addScheduledTask(() -> {
                    if (login.isGood()) {
                        this.mc.setSession(new Session(login.username, login.uuid, login.mcToken, "microsoft"));
                        this.setStatus("Logged in with " + login.username + "!", false);
                    } else {
                        this.setStatus("Stored token for " + user + " is no longer valid!", true);
                    }
                    this.isLoggingIn = false;
                });
            }
            catch (Exception e) {
                e.printStackTrace();
                this.mc.addScheduledTask(() -> {
                    this.setStatus("Microsoft auth failed for " + user + "!", true);
                    this.isLoggingIn = false;
                });
            }
        }, "Stored Microsoft Alt Auth Worker").start();
    }

    private void handleTokenLogin() {
        if (this.isLoggingIn) {
            return;
        }
        String rawToken = this.tokenField.getText().trim();
        if (rawToken.isEmpty()) {
            this.setStatus("Enter a token first!", true);
            return;
        }
        this.isLoggingIn = true;
        if (MicrosoftOAuthTranslation.isRefreshToken(rawToken)) {
            this.handleRefreshTokenLogin(rawToken);
        } else {
            this.handleAccessTokenLogin(rawToken);
        }
    }

    private void handleRefreshTokenLogin(String refreshToken) {
        this.setStatus("Authenticating refresh token...", false);
        new Thread(() -> {
            try {
                MicrosoftOAuthTranslation.LoginData login = MicrosoftOAuthTranslation.login(refreshToken);
                this.mc.addScheduledTask(() -> {
                    if (login.isGood()) {
                        this.mc.setSession(new Session(login.username, login.uuid, login.mcToken, "microsoft"));
                        this.saveOAuthAltToFile(login.username, login.newRefreshToken != null ? login.newRefreshToken : refreshToken);
                        this.tokenField.setText("");
                        this.setStatus("Logged in via token as " + login.username + "!", false);
                    } else {
                        this.setStatus("Invalid refresh token!", true);
                    }
                    this.isLoggingIn = false;
                });
            }
            catch (Exception e) {
                e.printStackTrace();
                this.mc.addScheduledTask(() -> {
                    this.setStatus("Refresh token auth failed!", true);
                    this.isLoggingIn = false;
                });
            }
        }, "Refresh Token Auth Worker").start();
    }

    private void handleAccessTokenLogin(String rawToken) {
        this.setStatus("Authenticating token...", false);
        new Thread(() -> {
            try {
                URL profUrl = new URL("https://api.minecraftservices.com/minecraft/profile");
                HttpURLConnection profConn = (HttpURLConnection)profUrl.openConnection();
                profConn.setRequestMethod("GET");
                profConn.setRequestProperty("Authorization", "Bearer " + rawToken);
                int responseCode = profConn.getResponseCode();
                if (responseCode != 200) {
                    this.mc.addScheduledTask(() -> {
                        this.setStatus("Invalid token! (HTTP " + responseCode + ")", true);
                        this.isLoggingIn = false;
                    });
                    return;
                }
                StringBuilder profRespStr = new StringBuilder();
                try (Scanner profScan = new Scanner(profConn.getInputStream(), "UTF-8");){
                    while (profScan.hasNextLine()) {
                        profRespStr.append(profScan.nextLine());
                    }
                }
                JsonObject profileRes = new JsonParser().parse(profRespStr.toString()).getAsJsonObject();
                String profileName = profileRes.get("name").getAsString();
                String profileId = profileRes.get("id").getAsString();
                this.mc.addScheduledTask(() -> {
                    this.mc.setSession(new Session(profileName, profileId, rawToken, "mojang"));
                    this.saveTokenAltToFile(profileName, profileId, rawToken);
                    this.tokenField.setText("");
                    this.setStatus("Logged in via token as " + profileName + "!", false);
                    this.isLoggingIn = false;
                });
            }
            catch (Exception e) {
                e.printStackTrace();
                this.mc.addScheduledTask(() -> {
                    this.setStatus("Token auth failed!", true);
                    this.isLoggingIn = false;
                });
            }
        }, "Token Auth Worker").start();
    }

    private void saveTokenAltToFile(String name, String uuid, String mcToken) {
        String entry = "token|" + name + "|" + uuid + "|" + mcToken;
        this.appendLine("alts.txt", entry);
        this.alts.add(entry);
    }

    private void saveOAuthAltToFile(String username, String refreshToken) {
        String entry = "microsoftOAuth|" + username;
        this.appendLine("alts.txt", entry);
        this.alts.add(entry);
        this.appendLine("tokens.txt", username + "|" + TokenEncryption.encrypt(refreshToken));
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    private String loadRefreshToken(String username) {
        File file = new File(this.getYuriDir(), "tokens.txt");
        if (!file.exists()) {
            return null;
        }
        try (BufferedReader br = new BufferedReader(new FileReader(file));){
            String line;
            String[] parts;
            do {
                if ((line = br.readLine()) == null) return null;
            } while ((parts = line.split("\\|")).length != 2 || !parts[0].equals(username));
            String string = TokenEncryption.decrypt(parts[1]);
            return string;
        }
        catch (IOException e) {
            e.printStackTrace();
        }
        return null;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) {
            return;
        }
        this.scrollOffset = wheel > 0 ? Math.max(0, this.scrollOffset - 1) : Math.min(this.maxScroll(), this.scrollOffset + 1);
    }

    private void handleCrackedLogin(String loginUsername) {
        if (this.isLoggingIn || loginUsername.isEmpty()) {
            return;
        }
        this.isLoggingIn = true;
        this.mc.setSession(new Session(loginUsername, loginUsername, "0", "legacy"));
        this.saveCrackedToFile(loginUsername);
        this.setStatus("Logged in with " + loginUsername + "!", false);
        this.clearTextBoxes();
        this.isLoggingIn = false;
    }

    private void handleOAuthLogin() {
        if (this.isLoggingIn) {
            return;
        }
        this.isLoggingIn = true;
        this.setStatus("Awaiting response for Microsoft login...", false);
        MicrosoftOAuthTranslation.getRefreshToken(refreshToken -> {
            try {
                if (refreshToken != null) {
                    MicrosoftOAuthTranslation.LoginData login = MicrosoftOAuthTranslation.login(refreshToken);
                    if (login.isGood()) {
                        this.mc.setSession(new Session(login.username, login.uuid, login.mcToken, "microsoft"));
                        this.saveOAuthAltToFile(login.username, login.newRefreshToken);
                        this.setStatus("Logged in with " + login.username + "!", false);
                    } else {
                        this.setStatus("Failed to login with Microsoft OAuth!", true);
                    }
                } else {
                    this.setStatus("Failed to get refresh token!", true);
                }
            }
            finally {
                this.isLoggingIn = false;
            }
        });
    }

    private void saveCrackedToFile(String sessionUsername) {
        String entry = "cracked|" + sessionUsername;
        this.appendLine("alts.txt", entry);
        this.alts.add(entry);
    }

    public static String generateRandomString() {
        int i;
        StringBuilder result = new StringBuilder();
        for (i = 0; i < 4; ++i) {
            result.append(LETTERS.charAt(RANDOM_SOURCE.nextInt(LETTERS.length())));
        }
        for (i = 0; i < 4; ++i) {
            result.append(NUMBERS.charAt(RANDOM_SOURCE.nextInt(NUMBERS.length())));
        }
        return result.toString();
    }

    private void clearTextBoxes() {
        this.username.setText("");
        this.tokenField.setText("");
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        this.username.keyTyped(typedChar, keyCode);
        this.tokenField.keyTyped(typedChar, keyCode);
        if (this.tokenField.isFocused() && keyCode == 28) {
            this.handleTokenLogin();
            return;
        }
        if (GuiScreen.isAltKeyDown() && keyCode == 30) {
            this.selectedAlts.clear();
            for (int i = 0; i < this.alts.size(); ++i) {
                this.selectedAlts.add(i);
            }
            return;
        }
        if (GuiScreen.isAltKeyDown() && keyCode == 14) {
            this.deleteSelected();
            return;
        }
        super.keyTyped(typedChar, keyCode);
    }
}

