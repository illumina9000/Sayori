package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.world.IdList;
import java.util.Collections;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.world.IBlockAccess;
import org.lwjgl.opengl.GL14;

/**
 * Chosen blocks render normally and fully lit; everything else is either hidden (opacity 0) or
 * moved to the translucent pass and drawn see-through. The static hooks below are patched into
 * Block, BlockModelRenderer, RenderChunk and RenderGlobal, and may be called from chunk builder threads.
 */
@ModuleInfo(label="Xray", description="See ores and other chosen blocks through the world", category=ModuleCategory.RENDER)
public final class XrayModule
extends Module {
    private static final int GL_CONSTANT_ALPHA = 32771;
    private static final int GL_ONE_MINUS_CONSTANT_ALPHA = 32772;
    public static volatile boolean active;
    private static volatile Set<Block> xrayBlocks = Collections.emptySet();
    private static volatile float opacityValue;
    private final Property<String> blocks = new Property<String>("Blocks", "gold_ore, diamond_ore, emerald_ore, iron_ore, coal_ore, lapis_ore, redstone_ore, lit_redstone_ore, quartz_ore, mob_spawner, chest");
    private final NumberProperty opacity = new NumberProperty("Opacity", 60.0, 0.0, 100.0, 1.0);
    private String parsedFrom;
    private double appliedOpacity = -1.0;

    @Override
    public void onEnable() {
        this.parsedFrom = null;
        this.appliedOpacity = -1.0;
        this.apply();
    }

    @Override
    public void onDisable() {
        active = false;
        XrayModule.reloadChunks();
    }

    @EventHook
    public void onUpdate(PreUpdateEvent event) {
        this.apply();
    }

    private void apply() {
        String raw = this.blocks.getValue();
        double currentOpacity = (Double)this.opacity.getValue();
        if (raw.equals(this.parsedFrom) && currentOpacity == this.appliedOpacity && active) {
            return;
        }
        this.parsedFrom = raw;
        this.appliedOpacity = currentOpacity;
        xrayBlocks = IdList.blocks(raw);
        opacityValue = (float)(currentOpacity / 100.0);
        this.setSuffix(IdList.summary(xrayBlocks, "Xray Blocks"));
        active = true;
        XrayModule.reloadChunks();
    }

    private static void reloadChunks() {
        if (mc.renderGlobal != null && mc.theWorld != null) {
            mc.renderGlobal.loadRenderers();
        }
    }

    public static boolean isXray(Block block) {
        return xrayBlocks.contains(block);
    }

    /** BlockModelRenderer: Block.shouldSideBeRendered(world, neighbourPos, side). */
    public static boolean side(Block block, IBlockAccess world, BlockPos neighbour, EnumFacing side, boolean vanilla) {
        if (!active) {
            return vanilla;
        }
        if (XrayModule.isXray(block)) {
            // show every face except ones touching more of the same block
            return world.getBlockState(neighbour).getBlock() != block;
        }
        return opacityValue > 0.0f && vanilla;
    }

    /** RenderChunk.rebuildChunk: Block.getBlockLayer(). */
    public static EnumWorldBlockLayer layer(Block block, EnumWorldBlockLayer vanilla) {
        if (!active || opacityValue <= 0.0f || opacityValue >= 1.0f || XrayModule.isXray(block)) {
            return vanilla;
        }
        return EnumWorldBlockLayer.TRANSLUCENT;
    }

    /** RenderChunk.rebuildChunk: Block.isOpaqueCube() for cave culling; nothing hides chunks behind it. */
    public static boolean opaqueForCulling(boolean vanilla) {
        return vanilla && !active;
    }

    /** Block.getMixedBrightnessForBlock: full bright so blocks deep underground are visible. */
    public static boolean fullBright() {
        return active;
    }

    /** RenderGlobal.renderBlockLayer(layer): fade the translucent pass to the chosen opacity. */
    public static void preLayer(EnumWorldBlockLayer layer) {
        if (!active || layer != EnumWorldBlockLayer.TRANSLUCENT || opacityValue <= 0.0f || opacityValue >= 1.0f) {
            return;
        }
        GL14.glBlendColor(1.0f, 1.0f, 1.0f, opacityValue);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL_CONSTANT_ALPHA, GL_ONE_MINUS_CONSTANT_ALPHA, 1, 0);
    }

    public static void postLayer(EnumWorldBlockLayer layer) {
        if (!active || layer != EnumWorldBlockLayer.TRANSLUCENT || opacityValue <= 0.0f || opacityValue >= 1.0f) {
            return;
        }
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
    }
}
