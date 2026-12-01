package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.player.ProjectileSim;
import ddlc.yuri.utils.render.NamedColor;
import ddlc.yuri.utils.render.WorldRenderHelper;
import java.awt.Color;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

/** Warns about projectiles that are going to hit (or land near) you, pointing at where they come from. */
@ModuleInfo(label="Indicators", description="On-screen warnings for incoming projectiles", category=ModuleCategory.RENDER)
public final class IndicatorsModule
extends Module {
    private final ModeProperty<ColorMode> colorMode = new ModeProperty<ColorMode>("Color Mode", ColorMode.THREAT);
    private final ModeProperty<NamedColor> uncommonColor = new ModeProperty<NamedColor>("Uncommon Projectile Color", NamedColor.RED);
    private final Property<Boolean> arrows = new Property<Boolean>("Show Arrows", true);
    private final Property<Boolean> pearls = new Property<Boolean>("Show Ender Pearls", true);
    private final Property<Boolean> fireballs = new Property<Boolean>("Show Fireballs", true);
    private final Property<Boolean> others = new Property<Boolean>("Show Others", true);
    private final NumberProperty dangerRadius = new NumberProperty("Danger Radius", 2.0, 0.5, 6.0, 0.25);
    private final NumberProperty pearlRadius = new NumberProperty("Pearl Radius", 12.0, 2.0, 40.0, 1.0, this.pearls::getValue);
    private final NumberProperty radius = new NumberProperty("Ring Radius", 40.0, 15.0, 150.0, 1.0);

    @EventHook
    public void onRender2D(Render2DEvent event) {
        if (mc.theWorld == null || mc.thePlayer == null) {
            return;
        }
        ScaledResolution sr = new ScaledResolution(mc);
        float cx = (float)sr.getScaledWidth() / 2.0f;
        float cy = (float)sr.getScaledHeight() / 2.0f;
        float ring = ((Double)this.radius.getValue()).floatValue();
        float viewYaw = mc.thePlayer.prevRotationYaw + (mc.thePlayer.rotationYaw - mc.thePlayer.prevRotationYaw) * event.partialTicks;
        AxisAlignedBB self = mc.thePlayer.getEntityBoundingBox();
        double danger = (Double)this.dangerRadius.getValue();
        for (Entity entity : mc.theWorld.loadedEntityList) {
            ProjectileSim.Result result;
            if (!this.shouldShow(entity) || !IndicatorsModule.approaching(entity) || (result = ProjectileSim.simulate(entity, 120, false)) == null) continue;
            boolean pearl = entity instanceof EntityEnderPearl;
            int impactTick = this.ticksUntilNear(result, self.expand(danger, danger, danger));
            if (impactTick < 0) {
                if (!pearl || result.landing == null || result.landing.distanceTo(mc.thePlayer.getPositionVector()) > (Double)this.pearlRadius.getValue()) continue;
                impactTick = result.ticks;
            }
            double angle = Math.toRadians(MathHelper.wrapAngleTo180_float((float)Math.toDegrees(Math.atan2(entity.posZ - mc.thePlayer.posZ, entity.posX - mc.thePlayer.posX)) - 90.0f - viewYaw));
            float x = cx + (float)Math.sin(angle) * ring;
            float y = cy - (float)Math.cos(angle) * ring;
            Color color = this.colorFor(entity, impactTick);
            WorldRenderHelper.triangle(x, y, 7.0f, angle, color.getRGB());
            String label = (pearl ? "Pearl " : "") + String.format("%.1fs", (float)impactTick / 20.0f);
            mc.fontRendererObj.drawStringWithShadow(label, x - (float)mc.fontRendererObj.getStringWidth(label) / 2.0f, y + 8.0f, color.getRGB());
        }
    }

    // Skips our own shots (and anything flying away from us).
    private static boolean approaching(Entity entity) {
        double dx = mc.thePlayer.posX - entity.posX;
        double dy = mc.thePlayer.posY + 1.0 - entity.posY;
        double dz = mc.thePlayer.posZ - entity.posZ;
        return dx * entity.motionX + dy * entity.motionY + dz * entity.motionZ > 0.0 || entity instanceof EntityEnderPearl && entity.ticksExisted > 5;
    }

    // First simulated tick at which the projectile path enters the danger box, or -1.
    private int ticksUntilNear(ProjectileSim.Result result, AxisAlignedBB box) {
        for (int i = 1; i < result.points.size(); ++i) {
            Vec3 a = result.points.get(i - 1);
            Vec3 b = result.points.get(i);
            if (!box.isVecInside(b) && box.calculateIntercept(a, b) == null) continue;
            return i;
        }
        return -1;
    }

    private Color colorFor(Entity entity, int ticks) {
        boolean uncommon = !(entity instanceof EntityArrow) && !(entity instanceof EntityEnderPearl);
        if (uncommon) {
            return ((NamedColor)((Object)this.uncommonColor.getValue())).get();
        }
        if (this.colorMode.getValue() == ColorMode.STATIC) {
            return ProjectilesModule.colorOf(entity);
        }
        if (ticks <= 10) {
            return new Color(255, 40, 40);
        }
        if (ticks <= 20) {
            return new Color(255, 150, 30);
        }
        return new Color(255, 230, 60);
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
        if (entity instanceof EntityFireball) {
            return this.fireballs.getValue();
        }
        return this.others.getValue();
    }

    public static enum ColorMode {
        THREAT("Threat"),
        STATIC("Static");

        private final String name;

        private ColorMode(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}
