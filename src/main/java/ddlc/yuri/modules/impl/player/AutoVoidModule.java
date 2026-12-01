package ddlc.yuri.modules.impl.player;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.MultiModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.modules.impl.ghost.ClutchModule;
import ddlc.yuri.utils.client.LoggingUtils;
import ddlc.yuri.utils.player.InventoryUtils;
import ddlc.yuri.utils.player.packet.PacketUtils;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.util.AxisAlignedBB;

/**
 * Once a fall is lost (nothing under you or your drift all the way down, and you are Fall Distance below where
 * you last stood, i.e. Clutch and Anti Void had their chance), drops every resource stack so it goes into the
 * void with you instead of to whoever knocked you off. Tries Attempts times, Retry Delay ticks apart, in case
 * the server resynced a stack back.
 */
@ModuleInfo(label="Auto Void", description="Throws your resources into the void when a fall can't be saved", category=ModuleCategory.PLAYER)
public final class AutoVoidModule
extends Module {
    private final MultiModeProperty<Resource> resources = new MultiModeProperty<Resource>("Resources", Resource.IRON, Resource.GOLD, Resource.DIAMOND, Resource.EMERALD);
    private final NumberProperty fallDistance = new NumberProperty("Fall Distance", 6.0, 2.0, 20.0, 1.0);
    private final NumberProperty attempts = new NumberProperty("Attempts", 2.0, 1.0, 5.0, 1.0);
    private final NumberProperty retryDelay = new NumberProperty("Retry Delay", 3.0, 1.0, 20.0, 1.0);
    private final Property<Boolean> spoofOpen = new Property<Boolean>("Spoof Inventory Open", true);
    private final Property<Boolean> chatMessage = new Property<Boolean>("Chat Message", true);
    private EntityPlayerSP lastPlayer;
    private double lastGroundY;
    private int attemptsDone;
    private int ticksSinceAttempt;

    @Override
    public void onEnable() {
        this.reset();
        super.onEnable();
    }

    private void reset() {
        this.lastPlayer = mc.thePlayer;
        this.lastGroundY = mc.thePlayer != null ? mc.thePlayer.posY : 0.0;
        this.attemptsDone = 0;
        this.ticksSinceAttempt = 0;
    }

    // after Clutch (1): it gets this tick's chance to place first
    @EventHook(value=3)
    public void onPreUpdate(PreUpdateEvent event) {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || mc.theWorld == null) {
            return;
        }
        if (player != this.lastPlayer || player.onGround || player.isInWater() || player.isInLava() || player.isOnLadder() || player.isRiding()) {
            this.reset();
            return;
        }
        ++this.ticksSinceAttempt;
        if (this.attemptsDone >= this.attempts.getValue().intValue() || player.ticksExisted <= 50 || player.capabilities.isFlying || player.capabilities.allowFlying || player.getHealth() <= 0.0f) {
            return;
        }
        if (this.attemptsDone > 0 && this.ticksSinceAttempt < this.retryDelay.getValue().intValue()) {
            return;
        }
        if (this.attemptsDone == 0 && !this.fallIsLost(player)) {
            return;
        }
        Map<Resource, Integer> dropped = this.dropResources(player);
        ++this.attemptsDone;
        this.ticksSinceAttempt = 0;
        if (dropped.isEmpty()) {
            // nothing left (or nothing to begin with): no point retrying
            this.attemptsDone = this.attempts.getValue().intValue();
            return;
        }
        if (this.chatMessage.getValue().booleanValue()) {
            LoggingUtils.sendChatMessage("Auto Void: threw " + AutoVoidModule.describe(dropped) + " into the void" + (this.attemptsDone > 1 ? " (attempt " + this.attemptsDone + ")." : "."));
        }
    }

    private boolean fallIsLost(EntityPlayerSP player) {
        if (player.motionY >= 0.0) {
            return false;
        }
        double needed = this.fallDistance.getValue();
        // Anti Void rescues at its Distance; only give up once it had its chance too
        AntiVoidModule antiVoid = Yuri.INSTANCE.getModuleManager().getModule(AntiVoidModule.class);
        if (antiVoid != null && antiVoid.isEnabled()) {
            needed = Math.max(needed, antiVoid.dist.getValue() + 1.0);
        }
        ClutchModule clutch = Yuri.INSTANCE.getModuleManager().getModule(ClutchModule.class);
        if (clutch != null && clutch.isClutching() && this.lastGroundY - player.posY < needed + 2.0) {
            return false;
        }
        if (this.lastGroundY - player.posY < needed) {
            return false;
        }
        // nothing below the hitbox or where the current drift carries it, all the way down
        AxisAlignedBB box = player.getEntityBoundingBox();
        AxisAlignedBB drift = box.union(box.offset(player.motionX * 10.0, 0.0, player.motionZ * 10.0));
        AxisAlignedBB column = new AxisAlignedBB(drift.minX, 0.0, drift.minZ, drift.maxX, box.minY, drift.maxZ);
        return mc.theWorld.getCollidingBoundingBoxes(player, column).isEmpty();
    }

    private Map<Resource, Integer> dropResources(EntityPlayerSP player) {
        Map<Resource, Integer> dropped = new EnumMap<Resource, Integer>(Resource.class);
        if (mc.currentScreen instanceof GuiContainer && !(mc.currentScreen instanceof GuiInventory)) {
            // clicks on the player inventory are ignored while another window is open
            player.closeScreen();
        }
        boolean spoof = this.spoofOpen.getValue() != false && !(mc.currentScreen instanceof GuiInventory);
        for (int slot = 9; slot < 45; ++slot) {
            ItemStack stack = player.inventoryContainer.getSlot(slot).getStack();
            Resource resource = stack == null ? null : Resource.of(stack.getItem());
            if (resource == null || !this.resources.isSelected(resource)) continue;
            if (spoof && dropped.isEmpty()) {
                PacketUtils.sendSilentPacket(new C16PacketClientStatus(C16PacketClientStatus.EnumState.OPEN_INVENTORY_ACHIEVEMENT));
            }
            dropped.merge(resource, stack.stackSize, Integer::sum);
            InventoryUtils.drop(slot);
        }
        if (spoof && !dropped.isEmpty()) {
            PacketUtils.sendSilentPacket(new C0DPacketCloseWindow(player.inventoryContainer.windowId));
        }
        return dropped;
    }

    private static String describe(Map<Resource, Integer> counts) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Resource, Integer> e : counts.entrySet()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(e.getValue()).append(' ').append(e.getKey().toString().toLowerCase());
        }
        return sb.toString();
    }

    public static enum Resource {
        IRON("Iron", Items.iron_ingot),
        GOLD("Gold", Items.gold_ingot),
        DIAMOND("Diamond", Items.diamond),
        EMERALD("Emerald", Items.emerald);

        private final String name;
        private final Item item;

        private Resource(String name, Item item) {
            this.name = name;
            this.item = item;
        }

        static Resource of(Item item) {
            for (Resource r : Resource.values()) {
                if (r.item != item) continue;
                return r;
            }
            return null;
        }

        public String toString() {
            return this.name;
        }
    }
}
