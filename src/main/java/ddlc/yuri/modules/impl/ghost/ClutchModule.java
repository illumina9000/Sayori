package ddlc.yuri.modules.impl.ghost;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.managers.impl.BadPacketsManager;
import ddlc.yuri.managers.impl.RotationManager;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.modules.impl.player.ScaffoldModule;
import ddlc.yuri.utils.client.MathUtils;
import ddlc.yuri.utils.player.BlockUtils;
import ddlc.yuri.utils.player.EnumFacingOffset;
import ddlc.yuri.utils.player.PlayerUtils;
import ddlc.yuri.utils.player.RayCastUtils;
import ddlc.yuri.utils.player.ScaffoldUtils;
import ddlc.yuri.utils.player.packet.PacketUtils;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.util.vector.Vector2f;

/**
 * Rewrite of the 1.3.1 clutch. The old one only ran while shift was held, waited for 3+ ticks of falling
 * with nothing within 10 blocks below, then slowly turned toward one face-centre guess, so it usually aimed
 * after the reachable spot had already gone by.
 *
 * Now: as soon as you are falling (or were just hit) and the simulated fall path lands on nothing within
 * Min Fall, it places exactly like Scaffold's telly bridge does once airborne: target = nearest placeable
 * spot to the block under your feet (PlayerUtils.getPlacePossibility, searching downwards), aim with
 * ScaffoldUtils.computeNormalRotations unless the crosshair is already on that face, and place at
 * ScaffoldUtils.computeHitVec when the server rotation raycasts onto it. Each block it places becomes a
 * support for the next, so it bridges back under you. Swaps back to your previous slot once the fall
 * path is safe.
 *
 * Unlike Scaffold it keeps Y at the feet level the clutch started from (dropping a layer only once that
 * one would be inside the hitbox), only places cells between you and your predicted landing spot, and
 * stops after Max Blocks, so it can't staircase spare blocks down and sideways into the place limit.
 */
@ModuleInfo(label="Clutch", description="Automatically places blocks under you when over void", category=ModuleCategory.GHOST)
public class ClutchModule
extends Module {
    private final NumberProperty rotationSpeedMin = new NumberProperty("Rotation Speed Min", 8.0, 0.0, 10.0, 0.5);
    private final NumberProperty rotationSpeedMax = new NumberProperty("Rotation Speed Max", 10.0, 0.0, 10.0, 0.5);
    private final NumberProperty placeDelayMin = new NumberProperty("Place Delay Min", 0.0, 0.0, 1.0, 1.0);
    private final NumberProperty placeDelayMax = new NumberProperty("Place Delay Max", 0.0, 0.0, 1.0, 1.0);
    private final NumberProperty minFall = new NumberProperty("Min Fall", 4.0, 0.0, 20.0, 1.0);
    private final NumberProperty maxBlocks = new NumberProperty("Max Blocks", 4.0, 1.0, 10.0, 1.0);
    private final Property<Boolean> requireSneak = new Property<Boolean>("Require Sneak", false);
    private final Property<Boolean> switchBack = new Property<Boolean>("Switch Back", true);
    private final float[] target = new float[2];
    private boolean clutching;
    private int previousSlot = -1;
    private int ticksSincePlace;
    private int lockedY;
    private int placed;

    @Override
    public void onEnable() {
        this.clutching = false;
        this.previousSlot = -1;
        this.ticksSincePlace = 0;
        super.onEnable();
    }

    @Override
    public void onDisable() {
        this.stop();
        super.onDisable();
    }

    /** Aura stands down while this is true so it can't steal the rotation mid-clutch. */
    public boolean isClutching() {
        return this.isEnabled() && this.clutching;
    }

    // runs before Aura (2) and RotationManager (3): the first setRotations call of a tick is the one smoothed
    @EventHook(value=1)
    public void onPreUpdate(PreUpdateEvent event) {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || mc.theWorld == null) {
            return;
        }
        this.setSuffix(this.requireSneak.getValue().booleanValue() ? "Shift" : "Auto");
        ++this.ticksSincePlace;
        if (!this.shouldClutch(player)) {
            this.stop();
            return;
        }
        int slot = BlockUtils.findBlock();
        if (slot == -1) {
            this.stop();
            return;
        }
        ItemStack stack = player.inventory.getStackInSlot(slot);
        if (stack == null || !(stack.getItem() instanceof ItemBlock)) {
            this.stop();
            return;
        }
        if (!this.clutching) {
            this.clutching = true;
            this.previousSlot = player.inventory.currentItem;
            Vector2f from = RotationManager.isActive() ? RotationManager.rotations : new Vector2f(player.rotationYaw, player.rotationPitch);
            this.target[0] = from.x;
            this.target[1] = from.y;
            this.lockedY = MathHelper.floor_double(player.getEntityBoundingBox().minY + 0.001);
            this.placed = 0;
        }
        player.inventory.currentItem = slot;
        if (this.placed >= this.maxBlocks.getValue().intValue()) {
            return;
        }
        // fallen past the locked layer: a block there would be inside us, so drop one layer
        if ((double)this.lockedY > player.getEntityBoundingBox().minY + 0.001) {
            this.lockedY = MathHelper.floor_double(player.getEntityBoundingBox().minY + 0.001);
        }

        // Scaffold target with keep-Y: only the layer under the locked feet level. Following the feet
        // every tick while falling is what made it staircase blocks down and sideways.
        // offset 0 / downwards false like Scaffold: with -1 / true it only accepted cells 2+ below the feet
        Vec3 targetBlock = PlayerUtils.getPlacePossibility(0.0, 0.0, 0.0, this.lockedY, false, true);
        if (targetBlock == null || !this.onPath(player, new BlockPos(targetBlock.xCoord, targetBlock.yCoord, targetBlock.zCoord))) {
            return;
        }
        EnumFacingOffset enumFacing = PlayerUtils.getEnumFacing(targetBlock, false, true);
        if (enumFacing == null || enumFacing.getEnumFacing() == null) {
            return;
        }
        BlockPos blockFace = new BlockPos(targetBlock.xCoord, targetBlock.yCoord, targetBlock.zCoord).add(enumFacing.getOffset().xCoord, enumFacing.getOffset().yCoord, enumFacing.getOffset().zCoord);

        // Scaffold doRotations (telly, airborne): keep the aim while the crosshair is already on the face
        mc.entityRenderer.getMouseOver(1.0f);
        MovingObjectPosition over = mc.objectMouseOver;
        if (over == null || over.sideHit != enumFacing.getEnumFacing() || !blockFace.equals(over.getBlockPos())) {
            ScaffoldUtils.computeNormalRotations(blockFace, enumFacing, this.target);
        }
        double speed = MathUtils.getRandom(this.rotationSpeedMin.getValue(), this.rotationSpeedMax.getValue());
        RotationManager.setRotations(new Vector2f(this.target[0], this.target[1]), speed, RotationManager.MovementFix.NORMAL);

        // Scaffold place(): only once the server rotation raycasts onto the face
        int delay = (int)Math.round(MathUtils.getRandom(this.placeDelayMin.getValue().intValue(), this.placeDelayMax.getValue().intValue()));
        if (this.ticksSincePlace <= delay || BadPacketsManager.bad(false, true, false, false, true) || !RayCastUtils.overBlock(enumFacing.getEnumFacing(), blockFace, false)) {
            return;
        }
        Vec3 hitVec = ScaffoldUtils.computeHitVec(blockFace, enumFacing);
        if (mc.playerController.onPlayerRightClick(player, mc.theWorld, stack, blockFace, enumFacing.getEnumFacing(), hitVec)) {
            PacketUtils.sendPacket(new C0APacketAnimation());
            this.ticksSincePlace = 0;
            ++this.placed;
        }
        if (stack.stackSize == 0) {
            player.inventory.mainInventory[player.inventory.currentItem] = null;
        }
    }

    private boolean shouldClutch(EntityPlayerSP player) {
        if (player.ticksExisted <= 50 || player.onGround || player.capabilities.isFlying || player.isRiding() || player.isInWater() || player.isInLava() || player.isOnLadder() || mc.currentScreen != null) {
            return false;
        }
        if (Yuri.INSTANCE.getModuleManager().getModule(ScaffoldModule.class).isEnabled()) {
            return false;
        }
        if (this.requireSneak.getValue().booleanValue() && !GameSettings.isKeyDown(mc.gameSettings.keyBindSneak)) {
            return false;
        }
        // a normal jump is only a problem once it starts coming down; knockback is a problem right away
        if (player.motionY >= 0.0 && player.hurtTime == 0 && !this.clutching) {
            return false;
        }
        return !this.willLand(player);
    }

    /** Whether the predicted fall path hits something within Min Fall (including blocks we already placed). */
    private boolean willLand(EntityPlayerSP player) {
        int top = MathHelper.floor_double(player.getEntityBoundingBox().minY) - 1;
        int bottom = MathHelper.floor_double(player.getEntityBoundingBox().minY - this.minFall.getValue());
        for (int layer = top; layer >= bottom; --layer) {
            AxisAlignedBB landing = this.landingBox(player, layer + 1);
            if (landing == null) {
                return false;
            }
            AxisAlignedBB column = new AxisAlignedBB(landing.minX, layer, landing.minZ, landing.maxX, layer + 1, landing.maxZ);
            if (!mc.theWorld.getCollidingBoundingBoxes(player, column).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** The cell lies between where we are and where we land on its layer: it catches us or is a step toward that. */
    private boolean onPath(EntityPlayerSP player, BlockPos cell) {
        AxisAlignedBB landing = this.landingBox(player, cell.getY() + 1);
        if (landing == null) {
            return false;
        }
        AxisAlignedBB path = player.getEntityBoundingBox().union(landing);
        return (double)(cell.getX() + 1) > path.minX && (double)cell.getX() < path.maxX && (double)(cell.getZ() + 1) > path.minZ && (double)cell.getZ() < path.maxZ;
    }

    /** Hitbox (X/Z only, Y is not moved) at the moment its feet reach blockTop, following vanilla air physics. Null if we never get there. */
    private AxisAlignedBB landingBox(EntityPlayerSP player, double blockTop) {
        AxisAlignedBB box = player.getEntityBoundingBox();
        double x = 0.0;
        double z = 0.0;
        double y = box.minY;
        double mx = player.motionX;
        double my = player.motionY;
        double mz = player.motionZ;
        for (int tick = 0; tick < 60; ++tick) {
            if (y <= blockTop) {
                return box.offset(x, 0.0, z);
            }
            x += mx;
            y += my;
            z += mz;
            mx *= 0.91;
            mz *= 0.91;
            my = (my - 0.08) * 0.98;
        }
        return null;
    }

    private void stop() {
        if (this.clutching && this.switchBack.getValue().booleanValue() && mc.thePlayer != null && this.previousSlot >= 0 && this.previousSlot < 9) {
            mc.thePlayer.inventory.currentItem = this.previousSlot;
        }
        this.clutching = false;
        this.previousSlot = -1;
    }
}
