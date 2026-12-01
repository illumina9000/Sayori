package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.events.impl.render.Render3DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.render.WorldRenderHelper;
import java.awt.Color;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;

@ModuleInfo(label="Item ESP", description="Renders tags on dropped items", category=ModuleCategory.RENDER)
public final class ItemESPModule
extends Module {
    private final Property<Boolean> autoScale = new Property<Boolean>("Auto Scale", true);
    private final NumberProperty scale = new NumberProperty("Scale", 1.0, 0.3, 3.0, 0.1);
    private final NumberProperty maxDistance = new NumberProperty("Max Distance", 48.0, 4.0, 128.0, 1.0);
    private final Property<Boolean> showCount = new Property<Boolean>("Show Count", true);
    private final Property<Boolean> box = new Property<Boolean>("Box", false);

    @EventHook
    public void onRender2D(Render2DEvent event) {
        double max = (Double)this.maxDistance.getValue();
        for (Entity entity : mc.theWorld.loadedEntityList) {
            float[] screen;
            double distance;
            if (!(entity instanceof EntityItem) || (distance = (double)mc.thePlayer.getDistanceToEntity(entity)) > max) continue;
            double[] pos = WorldRenderHelper.interpolate(entity);
            if ((screen = WorldRenderHelper.project(pos[0], pos[1] + 0.6, pos[2])) == null) continue;
            ItemStack stack = ((EntityItem)entity).getEntityItem();
            if (stack == null) continue;
            String text = stack.getDisplayName();
            if (this.showCount.getValue().booleanValue() && stack.stackSize > 1) {
                text = text + " §7x" + stack.stackSize;
            }
            float s = ((Double)this.scale.getValue()).floatValue();
            if (this.autoScale.getValue().booleanValue()) {
                // shrink with distance, but never below readable size
                s *= (float)Math.max(0.5, Math.min(1.0, 1.0 - (distance - 4.0) / 60.0));
            }
            WorldRenderHelper.label(stack.getRarity().rarityColor + text, screen[0], screen[1], s, -1, true);
        }
    }

    @EventHook
    public void onRender3D(Render3DEvent event) {
        if (!this.box.getValue().booleanValue()) {
            return;
        }
        double max = (Double)this.maxDistance.getValue();
        WorldRenderHelper.begin3D(true, 1.0f);
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityItem) || (double)mc.thePlayer.getDistanceToEntity(entity) > max) continue;
            WorldRenderHelper.outlineBox(WorldRenderHelper.renderBox(entity), Color.WHITE, 180);
        }
        WorldRenderHelper.end3D();
    }
}
