package ddlc.yuri.modules.impl.movement;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.events.impl.client.PacketReceivedEvent;
import ddlc.yuri.api.events.impl.client.PacketSendEvent;
import ddlc.yuri.api.events.impl.player.MotionEvent;
import ddlc.yuri.api.events.impl.player.MoveEvent;
import ddlc.yuri.api.events.impl.player.PlayerAttackEvent;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * The client-side player flies off with noclip while the server keeps receiving the position you
 * had when you turned it on. A copy of you is left standing there, and you snap back on disable.
 */
@ModuleInfo(label="Freecam", description="Move the camera freely without moving your actual player position", category=ModuleCategory.MOVEMENT)
public final class FreecamModule
extends Module {
    private static final int FAKE_ID = -133742;
    private final NumberProperty speed = new NumberProperty("Speed", 3.0, 0.1, 10.0, 0.1);
    private final NumberProperty verticalSpeed = new NumberProperty("Vertical Speed", 3.0, 0.1, 10.0, 0.1);
    private final Property<Boolean> allowInteracting = new Property<Boolean>("Allow Interacting", false);
    private final Property<Boolean> showBody = new Property<Boolean>("Show Body", true);
    private double startX;
    private double startY;
    private double startZ;
    private float startYaw;
    private float startPitch;
    private boolean startGround;
    private boolean active;
    private EntityOtherPlayerMP body;

    @Override
    public void onEnable() {
        if (mc.thePlayer == null || mc.theWorld == null) {
            this.active = false;
            return;
        }
        this.startX = mc.thePlayer.posX;
        this.startY = mc.thePlayer.posY;
        this.startZ = mc.thePlayer.posZ;
        this.startYaw = mc.thePlayer.rotationYaw;
        this.startPitch = mc.thePlayer.rotationPitch;
        this.startGround = mc.thePlayer.onGround;
        this.active = true;
        if (this.showBody.getValue().booleanValue()) {
            this.body = new EntityOtherPlayerMP(mc.theWorld, mc.thePlayer.getGameProfile());
            this.body.clonePlayer(mc.thePlayer, true);
            this.body.copyLocationAndAnglesFrom(mc.thePlayer);
            this.body.rotationYawHead = mc.thePlayer.rotationYawHead;
            this.body.renderYawOffset = mc.thePlayer.renderYawOffset;
            this.body.inventory.copyInventory(mc.thePlayer.inventory);
            mc.theWorld.addEntityToWorld(FAKE_ID, this.body);
        }
    }

    @Override
    public void onDisable() {
        if (this.body != null && mc.theWorld != null) {
            mc.theWorld.removeEntityFromWorld(FAKE_ID);
        }
        this.body = null;
        if (this.active && mc.thePlayer != null) {
            mc.thePlayer.noClip = false;
            mc.thePlayer.setPositionAndRotation(this.startX, this.startY, this.startZ, this.startYaw, this.startPitch);
            mc.thePlayer.motionX = 0.0;
            mc.thePlayer.motionY = 0.0;
            mc.thePlayer.motionZ = 0.0;
            mc.thePlayer.fallDistance = 0.0f;
            mc.thePlayer.onGround = this.startGround;
        }
        this.active = false;
    }

    @EventHook
    public void onPreUpdate(PreUpdateEvent event) {
        if (!this.active) {
            return;
        }
        float yaw = (float)Math.toRadians(mc.thePlayer.rotationYaw);
        double forward = (mc.gameSettings.keyBindForward.isKeyDown() ? 1.0 : 0.0) - (mc.gameSettings.keyBindBack.isKeyDown() ? 1.0 : 0.0);
        double strafe = (mc.gameSettings.keyBindLeft.isKeyDown() ? 1.0 : 0.0) - (mc.gameSettings.keyBindRight.isKeyDown() ? 1.0 : 0.0);
        double length = Math.sqrt(forward * forward + strafe * strafe);
        double horizontal = (Double)this.speed.getValue() * 0.3;
        if (length > 0.0) {
            forward /= length;
            strafe /= length;
        }
        if (mc.currentScreen != null) {
            forward = 0.0;
            strafe = 0.0;
        }
        mc.thePlayer.motionX = (forward * -Math.sin(yaw) + strafe * Math.cos(yaw)) * horizontal;
        mc.thePlayer.motionZ = (forward * Math.cos(yaw) + strafe * Math.sin(yaw)) * horizontal;
        double vertical = (Double)this.verticalSpeed.getValue() * 0.3;
        boolean up = mc.currentScreen == null && mc.gameSettings.keyBindJump.isKeyDown();
        boolean down = mc.currentScreen == null && mc.gameSettings.keyBindSneak.isKeyDown();
        // motion is rewritten every tick, so vanilla gravity/friction applied after the move never builds up
        mc.thePlayer.motionY = (up ? vertical : 0.0) - (down ? vertical : 0.0);
        mc.thePlayer.fallDistance = 0.0f;
        mc.thePlayer.noClip = true;
    }

    @EventHook
    public void onMove(MoveEvent event) {
        if (!this.active) {
            return;
        }
        // movement comes from onPreUpdate; stop vanilla input from adding to it (or jumping/sneaking)
        event.setForward(0.0f);
        event.setStrafe(0.0f);
        event.setJump(false);
        event.setSneak(false);
        mc.thePlayer.noClip = true;
        mc.thePlayer.setSprinting(false);
    }

    @EventHook
    public void onMotion(MotionEvent event) {
        if (!this.active || !event.isPre()) {
            return;
        }
        // the server keeps seeing us standing where freecam started
        event.setPosX(this.startX);
        event.setPosY(this.startY);
        event.setPosZ(this.startZ);
        event.setYaw(this.startYaw);
        event.setPitch(this.startPitch);
        event.setOnGround(this.startGround);
    }

    @EventHook
    public void onTick(ClientTickEvent event) {
        if (!this.active || this.allowInteracting.getValue().booleanValue() || mc.thePlayer == null) {
            return;
        }
        // clicks land on nothing while flying around
        mc.objectMouseOver = new MovingObjectPosition(MovingObjectPosition.MovingObjectType.MISS, new Vec3(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ), EnumFacing.UP, BlockPos.ORIGIN);
        mc.leftClickCounter = 0;
    }

    @EventHook
    public void onAttack(PlayerAttackEvent event) {
        if (this.active && !this.allowInteracting.getValue().booleanValue()) {
            event.setCancelled(true);
        }
    }

    @EventHook
    public void onSend(PacketSendEvent event) {
        if (!this.active) {
            return;
        }
        Packet<?> packet = event.getPacket();
        if (packet instanceof C0BPacketEntityAction) {
            event.setCancelled(true);
            return;
        }
        if (!this.allowInteracting.getValue().booleanValue() && (packet instanceof C02PacketUseEntity || packet instanceof C07PacketPlayerDigging || packet instanceof C08PacketPlayerBlockPlacement || packet instanceof C0APacketAnimation)) {
            event.setCancelled(true);
        }
    }

    @EventHook
    public void onReceive(PacketReceivedEvent event) {
        if (this.active && event.getPacket() instanceof S08PacketPlayerPosLook) {
            // the server moved us: the saved position is stale, so leave freecam where the server put us
            this.active = false;
            mc.addScheduledTask(() -> this.setEnabled(false));
        }
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        this.active = false;
        this.body = null;
        this.setEnabled(false);
    }
}
