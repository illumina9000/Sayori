package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.render.FontUtils;
import java.awt.Color;
import java.text.DecimalFormat;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;

/** Your health under the crosshair, styled like Scaffold's block counter. */
@ModuleInfo(label="Health", description="Shows your current health in the middle of the screen", category=ModuleCategory.RENDER)
public final class HealthModule
extends Module {
    private static final DecimalFormat FORMAT = new DecimalFormat("0.#");
    private final NumberProperty yOffset = new NumberProperty("Y Offset", 25.0, -100.0, 100.0, 1.0);
    private final NumberProperty scale = new NumberProperty("Scale", 1.0, 0.5, 3.0, 0.1);
    private final Property<Boolean> absorption = new Property<Boolean>("Show Absorption", true);
    private final Property<Boolean> customFont = new Property<Boolean>("Custom Font", true);
    private final Property<Boolean> hideWhenFull = new Property<Boolean>("Hide When Full", false);

    @EventHook
    public void onRender2D(Render2DEvent event) {
        if (mc.thePlayer == null || mc.gameSettings.hideGUI) {
            return;
        }
        float health = mc.thePlayer.getHealth();
        float max = mc.thePlayer.getMaxHealth();
        float extra = mc.thePlayer.getAbsorptionAmount();
        if (this.hideWhenFull.getValue().booleanValue() && health >= max && extra <= 0.0f) {
            return;
        }
        float fraction = Math.max(0.0f, Math.min(1.0f, health / max));
        Color color = Color.getHSBColor(fraction * 0.3333f, 0.85f, 1.0f);
        String text = FORMAT.format(health);
        if (this.absorption.getValue().booleanValue() && extra > 0.0f) {
            text = text + " §6+" + FORMAT.format(extra);
        }
        String heart = "❤ ";
        ScaledResolution sr = new ScaledResolution(mc);
        float s = ((Double)this.scale.getValue()).floatValue();
        boolean custom = this.customFont.getValue();
        float width = custom ? (float)(FontUtils.getFont("sf", 14).getStringWidth(text) + mc.fontRendererObj.getStringWidth(heart)) : (float)mc.fontRendererObj.getStringWidth(heart + text);
        GlStateManager.pushMatrix();
        GlStateManager.translate((float)sr.getScaledWidth() / 2.0f, (float)sr.getScaledHeight() / 2.0f + ((Double)this.yOffset.getValue()).floatValue(), 0.0f);
        GlStateManager.scale(s, s, 1.0f);
        float x = -width / 2.0f;
        // the heart glyph only exists in the vanilla font
        mc.fontRendererObj.drawStringWithShadow(heart, x, 0.0f, new Color(255, 60, 60).getRGB());
        x += (float)mc.fontRendererObj.getStringWidth(heart);
        if (custom) {
            FontUtils.getFont("sf", 14).drawStringWithShadow(text, x, 0.5f, color.getRGB());
        } else {
            mc.fontRendererObj.drawStringWithShadow(text, x, 0.0f, color.getRGB());
        }
        GlStateManager.popMatrix();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }
}
