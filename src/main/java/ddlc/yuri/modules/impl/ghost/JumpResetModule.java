package ddlc.yuri.modules.impl.ghost;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.PacketReceivedEvent;
import ddlc.yuri.api.events.impl.player.MoveEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.api.properties.impl.Representation;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.play.server.S12PacketEntityVelocity;

@ModuleInfo(label="Jump Reset", description="Jumps the moment you take knockback to reduce how far you fly", category=ModuleCategory.GHOST)
public final class JumpResetModule
extends Module {
    private final NumberProperty chance = new NumberProperty("Chance", 87.0, 0.0, 100.0, 1.0, Representation.PERCENTAGE);
    private final NumberProperty minAccuracy = new NumberProperty("Min Accuracy", 72.0, 0.0, 100.0, 1.0, Representation.PERCENTAGE);
    private final NumberProperty maxAccuracy = new NumberProperty("Max Accuracy", 84.0, 0.0, 100.0, 1.0, Representation.PERCENTAGE);
    private final Property<Boolean> onlyWhenSprinting = new Property<Boolean>("Only While Sprinting", false);
    private final Property<Boolean> onlyForward = new Property<Boolean>("Only While Moving", true);
    // written on the netty thread, consumed on the main thread
    private volatile double pendingX;
    private volatile double pendingY;
    private volatile double pendingZ;
    private volatile boolean pending;
    private int waitTicks;
    private int lateTicks;

    @EventHook
    public void onPacket(PacketReceivedEvent event) {
        if (mc.thePlayer == null || !(event.getPacket() instanceof S12PacketEntityVelocity)) {
            return;
        }
        S12PacketEntityVelocity packet = (S12PacketEntityVelocity)event.getPacket();
        if (packet.getEntityID() != mc.thePlayer.getEntityId() || packet.getMotionY() <= 0) {
            return;
        }
        if (ThreadLocalRandom.current().nextDouble(100.0) >= (Double)this.chance.getValue()) {
            return;
        }
        this.pendingX = (double)packet.getMotionX() / 8000.0;
        this.pendingY = (double)packet.getMotionY() / 8000.0;
        this.pendingZ = (double)packet.getMotionZ() / 8000.0;
        this.pending = true;
    }

    @EventHook
    public void onMove(MoveEvent event) {
        if (this.lateTicks > 0) {
            // deliberately mistimed jump
            if (--this.lateTicks == 0 && mc.thePlayer.onGround) {
                event.setJump(true);
            }
            return;
        }
        if (!this.pending) {
            return;
        }
        // wait until the velocity packet has actually been applied to the player this tick
        boolean applied = Math.abs(mc.thePlayer.motionY - this.pendingY) < 0.01 && Math.abs(mc.thePlayer.motionX - this.pendingX) < 0.01 && Math.abs(mc.thePlayer.motionZ - this.pendingZ) < 0.01;
        if (!applied) {
            if (++this.waitTicks > 3) {
                this.clear();
            }
            return;
        }
        this.clear();
        if (!mc.thePlayer.onGround || mc.thePlayer.isInWater() || mc.thePlayer.isInLava() || mc.thePlayer.isOnLadder() || event.isJump()) {
            return;
        }
        if (this.onlyWhenSprinting.getValue().booleanValue() && !mc.thePlayer.isSprinting()) {
            return;
        }
        if (this.onlyForward.getValue().booleanValue() && event.getForward() == 0.0f && event.getStrafe() == 0.0f) {
            return;
        }
        double min = (Double)this.minAccuracy.getValue();
        double max = Math.max(min, (Double)this.maxAccuracy.getValue());
        double accuracy = min + ThreadLocalRandom.current().nextDouble() * (max - min);
        if (ThreadLocalRandom.current().nextDouble(100.0) < accuracy) {
            event.setJump(true);
        } else {
            this.lateTicks = ThreadLocalRandom.current().nextInt(1, 3);
        }
    }

    private void clear() {
        this.pending = false;
        this.waitTicks = 0;
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        this.clear();
        this.lateTicks = 0;
    }

    @Override
    public void onEnable() {
        this.clear();
        this.lateTicks = 0;
    }
}
