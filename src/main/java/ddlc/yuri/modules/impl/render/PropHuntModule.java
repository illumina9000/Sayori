package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.render.Render3DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.render.WorldRenderHelper;
import java.awt.Color;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

/**
 * Prop hunt hiders are invisible players dragging a disguise around: a falling block entity or an
 * armor stand wearing a block. Box all three so hidden props stand out.
 */
@ModuleInfo(label="Prop Hunt", description="Shows where hidden props are", category=ModuleCategory.RENDER)
public final class PropHuntModule
extends Module {
    private static final Color PLAYER = new Color(255, 60, 60);
    private static final Color DISGUISE = new Color(255, 210, 40);
    private final Property<Boolean> invisiblePlayers = new Property<Boolean>("Invisible Players", true);
    private final Property<Boolean> fallingBlocks = new Property<Boolean>("Block Disguises", true);
    private final Property<Boolean> armorStands = new Property<Boolean>("Armor Stand Disguises", true);
    private final Property<Boolean> filled = new Property<Boolean>("Filled", true);

    @EventHook
    public void onRender3D(Render3DEvent event) {
        if (mc.theWorld == null) {
            return;
        }
        WorldRenderHelper.begin3D(true, 2.0f);
        for (Entity entity : mc.theWorld.loadedEntityList) {
            Color color = this.colorOf(entity);
            if (color == null) continue;
            if (this.filled.getValue().booleanValue()) {
                WorldRenderHelper.filledBox(WorldRenderHelper.renderBox(entity), color, 50);
            }
            WorldRenderHelper.outlineBox(WorldRenderHelper.renderBox(entity), color, 230);
        }
        WorldRenderHelper.end3D();
    }

    private Color colorOf(Entity entity) {
        if (entity instanceof EntityPlayer) {
            return entity != mc.thePlayer && entity.isInvisible() && this.invisiblePlayers.getValue() != false ? PLAYER : null;
        }
        if (entity instanceof EntityFallingBlock) {
            return this.fallingBlocks.getValue() != false ? DISGUISE : null;
        }
        if (entity instanceof EntityArmorStand && this.armorStands.getValue().booleanValue()) {
            ItemStack head = ((EntityArmorStand)entity).getEquipmentInSlot(4);
            return head != null && head.getItem() instanceof ItemBlock ? DISGUISE : null;
        }
        return null;
    }
}
