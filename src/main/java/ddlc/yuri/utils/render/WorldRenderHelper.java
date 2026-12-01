package ddlc.yuri.utils.render;

import ddlc.yuri.utils.misc.IMinecraft;
import java.awt.Color;
import java.nio.FloatBuffer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.GLU;

// Shared drawing helpers for the world-space ESP style modules.
public final class WorldRenderHelper
implements IMinecraft {
    private static final FloatBuffer WIN_POS = GLAllocation.createDirectFloatBuffer(4);

    private WorldRenderHelper() {
    }

    public static double viewerX() {
        return mc.getRenderManager().viewerPosX;
    }

    public static double viewerY() {
        return mc.getRenderManager().viewerPosY;
    }

    public static double viewerZ() {
        return mc.getRenderManager().viewerPosZ;
    }

    public static double[] interpolate(Entity entity) {
        float pt = mc.timer.renderPartialTicks;
        return new double[]{entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * (double)pt, entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * (double)pt, entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * (double)pt};
    }

    public static AxisAlignedBB renderBox(Entity entity) {
        double[] pos = WorldRenderHelper.interpolate(entity);
        AxisAlignedBB bb = entity.getEntityBoundingBox();
        return bb.offset(pos[0] - entity.posX - WorldRenderHelper.viewerX(), pos[1] - entity.posY - WorldRenderHelper.viewerY(), pos[2] - entity.posZ - WorldRenderHelper.viewerZ());
    }

    /**
     * Projects a world position to scaled-resolution screen coordinates.
     * Returns {x, y, depth} or null when the point is behind the camera.
     */
    public static float[] project(double x, double y, double z) {
        WIN_POS.clear();
        float rx = (float)(x - WorldRenderHelper.viewerX());
        float ry = (float)(y - WorldRenderHelper.viewerY());
        float rz = (float)(z - WorldRenderHelper.viewerZ());
        if (!GLU.gluProject(rx, ry, rz, ActiveRenderInfo.MODELVIEW, ActiveRenderInfo.PROJECTION, ActiveRenderInfo.VIEWPORT, WIN_POS)) {
            return null;
        }
        float depth = WIN_POS.get(2);
        if (depth < 0.0f || depth > 1.0f) {
            return null;
        }
        ScaledResolution sr = new ScaledResolution(mc);
        return new float[]{WIN_POS.get(0) / (float)sr.getScaleFactor(), (float)sr.getScaledHeight() - WIN_POS.get(1) / (float)sr.getScaleFactor(), depth};
    }

    public static void begin3D(boolean throughWalls, float lineWidth) {
        GL11.glPushAttrib(1048575);
        GL11.glPushMatrix();
        GL11.glDisable(3553);
        GL11.glDisable(2896);
        GL11.glEnable(3042);
        GL11.glBlendFunc(770, 771);
        GL11.glEnable(2848);
        GL11.glHint(3154, 4354);
        GlStateManager.disableCull();
        if (throughWalls) {
            GL11.glDisable(2929);
            GL11.glDepthMask(false);
        }
        GL11.glLineWidth(lineWidth);
    }

    public static void end3D() {
        GL11.glPopMatrix();
        GL11.glPopAttrib();
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    public static void outlineBox(AxisAlignedBB bb, Color color, int alpha) {
        WorldRenderHelper.setColor(color, alpha);
        RenderUtils.drawOutlinedBoundingBox(bb);
    }

    public static void filledBox(AxisAlignedBB bb, Color color, int alpha) {
        WorldRenderHelper.setColor(color, alpha);
        RenderUtils.drawBoundingBox(bb);
    }

    public static void setColor(Color color, int alpha) {
        GlStateManager.color((float)color.getRed() / 255.0f, (float)color.getGreen() / 255.0f, (float)color.getBlue() / 255.0f, (float)alpha / 255.0f);
    }

    public static void line(double x1, double y1, double z1, double x2, double y2, double z2, Color color, int alpha) {
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(1, DefaultVertexFormats.POSITION_COLOR);
        buffer.pos(x1, y1, z1).color(color.getRed(), color.getGreen(), color.getBlue(), alpha).endVertex();
        buffer.pos(x2, y2, z2).color(color.getRed(), color.getGreen(), color.getBlue(), alpha).endVertex();
        tessellator.draw();
    }

    // Flat circle in the XZ plane, coordinates already relative to the viewer.
    public static void ring(double cx, double cy, double cz, double radius, Color color, int alpha, int fillAlpha) {
        int segments = Math.max(24, Math.min(96, (int)(radius * 12.0)));
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        if (fillAlpha > 0) {
            buffer.begin(6, DefaultVertexFormats.POSITION_COLOR);
            buffer.pos(cx, cy, cz).color(color.getRed(), color.getGreen(), color.getBlue(), fillAlpha).endVertex();
            for (int i = 0; i <= segments; ++i) {
                double a = Math.PI * 2.0 * (double)i / (double)segments;
                buffer.pos(cx + Math.cos(a) * radius, cy, cz + Math.sin(a) * radius).color(color.getRed(), color.getGreen(), color.getBlue(), 0).endVertex();
            }
            tessellator.draw();
        }
        buffer.begin(3, DefaultVertexFormats.POSITION_COLOR);
        for (int i = 0; i <= segments; ++i) {
            double a = Math.PI * 2.0 * (double)i / (double)segments;
            buffer.pos(cx + Math.cos(a) * radius, cy, cz + Math.sin(a) * radius).color(color.getRed(), color.getGreen(), color.getBlue(), alpha).endVertex();
        }
        tessellator.draw();
    }

    // Isosceles triangle centred on (x, y) pointing along `angle` (radians, 0 = up on screen).
    public static void triangle(float x, float y, float size, double angle, int argb) {
        float a = (float)(argb >> 24 & 0xFF) / 255.0f;
        float r = (float)(argb >> 16 & 0xFF) / 255.0f;
        float g = (float)(argb >> 8 & 0xFF) / 255.0f;
        float b = (float)(argb & 0xFF) / 255.0f;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0f);
        GlStateManager.rotate((float)Math.toDegrees(angle), 0.0f, 0.0f, 1.0f);
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glEnable(2881);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(4, DefaultVertexFormats.POSITION_COLOR);
        buffer.pos(0.0, -size, 0.0).color(r, g, b, a).endVertex();
        buffer.pos(-size * 0.75f, size * 0.6f, 0.0).color(r, g, b, a).endVertex();
        buffer.pos(size * 0.75f, size * 0.6f, 0.0).color(r, g, b, a).endVertex();
        tessellator.draw();
        GL11.glDisable(2881);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    // Name-tag style label centred horizontally on (x, y), y being the bottom edge.
    public static void label(String text, float x, float y, float scale, int textColor, boolean background) {
        int width = mc.fontRendererObj.getStringWidth(text);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0f);
        GlStateManager.scale(scale, scale, 1.0f);
        float left = -(float)width / 2.0f;
        float top = -(float)mc.fontRendererObj.FONT_HEIGHT - 2.0f;
        if (background) {
            Gui.drawRect((int)Math.floor(left - 2.0f), (int)Math.floor(top - 1.0f), (int)Math.ceil(left + (float)width + 2.0f), (int)Math.ceil(top + (float)mc.fontRendererObj.FONT_HEIGHT + 1.0f), new Color(0, 0, 0, 120).getRGB());
        }
        GlStateManager.enableBlend();
        mc.fontRendererObj.drawStringWithShadow(text, left, top, textColor);
        GlStateManager.popMatrix();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    /** Green when far, through yellow/red, to dark red when closest. */
    public static Color distanceColor(double distance, double maxDistance) {
        float t = (float)Math.max(0.0, Math.min(1.0, distance / Math.max(1.0, maxDistance)));
        float hue = t * 0.3333f;
        float brightness = 0.55f + 0.45f * Math.min(1.0f, t * 2.0f);
        return Color.getHSBColor(hue, 1.0f, brightness);
    }
}
