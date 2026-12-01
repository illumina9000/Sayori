package ddlc.yuri.modules.impl.player;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.api.properties.impl.Representation;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import java.util.LinkedList;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;

/** Toggle it (usually on a key) to swap every worn piece between two armor sets. */
@ModuleInfo(label="Armor Switch", description="Switches between two armor sets", category=ModuleCategory.PLAYER)
public final class ArmorSwitchModule
extends Module {
    private final ModeProperty<Material> set1 = new ModeProperty<Material>("Set 1", Material.DIAMOND);
    private final ModeProperty<Material> set2 = new ModeProperty<Material>("Set 2", Material.GOLD);
    private final NumberProperty delay = new NumberProperty("Delay", 100.0, 0.0, 500.0, 10.0, Representation.MILLISECONDS);
    private final Property<Boolean> inventoryOnly = new Property<Boolean>("Inventory Only", false);
    private final LinkedList<int[]> clicks = new LinkedList<int[]>();
    private long nextClick;
    private boolean planned;

    @EventHook
    public void onTick(ClientTickEvent event) {
        this.setSuffix(this.set1.getValue() + " / " + this.set2.getValue());
        if (mc.thePlayer == null || mc.playerController == null) {
            return;
        }
        // only the player's own inventory window can be clicked like this
        if (mc.currentScreen != null && !(mc.currentScreen instanceof GuiInventory) || this.inventoryOnly.getValue() != false && !(mc.currentScreen instanceof GuiInventory)) {
            return;
        }
        if (!this.planned) {
            this.plan();
            this.planned = true;
            if (this.clicks.isEmpty()) {
                Yuri.INSTANCE.getNotificationHandler().pop(this.getLabel(), "Nothing to switch to");
                this.setEnabled(false);
                return;
            }
        }
        long now = System.currentTimeMillis();
        if (now < this.nextClick) {
            return;
        }
        int[] click = this.clicks.poll();
        if (click == null) {
            this.setEnabled(false);
            return;
        }
        mc.playerController.windowClick(mc.thePlayer.inventoryContainer.windowId, click[0], 0, click[1], mc.thePlayer);
        this.nextClick = now + ((Double)this.delay.getValue()).longValue();
    }

    private void plan() {
        this.clicks.clear();
        Material first = (Material)((Object)this.set1.getValue());
        Material second = (Material)((Object)this.set2.getValue());
        int wornFirst = 0;
        int wornSecond = 0;
        for (int type = 0; type < 4; ++type) {
            Material worn = Material.of(mc.thePlayer.inventoryContainer.getSlot(5 + type).getStack());
            if (worn == first) {
                ++wornFirst;
                continue;
            }
            if (worn != second) continue;
            ++wornSecond;
        }
        Material target = wornFirst >= wornSecond && wornFirst > 0 ? second : first;
        for (int type = 0; type < 4; ++type) {
            int armorSlot = 5 + type;
            int from = this.findPiece(target, type);
            if (from < 0) continue;
            ItemStack worn = mc.thePlayer.inventoryContainer.getSlot(armorSlot).getStack();
            if (worn == null) {
                this.clicks.add(new int[]{from, 1});
                continue;
            }
            // pick up new piece, drop it on the armor slot (swaps), put the old piece where the new one was
            this.clicks.add(new int[]{from, 0});
            this.clicks.add(new int[]{armorSlot, 0});
            this.clicks.add(new int[]{from, 0});
        }
    }

    private int findPiece(Material material, int armorType) {
        for (int slot = 9; slot < 45; ++slot) {
            ItemStack stack = mc.thePlayer.inventoryContainer.getSlot(slot).getStack();
            if (stack == null || !(stack.getItem() instanceof ItemArmor) || ((ItemArmor)stack.getItem()).armorType != armorType || Material.of(stack) != material) continue;
            return slot;
        }
        return -1;
    }

    @Override
    public void onEnable() {
        this.clicks.clear();
        this.planned = false;
        this.nextClick = 0L;
    }

    @Override
    public void onDisable() {
        this.clicks.clear();
    }

    public static enum Material {
        LEATHER("Leather", ItemArmor.ArmorMaterial.LEATHER),
        CHAIN("Chain", ItemArmor.ArmorMaterial.CHAIN),
        IRON("Iron", ItemArmor.ArmorMaterial.IRON),
        GOLD("Gold", ItemArmor.ArmorMaterial.GOLD),
        DIAMOND("Diamond", ItemArmor.ArmorMaterial.DIAMOND);

        private final String name;
        private final ItemArmor.ArmorMaterial material;

        private Material(String name, ItemArmor.ArmorMaterial material) {
            this.name = name;
            this.material = material;
        }

        static Material of(ItemStack stack) {
            if (stack == null || !(stack.getItem() instanceof ItemArmor)) {
                return null;
            }
            ItemArmor.ArmorMaterial armorMaterial = ((ItemArmor)stack.getItem()).getArmorMaterial();
            for (Material material : Material.values()) {
                if (material.material != armorMaterial) continue;
                return material;
            }
            return null;
        }

        public String toString() {
            return this.name;
        }
    }
}
