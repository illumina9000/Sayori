package ddlc.yuri.modules.impl.combat;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.events.impl.client.PacketReceivedEvent;
import ddlc.yuri.api.events.impl.player.PlayerAttackEvent;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.api.properties.impl.Representation;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.Packet;
import net.minecraft.network.play.INetHandlerPlayClient;
import net.minecraft.network.play.server.S00PacketKeepAlive;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S07PacketRespawn;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S40PacketDisconnect;

/**
 * Holds your incoming knockback (and everything received after it, so packet order is kept)
 * for a short moment, so you stay in place and keep trading a little longer.
 */
@ModuleInfo(label="Knockback Delay", description="Delays the knockback you take for a moment so you stay in range", category=ModuleCategory.COMBAT)
public final class KnockbackDelayModule
extends Module {
    private final NumberProperty chance = new NumberProperty("Chance", 25.0, 0.0, 100.0, 1.0, Representation.PERCENTAGE);
    private final NumberProperty minAirDelay = new NumberProperty("Min Air Delay", 50.0, 0.0, 1000.0, 5.0, Representation.MILLISECONDS);
    private final NumberProperty maxAirDelay = new NumberProperty("Max Air Delay", 100.0, 0.0, 1000.0, 5.0, Representation.MILLISECONDS);
    private final NumberProperty minGroundDelay = new NumberProperty("Min Ground Delay", 200.0, 0.0, 1000.0, 5.0, Representation.MILLISECONDS);
    private final NumberProperty maxGroundDelay = new NumberProperty("Max Ground Delay", 250.0, 0.0, 1000.0, 5.0, Representation.MILLISECONDS);
    private final Property<Boolean> onlyInCombat = new Property<Boolean>("Only In Combat", true);
    private final List<Packet<?>> held = new ArrayList<Packet<?>>();
    private volatile boolean holding;
    private volatile long releaseAt;
    private volatile long lastAttack;
    private boolean flushing;

    @EventHook(value=0)
    public void onPacket(PacketReceivedEvent event) {
        if (mc.thePlayer == null || this.flushing) {
            return;
        }
        Packet<?> packet = event.getPacket();
        if (packet instanceof S00PacketKeepAlive) {
            return;
        }
        synchronized (this.held) {
            if (this.holding) {
                if (packet instanceof S08PacketPlayerPosLook || packet instanceof S07PacketRespawn || packet instanceof S01PacketJoinGame || packet instanceof S40PacketDisconnect) {
                    // never sit on teleports / world changes; let the main thread flush first
                    this.releaseAt = 0L;
                }
                this.held.add(packet);
                event.setCancelled(true);
                return;
            }
            if (!(packet instanceof S12PacketEntityVelocity) || ((S12PacketEntityVelocity)packet).getEntityID() != mc.thePlayer.getEntityId()) {
                return;
            }
            if (this.onlyInCombat.getValue().booleanValue() && System.currentTimeMillis() - this.lastAttack > 1500L) {
                return;
            }
            if (ThreadLocalRandom.current().nextDouble(100.0) >= (Double)this.chance.getValue()) {
                return;
            }
            boolean ground = mc.thePlayer.onGround;
            double min = ground ? (Double)this.minGroundDelay.getValue() : (Double)this.minAirDelay.getValue();
            double max = Math.max(min, ground ? (Double)this.maxGroundDelay.getValue() : (Double)this.maxAirDelay.getValue());
            this.releaseAt = System.currentTimeMillis() + (long)(min + ThreadLocalRandom.current().nextDouble() * (max - min));
            this.holding = true;
            this.held.add(packet);
            event.setCancelled(true);
        }
    }

    @EventHook
    public void onAttack(PlayerAttackEvent event) {
        this.lastAttack = System.currentTimeMillis();
    }

    @EventHook
    public void onTick(ClientTickEvent event) {
        this.setSuffix(((Double)this.chance.getValue()).intValue() + "%");
        this.releaseIfDue();
    }

    @EventHook
    public void onRender(Render2DEvent event) {
        this.releaseIfDue();
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        this.release();
    }

    @Override
    public void onDisable() {
        this.release();
    }

    private void releaseIfDue() {
        if (this.holding && System.currentTimeMillis() >= this.releaseAt) {
            this.release();
        }
    }

    private void release() {
        ArrayList<Packet<?>> packets;
        synchronized (this.held) {
            this.holding = false;
            packets = new ArrayList<Packet<?>>(this.held);
            this.held.clear();
        }
        if (packets.isEmpty() || mc.getNetHandler() == null) {
            return;
        }
        this.flushing = true;
        try {
            for (Packet<?> packet : packets) {
                try {
                    ((Packet<INetHandlerPlayClient>)packet).processPacket(mc.getNetHandler());
                }
                catch (Exception exception) {
                    // a stale packet (e.g. entity already gone) must not take the rest down with it
                }
            }
        }
        finally {
            this.flushing = false;
        }
    }
}
