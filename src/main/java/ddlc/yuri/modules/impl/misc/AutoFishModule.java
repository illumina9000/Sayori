package ddlc.yuri.modules.impl.misc;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.events.impl.client.PacketReceivedEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.api.properties.impl.Representation;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.S29PacketSoundEffect;

@ModuleInfo(label="Auto Fish", description="Reels in when a fish bites and casts again", category=ModuleCategory.MISC)
public final class AutoFishModule
extends Module {
    private final Property<Boolean> refillRods = new Property<Boolean>("Refill Rods", true);
    private final Property<Boolean> recast = new Property<Boolean>("Recast", true);
    private final NumberProperty minDelay = new NumberProperty("Min Click Delay", 75.0, 0.0, 1000.0, 5.0, Representation.MILLISECONDS);
    private final NumberProperty maxDelay = new NumberProperty("Max Click Delay", 125.0, 0.0, 1000.0, 5.0, Representation.MILLISECONDS);
    private volatile long biteAt = -1L;
    private long reelAt = -1L;
    private long castAt = -1L;

    @EventHook
    public void onPacket(PacketReceivedEvent event) {
        if (!(event.getPacket() instanceof S29PacketSoundEffect) || mc.thePlayer == null) {
            return;
        }
        S29PacketSoundEffect sound = (S29PacketSoundEffect)event.getPacket();
        EntityFishHook hook = mc.thePlayer.fishEntity;
        if (hook == null || !"random.splash".equals(sound.getSoundName())) {
            return;
        }
        double dx = sound.getX() - hook.posX;
        double dz = sound.getZ() - hook.posZ;
        if (dx * dx + dz * dz < 2.25) {
            this.biteAt = System.currentTimeMillis();
        }
    }

    @EventHook
    public void onTick(ClientTickEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null || mc.playerController == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (this.biteAt > 0L) {
            this.biteAt = -1L;
            this.reelAt = now + this.delay();
        }
        if (this.reelAt > 0L && now >= this.reelAt) {
            this.reelAt = -1L;
            if (mc.thePlayer.fishEntity != null && this.holdingRod()) {
                this.use();
                if (this.recast.getValue().booleanValue()) {
                    this.castAt = now + 300L + this.delay();
                }
            }
        }
        if (this.castAt > 0L && now >= this.castAt) {
            this.castAt = -1L;
            if (mc.thePlayer.fishEntity == null && (this.holdingRod() || this.selectRod())) {
                this.use();
            }
        }
    }

    private void use() {
        ItemStack stack = mc.thePlayer.getHeldItem();
        if (stack != null) {
            // the rod's own right-click handler swings the arm, like a real click
            mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld, stack);
        }
    }

    private boolean holdingRod() {
        ItemStack held = mc.thePlayer.getHeldItem();
        return held != null && held.getItem() instanceof ItemFishingRod;
    }

    // Rod broke: switch to another one in the hotbar.
    private boolean selectRod() {
        if (!this.refillRods.getValue().booleanValue()) {
            return false;
        }
        for (int i = 0; i < 9; ++i) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack == null || !(stack.getItem() instanceof ItemFishingRod)) continue;
            mc.thePlayer.inventory.currentItem = i;
            mc.playerController.syncCurrentPlayItem();
            return true;
        }
        return false;
    }

    private long delay() {
        double min = (Double)this.minDelay.getValue();
        double max = Math.max(min, (Double)this.maxDelay.getValue());
        return (long)(min + ThreadLocalRandom.current().nextDouble() * (max - min));
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        this.biteAt = -1L;
        this.reelAt = -1L;
        this.castAt = -1L;
    }
}
