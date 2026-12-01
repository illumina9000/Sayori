package ddlc.yuri.utils.bedwars;

import ddlc.yuri.utils.misc.IMinecraft;
import ddlc.yuri.utils.render.WorldRenderHelper;
import java.awt.Color;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.opengl.GL11;

/** World-space drawing for the Bed Wars features (Render3DEvent, viewer-relative coordinates). */
public final class WorldRender
implements IMinecraft {
    private static final float TAG_SCALE = 0.016666668f * 1.6f;

    private WorldRender() {
    }

    /**
     * Draws text just left of the player's vanilla name tag, using the same transform as
     * RendererLivingEntity.renderLivingLabel (and RenderPlayer's below-name score offset).
     */
    public static void besideNameTag(EntityPlayer player, String text) {
        RenderManager rm = mc.getRenderManager();
        FontRenderer fr = mc.fontRendererObj;
        double[] pos = WorldRenderHelper.interpolate(player);
        double x = pos[0] - rm.viewerPosX;
        double y = pos[1] - rm.viewerPosY;
        double z = pos[2] - rm.viewerPosZ;
        if (player.getDistanceSqToEntity(mc.thePlayer) < 100.0 && player.getWorldScoreboard().getObjectiveInDisplaySlot(2) != null) {
            y += (double)((float)fr.FONT_HEIGHT * 1.15f * TAG_SCALE);
        }
        int half = fr.getStringWidth(player.getDisplayName().getFormattedText()) / 2;
        int width = fr.getStringWidth(text);
        float right = (float)(-half - 1) - 2.0f;
        float left = right - (float)width - 2.0f;
        float lift = player.isSneaking() ? 9.374999f : 0.0f;
        GlStateManager.pushMatrix();
        GlStateManager.translate((float)x, (float)y + player.height + 0.5f, (float)z);
        GL11.glNormal3f(0.0f, 1.0f, 0.0f);
        GlStateManager.rotate(-rm.playerViewY, 0.0f, 1.0f, 0.0f);
        GlStateManager.rotate(rm.playerViewX, 1.0f, 0.0f, 0.0f);
        GlStateManager.scale(-TAG_SCALE, -TAG_SCALE, TAG_SCALE);
        GlStateManager.translate(0.0f, lift, 0.0f);
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableTexture2D();
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        buffer.begin(7, DefaultVertexFormats.POSITION_COLOR);
        buffer.pos(left, -1.0, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
        buffer.pos(left, 8.0, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
        buffer.pos(right, 8.0, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
        buffer.pos(right, -1.0, 0.0).color(0.0f, 0.0f, 0.0f, 0.25f).endVertex();
        tessellator.draw();
        GlStateManager.enableTexture2D();
        // like vanilla: faint through walls, full colour where visible
        fr.drawString(text, (int)(left + 1.0f), 0, 553648127);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        fr.drawString(text, (int)(left + 1.0f), 0, -1);
        GlStateManager.disableBlend();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.popMatrix();
    }

    /** Line from a world point to an entity's body, through walls. */
    public static void line(double fromX, double fromY, double fromZ, Entity to, Color color) {
        double[] pos = WorldRenderHelper.interpolate(to);
        WorldRenderHelper.begin3D(true, 1.5f);
        WorldRenderHelper.line(fromX - WorldRenderHelper.viewerX(), fromY - WorldRenderHelper.viewerY(), fromZ - WorldRenderHelper.viewerZ(), pos[0] - WorldRenderHelper.viewerX(), pos[1] + (double)to.height / 2.0 - WorldRenderHelper.viewerY(), pos[2] - WorldRenderHelper.viewerZ(), color, 200);
        WorldRenderHelper.end3D();
    }
}
