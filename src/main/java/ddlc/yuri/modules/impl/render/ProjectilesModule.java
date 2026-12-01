package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.render.Render3DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.managers.impl.ColorManager;
import ddlc.yuri.utils.player.ProjectileSim;
import ddlc.yuri.utils.render.WorldRenderHelper;
import java.awt.Color;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;

@ModuleInfo(label="Projectiles", description="Shows the trajectories of projectiles already in the air", category=ModuleCategory.RENDER)
public final class ProjectilesModule
extends Module {
    private final Property<Boolean> arrows = new Property<Boolean>("Show Arrows", true);
    private final Property<Boolean> pearls = new Property<Boolean>("Show Pearls", true);
    private final Property<Boolean> others = new Property<Boolean>("Show Others", true);
    private final Property<Boolean> landing = new Property<Boolean>("Landing Marker", true);
    private final NumberProperty lineWidth = new NumberProperty("Line Width", 2.0, 0.5, 5.0, 0.25);

    @EventHook
    public void onRender3D(Render3DEvent event) {
        if (mc.theWorld == null) {
            return;
        }
        double vx = WorldRenderHelper.viewerX();
        double vy = WorldRenderHelper.viewerY();
        double vz = WorldRenderHelper.viewerZ();
        WorldRenderHelper.begin3D(true, ((Double)this.lineWidth.getValue()).floatValue());
        for (Entity entity : mc.theWorld.loadedEntityList) {
            ProjectileSim.Result result;
            if (!this.shouldShow(entity) || (result = ProjectileSim.simulate(entity, 200, true)) == null || result.points.size() < 2) continue;
            Color color = ProjectilesModule.colorOf(entity);
            Tessellator tessellator = Tessellator.getInstance();
            WorldRenderer buffer = tessellator.getWorldRenderer();
            buffer.begin(3, DefaultVertexFormats.POSITION_COLOR);
            // start from the interpolated position so the line stays glued to the projectile
            double[] start = WorldRenderHelper.interpolate(entity);
            buffer.pos(start[0] - vx, start[1] - vy, start[2] - vz).color(color.getRed(), color.getGreen(), color.getBlue(), 230).endVertex();
            int last = result.points.size() - 1;
            for (int i = 1; i <= last; ++i) {
                Vec3 point = result.points.get(i);
                int alpha = 230 - (int)(170.0f * (float)i / (float)last);
                buffer.pos(point.xCoord - vx, point.yCoord - vy, point.zCoord - vz).color(color.getRed(), color.getGreen(), color.getBlue(), alpha).endVertex();
            }
            tessellator.draw();
            if (!this.landing.getValue().booleanValue() || result.landing == null) continue;
            Vec3 hit = result.landing;
            AxisAlignedBB marker = new AxisAlignedBB(hit.xCoord - 0.2 - vx, hit.yCoord - 0.2 - vy, hit.zCoord - 0.2 - vz, hit.xCoord + 0.2 - vx, hit.yCoord + 0.2 - vy, hit.zCoord + 0.2 - vz);
            WorldRenderHelper.filledBox(marker, color, 70);
            WorldRenderHelper.outlineBox(marker, color, 230);
        }
        WorldRenderHelper.end3D();
    }

    private boolean shouldShow(Entity entity) {
        if (!ProjectileSim.isProjectile(entity)) {
            return false;
        }
        if (entity instanceof EntityArrow) {
            return this.arrows.getValue();
        }
        if (entity instanceof EntityEnderPearl) {
            return this.pearls.getValue();
        }
        return this.others.getValue();
    }

    static Color colorOf(Entity entity) {
        if (entity instanceof EntityArrow) {
            return new Color(255, 255, 255);
        }
        if (entity instanceof EntityEnderPearl) {
            return new Color(170, 80, 255);
        }
        if (entity instanceof EntityFireball) {
            return new Color(255, 120, 30);
        }
        return ColorManager.getColor();
    }
}
