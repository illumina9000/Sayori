package ddlc.yuri.modules.impl.player;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.api.properties.impl.Representation;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.player.InventoryUtils;
import java.util.function.Predicate;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.init.Items;
import net.minecraft.item.ItemAppleGold;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemEgg;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemFireball;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemSnowball;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

/**
 * Sorts the hotbar into a layout typed as nine comma separated names, e.g.
 * "sword, blocks, pickaxe, axe, gapple, bow, pearl, potion, none".
 */
@ModuleInfo(label="Auto Hotbar", description="Rearranges your hotbar into a saved layout", category=ModuleCategory.PLAYER)
public final class AutoHotbarModule
extends Module {
    private final ModeProperty<Activation> activation = new ModeProperty<Activation>("Activation", Activation.ON_KEY);
    private final NumberProperty delay = new NumberProperty("Delay", 110.0, 0.0, 500.0, 10.0, Representation.MILLISECONDS);
    private final Property<String> layout = new Property<String>("Hotbar", "sword, blocks, pickaxe, axe, gapple, bow, pearl, potion, none");
    private long nextClick;

    @EventHook
    public void onTick(ClientTickEvent event) {
        String[] slots = this.layout.getValue().split(",");
        this.setSuffix(((Activation)((Object)this.activation.getValue())).toString());
        if (mc.thePlayer == null || mc.playerController == null) {
            return;
        }
        boolean inventoryOpen = mc.currentScreen instanceof GuiInventory;
        if (this.activation.getValue() == Activation.ON_INVENTORY ? !inventoryOpen : mc.currentScreen != null && !inventoryOpen) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < this.nextClick) {
            return;
        }
        for (int hotbar = 0; hotbar < 9 && hotbar < slots.length; ++hotbar) {
            int from;
            Kind kind = Kind.parse(slots[hotbar]);
            if (kind == null || kind.test(mc.thePlayer.inventory.getStackInSlot(hotbar)) || (from = this.findSource(kind, slots)) < 0) continue;
            InventoryUtils.swap(from < 9 ? 36 + from : from, hotbar);
            this.nextClick = now + ((Double)this.delay.getValue()).longValue();
            return;
        }
        // layout satisfied
        if (this.activation.getValue() == Activation.ON_KEY) {
            this.setEnabled(false);
        }
    }

    // Inventory slot (9-35) or another hotbar slot (0-8) holding a matching item that isn't already placed.
    private int findSource(Kind kind, String[] slots) {
        for (int i = 9; i < 36; ++i) {
            if (!kind.test(mc.thePlayer.inventory.getStackInSlot(i))) continue;
            return i;
        }
        for (int i = 0; i < 9; ++i) {
            Kind wanted = i < slots.length ? Kind.parse(slots[i]) : null;
            if (wanted != null && wanted.test(mc.thePlayer.inventory.getStackInSlot(i)) || !kind.test(mc.thePlayer.inventory.getStackInSlot(i))) continue;
            return i;
        }
        return -1;
    }

    @Override
    public void onEnable() {
        this.nextClick = 0L;
    }

    public static enum Activation {
        ON_KEY("On Key"),
        ON_INVENTORY("On Inventory Open");

        private final String name;

        private Activation(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    private static enum Kind {
        SWORD(s -> s.getItem() instanceof ItemSword),
        AXE(s -> s.getItem() instanceof ItemAxe),
        PICKAXE(s -> s.getItem() instanceof ItemPickaxe),
        SHOVEL(s -> s.getItem() instanceof ItemSpade),
        BOW(s -> s.getItem() instanceof ItemBow),
        BLOCKS(s -> s.getItem() instanceof ItemBlock),
        GAPPLE(s -> s.getItem() instanceof ItemAppleGold),
        FOOD(s -> s.getItem() instanceof ItemFood && !(s.getItem() instanceof ItemAppleGold)),
        PEARL(s -> s.getItem() instanceof ItemEnderPearl),
        POTION(s -> s.getItem() instanceof ItemPotion),
        ROD(s -> s.getItem() instanceof ItemFishingRod),
        BUCKET(s -> s.getItem() instanceof ItemBucket),
        PROJECTILE(s -> s.getItem() instanceof ItemSnowball || s.getItem() instanceof ItemEgg),
        FIREBALL(s -> s.getItem() instanceof ItemFireball),
        TNT(s -> s.getItem() == net.minecraft.item.Item.getItemFromBlock(net.minecraft.init.Blocks.tnt)),
        ARROW(s -> s.getItem() == Items.arrow);

        private final Predicate<ItemStack> matcher;

        private Kind(Predicate<ItemStack> matcher) {
            this.matcher = matcher;
        }

        boolean test(ItemStack stack) {
            return stack != null && this.matcher.test(stack);
        }

        static Kind parse(String raw) {
            String name = raw.trim().toUpperCase().replace(' ', '_');
            if (name.endsWith("S") && !name.equals("BLOCKS")) {
                name = name.substring(0, name.length() - 1);
            }
            if (name.equals("BLOCK")) {
                name = "BLOCKS";
            }
            if (name.equals("GOLDEN_APPLE") || name.equals("GAP")) {
                name = "GAPPLE";
            }
            try {
                return Kind.valueOf(name);
            }
            catch (IllegalArgumentException e) {
                return null;
            }
        }
    }
}
