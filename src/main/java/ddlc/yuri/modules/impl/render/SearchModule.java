package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.events.impl.render.Render3DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.render.NamedColor;
import ddlc.yuri.utils.render.WorldRenderHelper;
import ddlc.yuri.utils.world.BlockScanner;
import ddlc.yuri.utils.world.IdList;
import java.awt.Color;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;

@ModuleInfo(label="Search", description="Renders an outline of chosen blocks through walls", category=ModuleCategory.RENDER)
public final class SearchModule
extends Module {
    private final Property<String> blocks = new Property<String>("Blocks", "diamond_ore, emerald_ore, gold_ore, mob_spawner, obsidian, bed");
    private final NumberProperty range = new NumberProperty("Range", 50.0, 8.0, 128.0, 1.0);
    private final NumberProperty maxBlocks = new NumberProperty("Max Blocks", 400.0, 10.0, 2000.0, 10.0);
    private final ModeProperty<NamedColor> color = new ModeProperty<NamedColor>("Color", NamedColor.CLIENT);
    private final Property<Boolean> blockColors = new Property<Boolean>("Use Block Colors", true);
    private final Property<Boolean> filled = new Property<Boolean>("Filled", true);
    private final NumberProperty lineWidth = new NumberProperty("Line Width", 1.5, 0.5, 5.0, 0.25);
    private volatile Set<Block> targets = Collections.emptySet();
    private String parsedFrom;
    private final BlockScanner scanner = new BlockScanner(state -> this.targets.contains(state.getBlock()));

    @EventHook
    public void onUpdate(PreUpdateEvent event) {
        String raw = this.blocks.getValue();
        if (!raw.equals(this.parsedFrom)) {
            this.parsedFrom = raw;
            this.targets = IdList.blocks(raw);
            this.scanner.reset();
        }
        this.setSuffix(((Double)this.range.getValue()).intValue() + " Range");
        this.scanner.tick(((Double)this.range.getValue()).intValue(), 2);
    }

    @EventHook
    public void onRender3D(Render3DEvent event) {
        List<BlockPos> found = this.scanner.results();
        if (found.isEmpty()) {
            return;
        }
        double range = (Double)this.range.getValue();
        double rangeSq = range * range;
        double px = mc.thePlayer.posX;
        double py = mc.thePlayer.posY;
        double pz = mc.thePlayer.posZ;
        found.sort((a, b) -> Double.compare(a.distanceSqToCenter(px, py, pz), b.distanceSqToCenter(px, py, pz)));
        int limit = ((Double)this.maxBlocks.getValue()).intValue();
        WorldRenderHelper.begin3D(true, ((Double)this.lineWidth.getValue()).floatValue());
        int drawn = 0;
        for (BlockPos pos : found) {
            if (drawn >= limit || pos.distanceSqToCenter(px, py, pz) > rangeSq) break;
            IBlockState state = mc.theWorld.getBlockState(pos);
            if (!this.targets.contains(state.getBlock())) continue;
            Block block = state.getBlock();
            block.setBlockBoundsBasedOnState(mc.theWorld, pos);
            AxisAlignedBB box = new AxisAlignedBB((double)pos.getX() + block.getBlockBoundsMinX(), (double)pos.getY() + block.getBlockBoundsMinY(), (double)pos.getZ() + block.getBlockBoundsMinZ(), (double)pos.getX() + block.getBlockBoundsMaxX(), (double)pos.getY() + block.getBlockBoundsMaxY(), (double)pos.getZ() + block.getBlockBoundsMaxZ()).offset(-WorldRenderHelper.viewerX(), -WorldRenderHelper.viewerY(), -WorldRenderHelper.viewerZ());
            Color c = this.colorOf(state);
            if (this.filled.getValue().booleanValue()) {
                WorldRenderHelper.filledBox(box, c, 45);
            }
            WorldRenderHelper.outlineBox(box, c, 230);
            ++drawn;
        }
        WorldRenderHelper.end3D();
    }

    private Color colorOf(IBlockState state) {
        if (!this.blockColors.getValue().booleanValue()) {
            return ((NamedColor)((Object)this.color.getValue())).get();
        }
        Block block = state.getBlock();
        // ores all share stone's map colour, so give the common ones their own
        if (block == Blocks.diamond_ore || block == Blocks.diamond_block) {
            return new Color(80, 235, 230);
        }
        if (block == Blocks.emerald_ore || block == Blocks.emerald_block) {
            return new Color(40, 220, 90);
        }
        if (block == Blocks.gold_ore || block == Blocks.gold_block) {
            return new Color(255, 215, 40);
        }
        if (block == Blocks.iron_ore || block == Blocks.iron_block) {
            return new Color(215, 170, 140);
        }
        if (block == Blocks.coal_ore) {
            return new Color(70, 70, 70);
        }
        if (block == Blocks.lapis_ore) {
            return new Color(40, 80, 230);
        }
        if (block == Blocks.redstone_ore || block == Blocks.lit_redstone_ore) {
            return new Color(240, 30, 30);
        }
        if (block == Blocks.quartz_ore) {
            return new Color(240, 235, 225);
        }
        if (block == Blocks.mob_spawner) {
            return new Color(255, 90, 200);
        }
        if (block == Blocks.obsidian) {
            return new Color(130, 60, 220);
        }
        if (block == Blocks.chest || block == Blocks.trapped_chest) {
            return new Color(255, 160, 30);
        }
        if (block == Blocks.ender_chest) {
            return new Color(170, 60, 255);
        }
        int rgb = block.getMapColor(state).colorValue;
        return rgb == 0 ? ((NamedColor)((Object)this.color.getValue())).get() : new Color(rgb);
    }

    @Override
    public void onDisable() {
        this.scanner.reset();
    }
}
