/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.api.gui.click.atmosphere;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.utils.render.ScaleUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

public final class AtmosphereDraw {
    private static int cachedWidth = -1;
    private static int cachedHeight = -1;
    private static int cachedGuiScale = -1;
    private static float cachedPixelsPerUnit = 2.0f;

    /** Screen pixels per click-GUI unit (MC scale factor x ScaleUtils' extra scale). */
    public static float pixelsPerUnit() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.displayWidth != cachedWidth || mc.displayHeight != cachedHeight || mc.gameSettings.guiScale != cachedGuiScale) {
            cachedWidth = mc.displayWidth;
            cachedHeight = mc.displayHeight;
            cachedGuiScale = mc.gameSettings.guiScale;
            cachedPixelsPerUnit = (float)new ScaledResolution(mc).getScaleFactor() * ScaleUtils.getScale(mc);
        }
        return cachedPixelsPerUnit;
    }

    // Edges snap to whole screen pixels instead of whole GUI units, so nothing jumps in 3-4px steps.
    private static float snap(float value, float ppu) {
        return (float)Math.round(value * ppu) / ppu;
    }

    public static void fill(float x, float y, float x1, float y1, int argb) {
        if (argb >>> 24 == 0 || x1 <= x || y1 <= y) {
            return;
        }
        float ppu = AtmosphereDraw.pixelsPerUnit();
        float left = AtmosphereDraw.snap(x, ppu);
        float top = AtmosphereDraw.snap(y, ppu);
        float right = Math.max(AtmosphereDraw.snap(x1, ppu), left + 1.0f / ppu);
        float bottom = Math.max(AtmosphereDraw.snap(y1, ppu), top + 1.0f / ppu);
        float a = (float)(argb >> 24 & 0xFF) / 255.0f;
        float r = (float)(argb >> 16 & 0xFF) / 255.0f;
        float g = (float)(argb >> 8 & 0xFF) / 255.0f;
        float b = (float)(argb & 0xFF) / 255.0f;
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.color(r, g, b, a);
        buffer.begin(7, DefaultVertexFormats.POSITION);
        buffer.pos(left, bottom, 0.0).endVertex();
        buffer.pos(right, bottom, 0.0).endVertex();
        buffer.pos(right, top, 0.0).endVertex();
        buffer.pos(left, top, 0.0).endVertex();
        tessellator.draw();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }

    // Borders are 2 screen pixels (what 1 unit was at GUI scale 2), not 1 unit = 3-4px at higher scales.
    public static void outline(float x, float y, float x1, float y1, int argb) {
        float ppu = AtmosphereDraw.pixelsPerUnit();
        float t = Math.min(1.0f, 2.0f / ppu);
        AtmosphereDraw.fill(x, y, x1, y + t, argb);
        AtmosphereDraw.fill(x, y1 - t, x1, y1, argb);
        AtmosphereDraw.fill(x, y + t, x + t, y1 - t, argb);
        AtmosphereDraw.fill(x1 - t, y + t, x1, y1 - t, argb);
    }

    public static void triangleUp(float centreX, float top, float width, float height, int argb) {
        if (width <= 0.0f || height <= 0.0f || argb >>> 24 == 0) {
            return;
        }
        float half = width / 2.0f;
        AtmosphereDraw.drawSmoothTriangle(centreX - half, top + height, centreX + half, top + height, centreX, top, argb);
    }

    public static void triangleDown(float centreX, float bottom, float width, float height, int argb) {
        if (width <= 0.0f || height <= 0.0f || argb >>> 24 == 0) {
            return;
        }
        float half = width / 2.0f;
        AtmosphereDraw.drawSmoothTriangle(centreX - half, bottom - height, centreX + half, bottom - height, centreX, bottom, argb);
    }

    private static void drawSmoothTriangle(float x1, float y1, float x2, float y2, float x3, float y3, int argb) {
        float a = (float)(argb >> 24 & 0xFF) / 255.0f;
        float r = (float)(argb >> 16 & 0xFF) / 255.0f;
        float g = (float)(argb >> 8 & 0xFF) / 255.0f;
        float b = (float)(argb & 0xFF) / 255.0f;
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GL11.glEnable(2848);
        GL11.glHint(3154, 4354);
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer worldrenderer = tessellator.getWorldRenderer();
        worldrenderer.begin(4, DefaultVertexFormats.POSITION_COLOR);
        worldrenderer.pos(x1, y1, 0.0).color(r, g, b, a).endVertex();
        worldrenderer.pos(x2, y2, 0.0).color(r, g, b, a).endVertex();
        worldrenderer.pos(x3, y3, 0.0).color(r, g, b, a).endVertex();
        tessellator.draw();
        worldrenderer.begin(2, DefaultVertexFormats.POSITION_COLOR);
        worldrenderer.pos(x1, y1, 0.0).color(r, g, b, a).endVertex();
        worldrenderer.pos(x2, y2, 0.0).color(r, g, b, a).endVertex();
        worldrenderer.pos(x3, y3, 0.0).color(r, g, b, a).endVertex();
        tessellator.draw();
        GL11.glDisable(2848);
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
    }

    public static void fadeRight(float x, float y, float height, float width, int from, int steps) {
        int step;
        if (width <= 0.0f || height <= 0.0f) {
            return;
        }
        int slices = Math.max(1, steps);
        int alpha = from >>> 24;
        if (alpha == 0) {
            return;
        }
        for (int i = 0; i < slices && (step = Math.round((float)alpha * (1.0f - (float)i / (float)slices))) > 0; ++i) {
            int sliceX = Math.round(x + width * (float)i / (float)slices);
            int sliceX1 = Math.round(x + width * (float)(i + 1) / (float)slices);
            if (sliceX1 <= sliceX) {
                sliceX1 = sliceX + 1;
            }
            AtmosphereDraw.fill(sliceX, y, sliceX1, y + height, step << 24 | from & 0xFFFFFF);
        }
    }

    public static float labelY(CustomFontRenderer font, float rowY, float height) {
        return rowY + (height - (float)font.getHeight()) / 2.0f;
    }

    public static void value(CustomFontRenderer font, String text, float right, float y, int color) {
        String shortened = AtmosphereDraw.truncate(font, text, Math.max(0.0f, right));
        font.drawString(shortened, right - (float)font.getStringWidth(shortened), y, color);
    }

    public static String truncate(CustomFontRenderer font, String text, float maxWidth) {
        if (text == null) {
            return "";
        }
        if ((float)font.getStringWidth(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        if ((float)font.getStringWidth(ellipsis) > maxWidth) {
            return "";
        }
        StringBuilder truncated = new StringBuilder();
        for (int i = 0; i < text.length() && !((float)(font.getStringWidth(truncated.toString()) + font.getStringWidth(ellipsis)) >= maxWidth); ++i) {
            truncated.append(text.charAt(i));
        }
        return truncated.append(ellipsis).toString();
    }

    private AtmosphereDraw() {
    }
}

