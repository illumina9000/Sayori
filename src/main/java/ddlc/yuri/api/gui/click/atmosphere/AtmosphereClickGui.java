/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.api.gui.click.atmosphere;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereDraw;
import ddlc.yuri.api.gui.click.atmosphere.AtmosphereLayout;
import ddlc.yuri.api.gui.click.atmosphere.AtmospherePalette;
import ddlc.yuri.api.gui.click.atmosphere.CategoryTab;
import ddlc.yuri.api.gui.click.atmosphere.config.ConfigTab;
import ddlc.yuri.api.gui.click.atmosphere.search.SearchTab;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.impl.render.ClickGUIModule;
import ddlc.yuri.utils.misc.IMinecraft;
import ddlc.yuri.utils.render.ScaleUtils;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

public class AtmosphereClickGui
extends GuiScreen
implements IMinecraft {
    private static final float OPEN_FRAMES = 12.0f;
    private static final float CLOSE_FRAMES = 5.0f;
    private static final float STAGGER = 0.06f;
    private static final float SCROLL_STEP = 216.0f;
    public static String toolTip;
    private final List<CategoryTab> tabs = new CopyOnWriteArrayList<CategoryTab>();
    private AtmosphereLayout layout;
    private float progress;
    private boolean closing;
    private float laidOutWidth = -1.0f;
    private float laidOutHeight = -1.0f;
    private boolean laidOutGlass;
    private final Minecraft mc = Minecraft.getMinecraft();

    @Override
    public void initGui() {
        super.initGui();
        this.progress = 0.0f;
        this.closing = false;
        toolTip = null;
        this.build();
        this.laidOutWidth = -1.0f;
    }

    private void build() {
        this.tabs.clear();
        this.tabs.add(new SearchTab());
        for (ModuleCategory category : ModuleCategory.values()) {
            if (Yuri.INSTANCE.getModuleManager().getModulesForCategory(category).isEmpty()) continue;
            this.tabs.add(new CategoryTab(category));
        }
        this.tabs.add(new ConfigTab());
    }

    private void layout() {
        float width = this.viewWidth();
        float height = this.viewHeight();
        boolean glass = ClickGUIModule.liquidGlass();
        if (this.layout != null && glass == this.laidOutGlass && Math.abs(width - this.laidOutWidth) < 0.5f && Math.abs(height - this.laidOutHeight) < 0.5f) {
            return;
        }
        this.laidOutGlass = glass;
        this.laidOutWidth = width;
        this.laidOutHeight = height;
        this.layout = new AtmosphereLayout(AtmosphereLayout.fitScale(width, this.tabs.size()));
        float x = (width - AtmosphereLayout.stripWidth(this.tabs.size(), this.layout.scale)) / 2.0f;
        float y = glass ? Math.max(8.0f, height * 0.03f) : Math.max(3.0f, height * 0.02f);
        for (CategoryTab tab : this.tabs) {
            tab.applyLayout(this.layout, x, y);
            x += this.layout.panelWidth + this.layout.gap;
        }
    }

    private float viewWidth() {
        return (float)new ScaledResolution(this.mc).getScaledWidth() / ScaleUtils.getScale(this.mc);
    }

    private float viewHeight() {
        return (float)new ScaledResolution(this.mc).getScaledHeight() / ScaleUtils.getScale(this.mc);
    }

    private void advance() {
        if (this.closing) {
            this.progress -= 0.2f;
            if (this.progress <= 0.0f) {
                this.progress = 0.0f;
                this.mc.displayGuiScreen(null);
            }
            return;
        }
        this.progress = Math.min(1.0f, this.progress + 0.083333336f);
    }

    private float slice(int index) {
        int last = this.tabs.size() - 1;
        float t = this.progress * (1.0f + 0.06f * (float)last) - 0.06f * (float)index;
        t = Math.max(0.0f, Math.min(1.0f, t));
        // glass panels unfold with the kit's springy overshoot
        return ClickGUIModule.liquidGlass() && !this.closing ? AtmosphereClickGui.easeOutBack(t) : AtmosphereClickGui.easeOutCubic(t);
    }

    private float alpha() {
        return Math.min(1.0f, this.progress * 2.5f);
    }

    private static float easeOutCubic(float t) {
        float inverse = 1.0f - t;
        return 1.0f - inverse * inverse * inverse;
    }

    private static float easeOutBack(float t) {
        float c1 = 1.25f;
        float c3 = c1 + 1.0f;
        float u = t - 1.0f;
        return 1.0f + c3 * u * u * u + c1 * u * u;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.advance();
        if (this.mc.currentScreen != this) {
            return;
        }
        AtmospherePalette.apply(ClickGUIModule.liquidGlass());
        this.layout();
        int[] scaled = ScaleUtils.getScaledMouseCoordinates(this.mc, mouseX, mouseY);
        int scaledMouseX = scaled[0];
        int scaledMouseY = scaled[1];
        GL11.glPushMatrix();
        ScaleUtils.scale(this.mc);
        toolTip = null;
        float height = this.laidOutHeight;
        float alpha = this.alpha();
        for (CategoryTab tab : this.tabs) {
            tab.update(scaledMouseX, scaledMouseY);
        }
        for (int i = 0; i < this.tabs.size(); ++i) {
            this.tabs.get(i).render(scaledMouseX, scaledMouseY, height, this.slice(i), alpha);
        }
        if (toolTip != null) {
            this.renderToolTip(scaledMouseX, scaledMouseY);
        }
        GL11.glPopMatrix();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void renderToolTip(int mouseX, int mouseY) {
        if (this.layout.glass) {
            this.renderGlassToolTip(mouseX, mouseY);
            return;
        }
        CustomFontRenderer font = this.layout.font();
        int ink = font.getHeight();
        String[] lines = toolTip.split("\n");
        float lineHeight = (float)ink + 2.0f * this.layout.scale;
        for (int i = 0; i < lines.length; ++i) {
            int width = font.getStringWidth(lines[i]);
            AtmosphereDraw.fill((float)mouseX + 3.0f, (float)mouseY - 6.0f + (float)i * lineHeight, (float)mouseX + 6.0f + (float)width, (float)(mouseY + ink) - 3.0f + (float)i * lineHeight, AtmospherePalette.argb(AtmospherePalette.TOOLTIP));
            font.drawString(lines[i], (float)mouseX + 5.0f, (float)mouseY - 5.0f + (float)i * lineHeight, -1);
        }
    }

    private void renderGlassToolTip(int mouseX, int mouseY) {
        AtmosphereLayout l = this.layout;
        // same font as the rows (its metrics are the ones the layout is built on)
        CustomFontRenderer font = l.font();
        float padX = 9.0f * l.scale;
        float padY = 6.0f * l.scale;
        float maxText = Math.max(60.0f * l.scale, Math.min(this.laidOutWidth * 0.42f, 300.0f * l.scale));
        // wrap long descriptions instead of letting them run past the pill
        java.util.List<String> lines = new java.util.ArrayList<String>();
        for (String paragraph : toolTip.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                String candidate = line.length() == 0 ? word : line + " " + word;
                if (line.length() > 0 && (float)font.getStringWidth(candidate) > maxText) {
                    lines.add(line.toString());
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(candidate);
                }
            }
            lines.add(line.toString());
        }
        float lineHeight = (float)font.getHeight() + 3.0f * l.scale;
        float width = 0.0f;
        for (String line : lines) {
            width = Math.max(width, (float)font.getStringWidth(line));
        }
        // a little slack: glyph atlases at fractional scales can draw a hair wider than measured
        float w = width * 1.04f + padX * 2.0f;
        float h = lineHeight * (float)lines.size() - 3.0f * l.scale + padY * 2.0f;
        float x = Math.max(4.0f, Math.min((float)mouseX + 8.0f * l.scale, this.laidOutWidth - w - 4.0f));
        float y = (float)mouseY + 12.0f * l.scale;
        if (y + h > this.laidOutHeight - 4.0f) {
            y = (float)mouseY - h - 6.0f * l.scale;
        }
        // tooltips float over panels: refract the panels too
        LiquidGlass.invalidate();
        LiquidGlass.surface(x, y, w, h, lines.size() == 1 ? h / 2.0f : 12.0f * l.scale, 1.0f);
        for (int i = 0; i < lines.size(); ++i) {
            font.drawString(lines.get(i), x + padX, AtmosphereDraw.labelY(font, y + padY + (float)i * lineHeight, (float)font.getHeight()), -1);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (!this.closing) {
            int[] scaled = ScaleUtils.getScaledMouseCoordinates(this.mc, mouseX, mouseY);
            for (CategoryTab tab : this.tabs) {
                tab.mouseClicked(scaled[0], scaled[1], mouseButton);
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || this.closing || this.layout == null) {
            return;
        }
        int guiMouseX = Mouse.getEventX() * this.width / this.mc.displayWidth;
        int guiMouseY = this.height - Mouse.getEventY() * this.height / this.mc.displayHeight - 1;
        int[] scaled = ScaleUtils.getScaledMouseCoordinates(this.mc, guiMouseX, guiMouseY);
        float amount = (wheel > 0 ? -1.0f : 1.0f) * 216.0f * this.layout.scale;
        for (CategoryTab tab : this.tabs) {
            if (!tab.isHovered(scaled[0], scaled[1])) continue;
            tab.scrollBy(amount);
            return;
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        for (CategoryTab tab : this.tabs) {
            tab.mouseReleased(state);
        }
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (keyCode == 1) {
            if (this.cancelInteractions()) {
                return;
            }
            this.beginClose();
            return;
        }
        if (this.closing || this.layout == null) {
            return;
        }
        float step = 216.0f * this.layout.scale;
        for (CategoryTab tab : this.tabs) {
            if (keyCode == 200) {
                tab.scrollBy(-step);
                continue;
            }
            if (keyCode == 208) {
                tab.scrollBy(step);
                continue;
            }
            tab.keyTyped(typedChar, keyCode);
        }
    }

    private boolean cancelInteractions() {
        boolean cancelled = false;
        for (CategoryTab tab : this.tabs) {
            if (!tab.cancelInteraction()) continue;
            cancelled = true;
        }
        return cancelled;
    }

    @Override
    public void onGuiClosed() {
        Yuri.INSTANCE.getModuleManager().getModule(ClickGUIModule.class).setEnabled(false);
        super.onGuiClosed();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    public void beginClose() {
        if (this.closing) {
            return;
        }
        this.closing = true;
    }

    public boolean isClosing() {
        return this.closing;
    }

    public List<CategoryTab> getTabs() {
        return new ArrayList<CategoryTab>(this.tabs);
    }
}

