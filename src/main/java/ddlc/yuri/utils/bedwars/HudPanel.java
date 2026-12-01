package ddlc.yuri.utils.bedwars;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.managers.impl.ColorManager;
import ddlc.yuri.utils.misc.IMinecraft;
import ddlc.yuri.utils.render.DragUtils;
import ddlc.yuri.utils.render.FontUtils;
import ddlc.yuri.modules.impl.render.ClickGUIModule;
import ddlc.yuri.utils.render.RoundedUtils;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import java.awt.Color;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

/**
 * One draggable Bed Wars HUD panel. Content is laid out in local units and drawn under a GL
 * scale; the rounded background is drawn in screen units (the SDF shader ignores GL scale).
 * A panel on the right keeps its right edge fixed while its width changes (centre for centre).
 */
public final class HudPanel
implements IMinecraft {
    public static final float PAD = 4.0f;
    private static final float RADIUS = 4.0f;
    private static final float MARGIN = 4.0f;
    private final DragUtils.DraggableComponent component = new DragUtils.DraggableComponent(-1.0, -1.0);
    private final Anchor anchor;
    private final float defaultY;
    private float x;
    private float y;
    private float width;
    private float height;
    private float scale = 1.0f;
    private boolean drawn;

    public HudPanel(String key, Anchor anchor, float defaultY) {
        this.anchor = anchor;
        this.defaultY = defaultY;
        DragUtils.registerComponent(key, this.component);
    }

    public static CustomFontRenderer font() {
        return FontUtils.getFont("sf", 18);
    }

    public static CustomFontRenderer bold() {
        return FontUtils.getFont("sf-bold", 18);
    }

    /** Starts a frame of this panel: sizes it, places it, draws the background, applies the scale. */
    public void begin(float localWidth, float localHeight, float scale, int opacity, float alpha) {
        // Panel Scale x the size set with the chat edit mode's corner handle
        float drag = (float)this.component.getScale();
        scale *= drag;
        this.scale = scale;
        float w = localWidth * scale;
        float h = localHeight * scale;
        ScaledResolution sr = new ScaledResolution(mc);
        float screenW = sr.getScaledWidth();
        float screenH = sr.getScaledHeight();
        double cx = this.component.getX();
        double cy = this.component.getY();
        if (cx < 0.0 || cy < 0.0) {
            cx = this.anchor == Anchor.RIGHT ? (double)(screenW - w - MARGIN) : (this.anchor == Anchor.CENTER ? (double)((screenW - w) / 2.0f) : (double)MARGIN);
            cy = this.defaultY;
        } else if (this.component.getVisualWidth() > 0.0 && Math.abs(this.component.getVisualWidth() - (double)w) > 0.01) {
            double oldW = this.component.getVisualWidth();
            double centre = cx + oldW / 2.0;
            if (centre > (double)screenW * 0.6) {
                cx += oldW - (double)w;
            } else if (centre > (double)screenW * 0.4) {
                cx += (oldW - (double)w) / 2.0;
            }
        }
        cx = Math.max(0.0, Math.min((double)Math.max(0.0f, screenW - w), cx));
        cy = Math.max(0.0, Math.min((double)Math.max(0.0f, screenH - h), cy));
        this.component.setX(cx);
        this.component.setY(cy);
        // the component stores the natural size; DragUtils multiplies by its scale
        this.component.setWidth(w / drag);
        this.component.setHeight(h / drag);
        this.x = (float)cx;
        this.y = (float)cy;
        this.width = w;
        this.height = h;
        this.drawn = true;
        this.background(opacity, alpha);
        GlStateManager.pushMatrix();
        GlStateManager.translate(this.x, this.y, 0.0f);
        GlStateManager.scale(scale, scale, 1.0f);
    }

    public void end() {
        GlStateManager.popMatrix();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    /** Called once per frame before any begin(): panels not drawn this frame drop out of the shader passes. */
    public void resetFrame() {
        this.drawn = false;
    }

    /** Background only, for the blur/bloom/shadow passes. */
    public void shaderPass() {
        if (this.drawn && !ClickGUIModule.liquidGlass()) {
            RoundedUtils.drawRoundedRect(this.x, this.y, this.width, this.height, RADIUS * this.scale, new Color(0, 0, 0, 255));
        }
    }

    private void background(int opacity, float alpha) {
        if (ClickGUIModule.liquidGlass()) {
            // Panel Opacity scales the glass (255 = fully there)
            float strength = Math.max(0.0f, Math.min(1.0f, (float)opacity / 140.0f));
            LiquidGlass.surface(this.x, this.y, this.width, this.height, Math.min(this.height / 2.0f, 12.0f * this.scale), alpha * strength);
            return;
        }
        RoundedUtils.drawRoundedRect(this.x, this.y, this.width, this.height, RADIUS * this.scale, new Color(12, 12, 16, Math.round((float)opacity * alpha)));
        Color theme = ColorManager.getColor();
        RoundedUtils.drawRoundedRect(this.x + RADIUS * this.scale, this.y, this.width - 2.0f * RADIUS * this.scale, 1.0f * this.scale, 0.5f * this.scale, new Color(theme.getRed(), theme.getGreen(), theme.getBlue(), Math.round(255.0f * alpha)));
    }

    /** Draws an item icon at local (x, y), `size` local units square. */
    public static void item(ItemStack stack, float x, float y, float size) {
        if (stack == null) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0f);
        GlStateManager.scale(size / 16.0f, size / 16.0f, 1.0f);
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        RenderHelper.enableGUIStandardItemLighting();
        boolean depth = GL11.glIsEnabled(2929);
        GlStateManager.enableDepth();
        mc.getRenderItem().renderItemAndEffectIntoGUI(stack, 0, 0);
        if (!depth) {
            GlStateManager.disableDepth();
        }
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        GlStateManager.enableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.popMatrix();
    }

    public static int alpha(int rgb, float alpha) {
        return Math.max(4, Math.round(255.0f * Math.max(0.0f, Math.min(1.0f, alpha)))) << 24 | rgb & 0xFFFFFF;
    }

    public static enum Anchor {
        LEFT,
        CENTER,
        RIGHT;
    }
}
