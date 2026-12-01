package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.render.WorldRenderHelper;
import ddlc.yuri.utils.world.BlockScanner;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;

/** Floating plate over each bed listing what it is defended with, outermost layer last. */
@ModuleInfo(label="Bed Plates", description="Shows which blocks defend each bed", category=ModuleCategory.RENDER)
public final class BedPlatesModule
extends Module {
    private final Property<Boolean> showDistance = new Property<Boolean>("Show Distance", true);
    private final NumberProperty range = new NumberProperty("Range", 64.0, 8.0, 128.0, 1.0);
    private final NumberProperty layers = new NumberProperty("Layers", 4.0, 1.0, 6.0, 1.0);
    private final NumberProperty scale = new NumberProperty("Scale", 1.0, 0.5, 2.0, 0.1);
    private final BlockScanner scanner = new BlockScanner(state -> state.getBlock() == Blocks.bed && state.getValue(BlockBed.PART) == BlockBed.EnumPartType.FOOT);
    private final Map<BlockPos, List<ItemStack>> defenses = new HashMap<BlockPos, List<ItemStack>>();

    @EventHook
    public void onUpdate(PreUpdateEvent event) {
        this.scanner.tick(((Double)this.range.getValue()).intValue(), 2);
        if (mc.thePlayer.ticksExisted % 10 != 0) {
            return;
        }
        this.defenses.clear();
        for (BlockPos foot : this.scanner.results()) {
            IBlockState state = mc.theWorld.getBlockState(foot);
            if (state.getBlock() != Blocks.bed) continue;
            BlockPos head = foot.offset((EnumFacing)state.getValue(BlockBed.FACING));
            this.defenses.put(foot, this.scanDefense(foot, head));
        }
        this.setSuffix(this.defenses.size() + " Beds");
    }

    /** Distinct blocks around the bed, nearest layer first (layer = blocks distance from the bed). */
    private List<ItemStack> scanDefense(BlockPos foot, BlockPos head) {
        int maxLayer = ((Double)this.layers.getValue()).intValue();
        LinkedHashMap<String, ItemStack> found = new LinkedHashMap<String, ItemStack>();
        for (int layer = 1; layer <= maxLayer; ++layer) {
            for (BlockPos origin : new BlockPos[]{foot, head}) {
                for (int dx = -layer; dx <= layer; ++dx) {
                    for (int dy = 0; dy <= layer; ++dy) {
                        for (int dz = -layer; dz <= layer; ++dz) {
                            if (Math.abs(dx) + dy + Math.abs(dz) != layer) continue;
                            BlockPos pos = origin.add(dx, dy, dz);
                            IBlockState state = mc.theWorld.getBlockState(pos);
                            Block block = state.getBlock();
                            if (block == Blocks.bed || block.getMaterial() == Material.air || block.getMaterial().isLiquid()) continue;
                            Item item = Item.getItemFromBlock(block);
                            if (item == null) continue;
                            int meta = block.damageDropped(state);
                            String key = Item.getIdFromItem(item) + ":" + meta;
                            if (found.containsKey(key)) continue;
                            found.put(key, new ItemStack(item, 1, meta));
                        }
                    }
                }
            }
        }
        return new ArrayList<ItemStack>(found.values());
    }

    @EventHook
    public void onRender2D(Render2DEvent event) {
        double range = (Double)this.range.getValue();
        float s = ((Double)this.scale.getValue()).floatValue();
        for (Map.Entry<BlockPos, List<ItemStack>> entry : this.defenses.entrySet()) {
            BlockPos foot = entry.getKey();
            double distance = Math.sqrt(mc.thePlayer.getDistanceSqToCenter(foot));
            if (distance > range) continue;
            float[] screen = WorldRenderHelper.project((double)foot.getX() + 0.5, (double)foot.getY() + 1.6, (double)foot.getZ() + 0.5);
            if (screen == null) continue;
            this.drawPlate(entry.getValue(), screen[0], screen[1], s, distance);
        }
    }

    private void drawPlate(List<ItemStack> blocks, float x, float y, float s, double distance) {
        int icons = Math.max(1, Math.min(8, blocks.size()));
        String distanceText = this.showDistance.getValue() != false ? (int)distance + "m" : null;
        int width = Math.max(icons * 17 + 3, distanceText == null ? 0 : mc.fontRendererObj.getStringWidth(distanceText) + 6);
        int height = 20 + (distanceText == null ? 0 : 10);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0f);
        GlStateManager.scale(s, s, 1.0f);
        GlStateManager.translate((float)(-width) / 2.0f, (float)(-height), 0.0f);
        Gui.drawRect(0, 0, width, height, new Color(0, 0, 0, 130).getRGB());
        if (blocks.isEmpty()) {
            mc.fontRendererObj.drawStringWithShadow("Open", 4.0f, 6.0f, new Color(255, 80, 80).getRGB());
        } else {
            RenderHelper.enableGUIStandardItemLighting();
            GlStateManager.enableDepth();
            for (int i = 0; i < icons; ++i) {
                mc.getRenderItem().renderItemAndEffectIntoGUI(blocks.get(i), 2 + i * 17, 2);
            }
            GlStateManager.disableDepth();
            RenderHelper.disableStandardItemLighting();
        }
        if (distanceText != null) {
            mc.fontRendererObj.drawStringWithShadow(distanceText, (float)(width - mc.fontRendererObj.getStringWidth(distanceText)) / 2.0f, 20.0f, -1);
        }
        GlStateManager.popMatrix();
        GlStateManager.enableBlend();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    @Override
    public void onDisable() {
        this.scanner.reset();
        this.defenses.clear();
    }
}
