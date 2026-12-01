package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.player.FriendUtils;
import ddlc.yuri.utils.render.NamedColor;
import ddlc.yuri.utils.render.WorldRenderHelper;
import java.awt.Color;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;

@ModuleInfo(label="Arrows", description="Draws arrows pointing to players outside of your field of view", category=ModuleCategory.RENDER)
public final class ArrowsModule
extends Module {
    private final ModeProperty<NamedColor> color = new ModeProperty<NamedColor>("Color", NamedColor.RED);
    private final Property<Boolean> colorByDistance = new Property<Boolean>("Color By Distance", false);
    private final NumberProperty radiusScale = new NumberProperty("Radius Scale", 0.5, 0.1, 1.0, 0.05);
    private final NumberProperty size = new NumberProperty("Size", 6.0, 3.0, 15.0, 0.5);
    private final NumberProperty maxDistance = new NumberProperty("Max Distance", 100.0, 10.0, 300.0, 5.0);
    private final Property<Boolean> onlyOffScreen = new Property<Boolean>("Only Off Screen", true);
    private final Property<Boolean> showDistance = new Property<Boolean>("Show Distance", false);
    private final Property<Boolean> invisibles = new Property<Boolean>("Invisibles", false);

    @EventHook
    public void onRender2D(Render2DEvent event) {
        if (mc.theWorld == null || mc.thePlayer == null) {
            return;
        }
        ScaledResolution sr = new ScaledResolution(mc);
        float cx = (float)sr.getScaledWidth() / 2.0f;
        float cy = (float)sr.getScaledHeight() / 2.0f;
        float radius = Math.min(cx, cy) * ((Double)this.radiusScale.getValue()).floatValue();
        float pt = event.partialTicks;
        float viewYaw = mc.thePlayer.prevRotationYaw + (mc.thePlayer.rotationYaw - mc.thePlayer.prevRotationYaw) * pt;
        double[] self = WorldRenderHelper.interpolate(mc.thePlayer);
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            double distance;
            if (player == mc.thePlayer || player.isDead || player.isInvisible() && !this.invisibles.getValue().booleanValue() || FriendUtils.isFriend(player) || (distance = (double)mc.thePlayer.getDistanceToEntity(player)) > (Double)this.maxDistance.getValue()) continue;
            double[] pos = WorldRenderHelper.interpolate(player);
            if (this.onlyOffScreen.getValue().booleanValue()) {
                float[] screen = WorldRenderHelper.project(pos[0], pos[1] + (double)player.height / 2.0, pos[2]);
                if (screen != null && screen[0] >= 0.0f && screen[0] <= (float)sr.getScaledWidth() && screen[1] >= 0.0f && screen[1] <= (float)sr.getScaledHeight()) continue;
            }
            float yawToPlayer = (float)Math.toDegrees(Math.atan2(pos[2] - self[2], pos[0] - self[0])) - 90.0f;
            // 0 = straight ahead (up on screen), clockwise positive
            double angle = Math.toRadians(MathHelper.wrapAngleTo180_float(yawToPlayer - viewYaw));
            float x = cx + (float)Math.sin(angle) * radius;
            float y = cy - (float)Math.cos(angle) * radius;
            Color c = this.colorByDistance.getValue() != false ? WorldRenderHelper.distanceColor(distance, 50.0) : ((NamedColor)((Object)this.color.getValue())).get();
            WorldRenderHelper.triangle(x, y, ((Double)this.size.getValue()).floatValue(), angle, new Color(c.getRed(), c.getGreen(), c.getBlue(), 220).getRGB());
            if (!this.showDistance.getValue().booleanValue()) continue;
            String text = (int)distance + "m";
            mc.fontRendererObj.drawStringWithShadow(text, x - (float)mc.fontRendererObj.getStringWidth(text) / 2.0f, y + ((Double)this.size.getValue()).floatValue() + 1.0f, -1);
        }
    }
}
