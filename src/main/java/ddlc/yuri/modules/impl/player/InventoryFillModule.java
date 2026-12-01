package ddlc.yuri.modules.impl.player;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import org.lwjgl.input.Keyboard;

/**
 * Shift-clicks items between your inventory and an open container (chest, ender chest...) at a
 * steady rate, so filling or emptying a chest is one keypress instead of dozens of clicks.
 */
@ModuleInfo(label="Inventory Fill", description="Quickly moves items between your inventory and an open chest", category=ModuleCategory.PLAYER)
public final class InventoryFillModule
extends Module {
    private final ModeProperty<Direction> direction = new ModeProperty<Direction>("Direction", Direction.INTO_CONTAINER);
    private final NumberProperty cps = new NumberProperty("CPS", 15.0, 1.0, 30.0, 1.0);
    private final Property<Boolean> requireShift = new Property<Boolean>("Hold Shift", true);
    private final Property<Boolean> onlyMatching = new Property<Boolean>("Only Matching Items", false);
    private final Property<Boolean> skipHotbar = new Property<Boolean>("Skip Hotbar", true, () -> this.direction.getValue() == Direction.INTO_CONTAINER);
    private long nextClick;
    private final Set<Integer> stuck = new HashSet<Integer>();
    private Container lastContainer;
    private Slot lastSlot;
    private int lastCount;

    @EventHook
    public void onTick(ClientTickEvent event) {
        this.setSuffix(((Double)this.cps.getValue()).intValue() + " CPS");
        this.work();
    }

    // clicking from the render loop lets rates above 20 CPS work
    @EventHook
    public void onRender(Render2DEvent event) {
        this.work();
    }

    private void work() {
        if (mc.thePlayer == null || !(mc.currentScreen instanceof GuiContainer) || mc.currentScreen instanceof GuiInventory) {
            return;
        }
        if (this.requireShift.getValue().booleanValue() && !Keyboard.isKeyDown(42) && !Keyboard.isKeyDown(54)) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < this.nextClick) {
            return;
        }
        Container container = mc.thePlayer.openContainer;
        boolean intoContainer = this.direction.getValue() == Direction.INTO_CONTAINER;
        Set<Item> destinationItems = new HashSet<Item>();
        if (this.onlyMatching.getValue().booleanValue()) {
            for (Slot slot : container.inventorySlots) {
                if (slot.getStack() == null || slot.inventory instanceof InventoryPlayer == intoContainer) continue;
                destinationItems.add(slot.getStack().getItem());
            }
        }
        if (container != this.lastContainer) {
            this.lastContainer = container;
            this.stuck.clear();
        }
        // a slot whose stack didn't change after our click can't move (destination full)
        if (this.lastSlot != null && this.lastSlot.getHasStack() && this.lastSlot.getStack().stackSize == this.lastCount) {
            this.stuck.add(this.lastSlot.slotNumber);
        }
        this.lastSlot = null;
        for (Slot slot : container.inventorySlots) {
            boolean playerSlot = slot.inventory instanceof InventoryPlayer;
            if (!slot.getHasStack() || playerSlot != intoContainer || this.stuck.contains(slot.slotNumber)) continue;
            if (intoContainer && this.skipHotbar.getValue().booleanValue() && slot.slotNumber >= container.inventorySlots.size() - 9) continue;
            if (this.onlyMatching.getValue().booleanValue() && !destinationItems.contains(slot.getStack().getItem())) continue;
            this.lastSlot = slot;
            this.lastCount = slot.getStack().stackSize;
            mc.playerController.windowClick(container.windowId, slot.slotNumber, 0, 1, mc.thePlayer);
            this.nextClick = now + (long)(1000.0 / (Double)this.cps.getValue());
            return;
        }
    }

    public static enum Direction {
        INTO_CONTAINER("Into Chest"),
        INTO_INVENTORY("Into Inventory");

        private final String name;

        private Direction(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}
