package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.render.Render3DEvent;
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
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

@ModuleInfo(label="Tracers", description="Draws a line to entities, green when far and dark red when close", category=ModuleCategory.RENDER)
public final class TracersModule
extends Module {
    private final Property<Boolean> players = new Property<Boolean>("Render Players", true);
    private final Property<Boolean> mobs = new Property<Boolean>("Render Mobs", false);
    private final Property<Boolean> animals = new Property<Boolean>("Render Animals", false);
    private final Property<Boolean> invisibles = new Property<Boolean>("Invisibles", true);
    private final Property<Boolean> colorByDistance = new Property<Boolean>("Color By Distance", true);
    private final NumberProperty colorDistance = new NumberProperty("Max Color Distance", 50.0, 5.0, 150.0, 1.0, this.colorByDistance::getValue);
    private final ModeProperty<NamedColor> color = new ModeProperty<NamedColor>("Color", NamedColor.CLIENT, () -> this.colorByDistance.getValue() == false);
    private final Property<Boolean> highlightFocused = new Property<Boolean>("Highlight If Focusing", true);
    private final Property<Boolean> friendsColor = new Property<Boolean>("Color Friends", true);
    private final NumberProperty maxDistance = new NumberProperty("Max Distance", 0.0, 0.0, 256.0, 4.0);
    private final NumberProperty lineWidth = new NumberProperty("Line Width", 1.5, 0.5, 5.0, 0.25);
    private final NumberProperty alpha = new NumberProperty("Alpha", 220.0, 30.0, 255.0, 5.0);

    @EventHook
    public void onRender3D(Render3DEvent event) {
        if (mc.theWorld == null || mc.getRenderViewEntity() == null) {
            return;
        }
        Entity view = mc.getRenderViewEntity();
        float pt = mc.timer.renderPartialTicks;
        float yaw = view.prevRotationYaw + (view.rotationYaw - view.prevRotationYaw) * pt;
        float pitch = view.prevRotationPitch + (view.rotationPitch - view.prevRotationPitch) * pt;
        // start just in front of the eyes so the line comes out of the crosshair
        Vec3 start = new Vec3(0.0, 0.0, 1.0).rotatePitch(-(float)Math.toRadians(pitch)).rotateYaw(-(float)Math.toRadians(yaw)).addVector(0.0, view.getEyeHeight(), 0.0);
        Entity focused = mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY ? mc.objectMouseOver.entityHit : null;
        double max = (Double)this.maxDistance.getValue();
        int baseAlpha = ((Double)this.alpha.getValue()).intValue();
        WorldRenderHelper.begin3D(true, ((Double)this.lineWidth.getValue()).floatValue());
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!this.shouldTrace(entity)) continue;
            double distance = view.getDistanceToEntity(entity);
            if (max > 0.0 && distance > max) continue;
            double[] pos = WorldRenderHelper.interpolate(entity);
            double x = pos[0] - WorldRenderHelper.viewerX();
            double y = pos[1] + (double)entity.height / 2.0 - WorldRenderHelper.viewerY();
            double z = pos[2] - WorldRenderHelper.viewerZ();
            Color lineColor = this.colorFor(entity, distance);
            int lineAlpha = baseAlpha;
            if (this.highlightFocused.getValue().booleanValue() && entity == focused) {
                lineColor = Color.WHITE;
                lineAlpha = 255;
            }
            WorldRenderHelper.line(start.xCoord, start.yCoord, start.zCoord, x, y, z, lineColor, lineAlpha);
        }
        WorldRenderHelper.end3D();
    }

    private Color colorFor(Entity entity, double distance) {
        if (this.friendsColor.getValue().booleanValue() && entity instanceof EntityPlayer && FriendUtils.isFriend((EntityPlayer)entity)) {
            return new Color(60, 230, 230);
        }
        if (this.colorByDistance.getValue().booleanValue()) {
            return WorldRenderHelper.distanceColor(distance, (Double)this.colorDistance.getValue());
        }
        return ((NamedColor)((Object)this.color.getValue())).get();
    }

    private boolean shouldTrace(Entity entity) {
        if (entity == mc.thePlayer || entity == mc.getRenderViewEntity() || !(entity instanceof EntityLivingBase) || entity.isDead || ((EntityLivingBase)entity).getHealth() <= 0.0f) {
            return false;
        }
        if (entity.isInvisible() && !this.invisibles.getValue().booleanValue()) {
            return false;
        }
        if (entity instanceof EntityPlayer) {
            return this.players.getValue();
        }
        if (entity instanceof IMob) {
            return this.mobs.getValue();
        }
        return entity instanceof EntityAnimal && this.animals.getValue() != false;
    }
}
