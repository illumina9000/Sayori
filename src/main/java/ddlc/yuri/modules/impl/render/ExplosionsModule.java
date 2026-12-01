package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.events.impl.render.Render3DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.player.ProjectileSim;
import ddlc.yuri.utils.render.WorldRenderHelper;
import java.awt.Color;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;

/**
 * Rings on the ground showing how far primed TNT and fireballs will hurt you. The radius is the
 * vanilla damage radius, twice the explosion power (TNT 4 -> 8 blocks).
 */
@ModuleInfo(label="Explosions", description="Shows the blast radius of TNT and fireballs before they go off", category=ModuleCategory.RENDER)
public final class ExplosionsModule
extends Module {
    private final Property<Boolean> blastRing = new Property<Boolean>("Blast Ring", true);
    private final Property<Boolean> fuseTimer = new Property<Boolean>("Fuse Timer", true);
    private final Property<Boolean> tnt = new Property<Boolean>("TNT", true);
    private final Property<Boolean> fireballs = new Property<Boolean>("Fireballs", true);
    private final Property<Boolean> fill = new Property<Boolean>("Fill", true);

    @EventHook
    public void onRender3D(Render3DEvent event) {
        if (!this.blastRing.getValue().booleanValue() || mc.theWorld == null) {
            return;
        }
        WorldRenderHelper.begin3D(true, 2.0f);
        for (Entity entity : mc.theWorld.loadedEntityList) {
            double[] center = this.blastCenter(entity);
            if (center == null) continue;
            double radius = center[3];
            boolean inside = mc.thePlayer.getDistance(center[0], center[1], center[2]) <= radius;
            Color color = this.colorOf(entity, inside);
            WorldRenderHelper.ring(center[0] - WorldRenderHelper.viewerX(), center[1] + 0.05 - WorldRenderHelper.viewerY(), center[2] - WorldRenderHelper.viewerZ(), radius, color, 230, this.fill.getValue() != false ? 60 : 0);
        }
        WorldRenderHelper.end3D();
    }

    @EventHook
    public void onRender2D(Render2DEvent event) {
        if (!this.fuseTimer.getValue().booleanValue() || !this.tnt.getValue().booleanValue()) {
            return;
        }
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityTNTPrimed)) continue;
            EntityTNTPrimed tntEntity = (EntityTNTPrimed)entity;
            double[] pos = WorldRenderHelper.interpolate(entity);
            float[] screen = WorldRenderHelper.project(pos[0], pos[1] + 1.4, pos[2]);
            if (screen == null) continue;
            float seconds = Math.max(0.0f, (float)tntEntity.fuse / 20.0f);
            WorldRenderHelper.label(String.format("%.1fs", seconds), screen[0], screen[1], 1.0f, this.colorOf(entity, false).getRGB(), true);
        }
    }

    /** {x, y, z, radius} of where the explosion will happen, or null. */
    private double[] blastCenter(Entity entity) {
        if (entity instanceof EntityTNTPrimed && this.tnt.getValue().booleanValue()) {
            double[] pos = WorldRenderHelper.interpolate(entity);
            return new double[]{pos[0], this.groundBelow(pos[0], pos[1], pos[2]), pos[2], 8.0};
        }
        if (entity instanceof EntityFireball && this.fireballs.getValue().booleanValue()) {
            int power = entity instanceof EntityLargeFireball ? Math.max(1, ((EntityLargeFireball)entity).explosionPower) : 1;
            ProjectileSim.Result result = ProjectileSim.simulate(entity, 100, false);
            Vec3 hit = result != null && result.landing != null ? result.landing : entity.getPositionVector();
            return new double[]{hit.xCoord, this.groundBelow(hit.xCoord, hit.yCoord, hit.zCoord), hit.zCoord, 2.0 * (double)power};
        }
        return null;
    }

    private double groundBelow(double x, double y, double z) {
        BlockPos pos = new BlockPos(x, y, z);
        for (int i = 0; i < 6 && pos.getY() > 0; ++i) {
            if (!mc.theWorld.isAirBlock(pos.down())) {
                return pos.getY();
            }
            pos = pos.down();
        }
        return y;
    }

    private Color colorOf(Entity entity, boolean inside) {
        if (entity instanceof EntityTNTPrimed) {
            // green with a long fuse, red right before it blows
            float t = Math.max(0.0f, Math.min(1.0f, (float)((EntityTNTPrimed)entity).fuse / 80.0f));
            return Color.getHSBColor(t * 0.3333f, 1.0f, 1.0f);
        }
        return inside ? new Color(255, 50, 50) : new Color(255, 140, 30);
    }
}
