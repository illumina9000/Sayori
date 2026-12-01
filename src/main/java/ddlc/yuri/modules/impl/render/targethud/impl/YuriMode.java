/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.modules.impl.render.targethud.impl;

import ddlc.yuri.managers.impl.ColorManager;
import ddlc.yuri.modules.impl.render.ClickGUIModule;
import ddlc.yuri.modules.impl.render.TargetHudModule;
import ddlc.yuri.modules.impl.render.targethud.TargetHudHelper;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import ddlc.yuri.utils.render.glass.Shape;
import ddlc.yuri.modules.impl.render.targethud.TargetHudMode;
import ddlc.yuri.utils.render.RenderUtils;
import ddlc.yuri.utils.render.RoundedUtils;
import ddlc.yuri.utils.render.adapters.FontAdapter;
import java.awt.Color;
import java.util.Locale;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.GL11;

public final class YuriMode
extends TargetHudMode {
    private final TargetHudModule parentModule;
    private static final int WIDTH = 130;
    private static final int HEIGHT = 36;
    private static final float PADDING = 4.0f;
    private static final float FACE_SIZE = 28.0f;
    private static final float GAP_FACE_TEXT = 4.0f;
    private static final float GAP_NAME_BAR = 3.0f;
    private static final float GAP_BAR_SUB = 3.0f;
    private static final float BAR_HEIGHT = 3.0f;
    private static final float RADIUS = 6.0f;
    private static final Color BG_COLOR = new Color(0, 0, 0, 130);
    private static final Color BAR_BG_COLOR = new Color(255, 255, 255, 40);
    private static final Color FACE_PLACEHOLDER_COLOR = new Color(255, 255, 255, 25);
    private static final Color SUB_BASE_COLOR = new Color(190, 190, 190);
    private float cachedAlpha = -1.0f;
    private int cachedBaseRGB;
    private Color cachedBgColor;
    private Color cachedAccentColor;
    private Color cachedBarBgColor;
    private Color cachedFacePlaceholderColor;
    private Color cachedWhiteColor;
    private Color cachedSubColor;

    public YuriMode(TargetHudModule parentModule) {
        super("Sayori");
        this.parentModule = parentModule;
    }

    @Override
    public int getMinWidth() {
        return 130;
    }

    @Override
    public int getHudHeight() {
        return 36;
    }

    @Override
    public int getLabelHeight() {
        return 0;
    }

    // glass blurs by itself: nothing for the post-processing blur pass
    @Override
    public int getBlurWidth(EntityLivingBase targetEntity) {
        return ClickGUIModule.liquidGlass() ? 0 : this.getMinWidth();
    }

    @Override
    public int getBlurHeight(EntityLivingBase targetEntity) {
        return ClickGUIModule.liquidGlass() ? 0 : this.getHudHeight();
    }

    @Override
    public void draw(EntityLivingBase targetEntity, TargetHudModule.TargetState state, double x, double y, long now, float delta) {
        boolean custom = this.parentModule.useCustomFont.getValue();
        FontAdapter nameFont = FontAdapter.of("sf-bold", 18, custom);
        FontAdapter bodyFont = FontAdapter.of("sf", 16, custom);
        if (nameFont == null || bodyFont == null) {
            return;
        }
        float health = targetEntity.isEntityAlive() ? targetEntity.getHealth() : 0.0f;
        float maxHealth = targetEntity.getMaxHealth();
        if (state.displayHealth < 0.0f) {
            state.displayHealth = health;
        }
        state.displayHealth += (health - state.displayHealth) * Math.min(1.0f, delta * 10.0f);
        float healthPercentage = Math.max(0.0f, Math.min(1.0f, state.displayHealth / maxHealth));
        float alpha = state.alpha;
        if (ClickGUIModule.liquidGlass()) {
            this.drawGlass(targetEntity, state, x, y, now, alpha, healthPercentage, nameFont, bodyFont);
            return;
        }
        Color baseColor = ColorManager.getColor();
        int baseRGB = baseColor.getRGB();
        if (alpha != this.cachedAlpha || baseRGB != this.cachedBaseRGB) {
            this.cachedAlpha = alpha;
            this.cachedBaseRGB = baseRGB;
            this.cachedBgColor = RenderUtils.applyOpacity(BG_COLOR, alpha);
            this.cachedAccentColor = RenderUtils.applyOpacity(baseColor, alpha);
            this.cachedBarBgColor = RenderUtils.applyOpacity(BAR_BG_COLOR, alpha);
            this.cachedFacePlaceholderColor = RenderUtils.applyOpacity(FACE_PLACEHOLDER_COLOR, alpha);
            this.cachedWhiteColor = RenderUtils.applyOpacity(Color.WHITE, alpha);
            this.cachedSubColor = RenderUtils.applyOpacity(SUB_BASE_COLOR, alpha);
        }
        Color bgColor = this.cachedBgColor;
        Color accentColor = this.cachedAccentColor;
        Color barBgColor = this.cachedBarBgColor;
        Color facePlaceholderColor = this.cachedFacePlaceholderColor;
        Color whiteColor = this.cachedWhiteColor;
        Color subColor = this.cachedSubColor;
        String nameText = targetEntity.getName();
        String subText = String.format(Locale.US, "%.1f HP  \u2022  %.1fm", Float.valueOf(state.displayHealth), Float.valueOf(this.mc.thePlayer.getDistanceToEntity(targetEntity)));
        float width = 130.0f;
        float height = 36.0f;
        RoundedUtils.drawRoundOutline((float)x, (float)y, width, height, 6.0f, -0.4f, bgColor, accentColor);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0);
        GlStateManager.enableBlend();
        GL11.glBlendFunc(770, 771);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        float faceX = 4.0f;
        float faceY = (height - 28.0f) / 2.0f;
        if (targetEntity instanceof AbstractClientPlayer) {
            long elapsed = now - state.hurtAnimStart;
            float hurtProgress = elapsed >= 400L ? 1.0f : Math.max(0.0f, (float)elapsed / 400.0f);
            float tintAmount = hurtProgress < 1.0f ? (1.0f - hurtProgress) * 0.7f : 0.0f;
            boolean stencilWasEnabled = GL11.glIsEnabled(2960);
            GL11.glEnable(2960);
            GL11.glColorMask(false, false, false, false);
            GL11.glStencilFunc(519, 1, 255);
            GL11.glStencilOp(7680, 7680, 7681);
            RoundedUtils.drawRoundedRect(faceX, faceY, 28.0f, 28.0f, 6.0f, Color.WHITE);
            GL11.glColorMask(true, true, true, true);
            GL11.glStencilFunc(514, 1, 255);
            GL11.glStencilOp(7680, 7680, 7680);
            this.parentModule.renderPlayerFace((AbstractClientPlayer)targetEntity, faceX, faceY, 28.0f, 1.0f, tintAmount, alpha);
            if (!stencilWasEnabled) {
                GL11.glDisable(2960);
            }
        } else {
            RoundedUtils.drawCustomRoundedRect(faceX, faceY, 28.0f, 28.0f, 3.0f, true, true, true, true, facePlaceholderColor);
        }
        float textX = faceX + 28.0f + 4.0f;
        float barWidth = width - textX - 4.0f;
        float nameHeight = nameFont.height();
        float lineHeight = bodyFont.height();
        float textStackHeight = nameHeight + 3.0f + 3.0f + 3.0f + lineHeight;
        float textY = (height - textStackHeight) / 2.0f;
        float nameWidth = nameFont.width(nameText);
        nameFont.draw(nameText, textX + Math.max(0.0f, (barWidth - nameWidth) / 2.0f) - 5.0f, textY, whiteColor.getRGB());
        RoundedUtils.drawCustomRoundedRect(textX, textY += nameHeight + 3.0f, barWidth, 3.0f, 1.5f, true, true, true, true, barBgColor);
        if (healthPercentage > 0.0f) {
            float progressWidth = Math.min(barWidth, Math.max(3.0f, barWidth * healthPercentage));
            RoundedUtils.drawCustomRoundedRect(textX, textY, progressWidth, 3.0f, 1.5f, true, true, true, true, accentColor);
        }
        float subWidth = bodyFont.width(subText);
        bodyFont.draw(subText, textX + Math.max(0.0f, (barWidth - subWidth) / 2.0f) - 4.0f, textY += 6.0f, subColor.getRGB());
        GlStateManager.disableBlend();
        GlStateManager.resetColor();
        GlStateManager.popMatrix();
    }

    /** Glass card: artwork-style face, bold name, white slider-style health bar, dimmed stats. */
    private void drawGlass(EntityLivingBase targetEntity, TargetHudModule.TargetState state, double x, double y, long now, float alpha, float healthPercentage, FontAdapter nameFont, FontAdapter bodyFont) {
        float width = 130.0f;
        float height = 36.0f;
        float a = Math.max(0.0f, Math.min(1.0f, alpha));
        if (a <= 0.003f) {
            return;
        }
        LiquidGlass.surface((float)x, (float)y, width, height, 14.0f, a);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0);
        float face = 26.0f;
        float faceX = 5.0f;
        float faceY = (height - face) / 2.0f;
        LiquidGlass.shape(faceX, faceY, face, face, 8.0f, Shape.ART, a);
        if (targetEntity instanceof AbstractClientPlayer) {
            long elapsed = now - state.hurtAnimStart;
            float hurtProgress = elapsed >= 400L ? 1.0f : Math.max(0.0f, (float)elapsed / 400.0f);
            float tintAmount = hurtProgress < 1.0f ? (1.0f - hurtProgress) * 0.7f : 0.0f;
            boolean stencilWasEnabled = GL11.glIsEnabled(2960);
            GL11.glEnable(2960);
            GL11.glClear(1024);
            GL11.glColorMask(false, false, false, false);
            GL11.glStencilFunc(519, 1, 255);
            GL11.glStencilOp(7680, 7680, 7681);
            RoundedUtils.drawRoundedRect(faceX, faceY, face, face, 8.0f, Color.WHITE);
            GL11.glColorMask(true, true, true, true);
            GL11.glStencilFunc(514, 1, 255);
            GL11.glStencilOp(7680, 7680, 7680);
            GlStateManager.enableBlend();
            GL11.glBlendFunc(770, 771);
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            this.parentModule.renderPlayerFace((AbstractClientPlayer)targetEntity, faceX, faceY, face, 1.0f, tintAmount, a);
            if (!stencilWasEnabled) {
                GL11.glDisable(2960);
            }
        } else {
            LiquidGlass.shape(faceX, faceY, face, face, 8.0f, Shape.GROUP, a);
        }
        LiquidGlass.shape(faceX, faceY, face, face, 8.0f, new Shape(0).inner(Shape.white(0.45f), 0, 0, 1.0f), a);
        float textX = faceX + face + 7.0f;
        float right = width - 8.0f;
        int white = Math.round(255.0f * a) << 24 | 0xFFFFFF;
        int dim = Math.round(189.0f * a) << 24 | 0xFFFFFF;
        String name = TargetHudHelper.trim(nameFont, targetEntity.getName(), right - textX);
        nameFont.draw(name, textX, 5.5f, white);
        float barY = 5.5f + nameFont.height() + 3.0f;
        float barH = 3.0f;
        LiquidGlass.shape(textX, barY, right - textX, barH, barH / 2.0f, Shape.TRACK, a);
        if (healthPercentage > 0.0f) {
            LiquidGlass.shape(textX, barY, Math.max(barH, (right - textX) * healthPercentage), barH, barH / 2.0f, Shape.TRACK_FILL, a);
        }
        String sub = String.format(Locale.US, "%.1f HP  ·  %.1fm", Float.valueOf(state.displayHealth), Float.valueOf(this.mc.thePlayer.getDistanceToEntity(targetEntity)));
        bodyFont.draw(TargetHudHelper.trim(bodyFont, sub, right - textX), textX, barY + barH + 3.0f, dim);
        GlStateManager.disableBlend();
        GlStateManager.resetColor();
        GlStateManager.popMatrix();
    }
}

