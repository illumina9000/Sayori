package ddlc.yuri.modules.impl.player;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.PacketSendEvent;
import ddlc.yuri.api.events.impl.player.MotionEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.client.TimerUtils;
import ddlc.yuri.utils.misc.IMinecraft;
import ddlc.yuri.utils.player.BlockUtils;
import ddlc.yuri.utils.player.InventoryUtils;
import ddlc.yuri.utils.player.MoveUtils;
import ddlc.yuri.utils.player.packet.PacketUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.block.Block;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAppleGold;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemEgg;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemFireball;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemGlassBottle;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemSnowball;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/**
 * Inventory manager. Each hotbar slot gets an item category ("Slot 1" = Sword, "Slot 2" = Soft
 * Block, ...); the best matching item is swapped into it. Junk is dropped as before, but anything a
 * slot asks for is never thrown away.
 */
@ModuleInfo(label="Manager", description="Automatically manages your inventory.", category=ModuleCategory.PLAYER)
public final class ManagerModule
extends Module {
    private final Property<Boolean> instant = new Property<Boolean>("Instant", false);
    private final Property<Boolean> invOnly = new Property<Boolean>("Inv Only", true);
    private final Property<Boolean> sendInvPackets = new Property<Boolean>("Send Inv Packets", true, () -> this.invOnly.getValue() == false);
    private final Property<Boolean> notMoving = new Property<Boolean>("Not Moving", false);
    private final NumberProperty startDelay = new NumberProperty("Start Delay", 120.0, 0.0, 500.0, 10.0);
    private final NumberProperty delay = new NumberProperty("Delay", 120.0, 0.0, 300.0, 10.0);
    private final ModeProperty<Category> slot1 = new ModeProperty<Category>("Slot 1", Category.SWORD);
    private final ModeProperty<Category> slot2 = new ModeProperty<Category>("Slot 2", Category.PICKAXE);
    private final ModeProperty<Category> slot3 = new ModeProperty<Category>("Slot 3", Category.AXE);
    private final ModeProperty<Category> slot4 = new ModeProperty<Category>("Slot 4", Category.SHOVEL);
    private final ModeProperty<Category> slot5 = new ModeProperty<Category>("Slot 5", Category.BOW);
    private final ModeProperty<Category> slot6 = new ModeProperty<Category>("Slot 6", Category.ANY_BLOCK);
    private final ModeProperty<Category> slot7 = new ModeProperty<Category>("Slot 7", Category.HEALING);
    private final ModeProperty<Category> slot8 = new ModeProperty<Category>("Slot 8", Category.POTION);
    private final ModeProperty<Category> slot9 = new ModeProperty<Category>("Slot 9", Category.CLUTCH);
    private final Property<Boolean> dropArchery = new Property<Boolean>("Drop Archery", false);
    private final Property<Boolean> moveArrows = new Property<Boolean>("Move Arrows", true, () -> this.dropArchery.getValue() == false);
    private final Property<Boolean> dropFood = new Property<Boolean>("Drop Food", false);
    private final Property<Boolean> dropShears = new Property<Boolean>("Drop Shears", true);
    private final String[] blacklist = new String[]{"tnt", "stick", "egg", "string", "cake", "mushroom", "flint", "compass", "dyePowder", "feather", "bucket", "chest", "snow", "fish", "enchant", "exp", "anvil", "torch", "seeds", "leather", "reeds", "skull", "record", "snowball", "piston"};
    private static final String[] SERVER_ITEMS = new String[]{"selector", "tracking compass", "(right click)", "tienda ", "perfil", "salir", "shop", "collectibles", "game", "profil", "lobby", "show all", "hub", "friends only", "cofre", "(click", "teleport", "play", "exit", "hide all", "jeux", "gadget", " (activ", "emote", "amis", "bountique", "choisir", "choose ", "recipe book", "click derecho", "todos", "teletransportador", "configuraci", "jugar de nuevo"};
    private static final List<Integer> BAD_POTION_IDS = new ArrayList<Integer>(Arrays.asList(Potion.moveSlowdown.getId(), Potion.weakness.getId(), Potion.poison.getId(), Potion.harm.getId()));
    private final TimerUtils timer = new TimerUtils();
    private final TimerUtils openTimer = new TimerUtils();
    public static boolean isInvOpen;

    @EventHook
    public void onMotionEvent(MotionEvent e) {
        this.setSuffix(this.instant.getValue() != false ? "Instant" : ((Double)this.delay.getValue()).intValue() + "ms");
        if (!(mc.currentScreen instanceof GuiInventory)) {
            this.openTimer.reset();
        }
        if (!e.isPre() || this.canContinue()) {
            return;
        }
        if (mc.thePlayer.isUsingItem() || mc.currentScreen != null && !(mc.currentScreen instanceof GuiChat) && !(mc.currentScreen instanceof GuiInventory) && !(mc.currentScreen instanceof GuiIngameMenu)) {
            return;
        }
        this.sortHotbar();
        this.dropItems();
        this.moveArrows();
    }

    @EventHook
    public void onPacketSendEvent(PacketSendEvent e) {
        if (isInvOpen) {
            Packet<?> packet = e.getPacket();
            if (packet instanceof C16PacketClientStatus && ((C16PacketClientStatus)packet).getStatus() == C16PacketClientStatus.EnumState.OPEN_INVENTORY_ACHIEVEMENT || packet instanceof C0DPacketCloseWindow) {
                e.setCancelled(true);
            } else if (packet instanceof C02PacketUseEntity) {
                this.fakeClose();
            }
        }
    }

    private Category categoryOf(int hotbar) {
        ModeProperty<Category>[] slots = this.slotProperties();
        return (Category)((Object)slots[hotbar].getValue());
    }

    @SuppressWarnings("unchecked")
    private ModeProperty<Category>[] slotProperties() {
        return new ModeProperty[]{this.slot1, this.slot2, this.slot3, this.slot4, this.slot5, this.slot6, this.slot7, this.slot8, this.slot9};
    }

    private boolean isAssigned(Category category) {
        for (int hotbar = 0; hotbar < 9; ++hotbar) {
            if (this.categoryOf(hotbar) != category) continue;
            return true;
        }
        return false;
    }

    private void sortHotbar() {
        for (int hotbar = 0; hotbar < 9; ++hotbar) {
            if (!this.isReady()) {
                return;
            }
            Category category = this.categoryOf(hotbar);
            if (category == Category.NONE) continue;
            int target = 36 + hotbar;
            int best = this.findBest(category, hotbar);
            if (best < 0 || best == target) continue;
            ItemStack current = mc.thePlayer.inventoryContainer.getSlot(target).getStack();
            ItemStack candidate = mc.thePlayer.inventoryContainer.getSlot(best).getStack();
            // keep what's there if it already fits and is at least as good
            if (category.matches(current) && category.score(current) >= category.score(candidate)) continue;
            this.swap(best, hotbar);
            if (!this.instant.getValue().booleanValue()) {
                return;
            }
        }
    }

    /**
     * Best container slot (9-44) for the category. Hotbar slots that already hold what their own
     * category asks for are off limits, so two slots never fight over the same item.
     */
    private int findBest(Category category, int forHotbar) {
        int bestSlot = -1;
        double bestScore = Double.NEGATIVE_INFINITY;
        for (int i = 9; i < 45; ++i) {
            ItemStack stack = mc.thePlayer.inventoryContainer.getSlot(i).getStack();
            if (!category.matches(stack) || ManagerModule.isServerItem(stack)) continue;
            if (i >= 36 && i - 36 != forHotbar) {
                Category owner = this.categoryOf(i - 36);
                if (owner != Category.NONE && owner.matches(stack)) continue;
            }
            double score = category.score(stack);
            if (!(score > bestScore)) continue;
            bestScore = score;
            bestSlot = i;
        }
        return bestSlot;
    }

    /** Would some slot's category pick this stack? Tool-like categories only keep the single best one. */
    private boolean isWanted(ItemStack stack) {
        for (int hotbar = 0; hotbar < 9; ++hotbar) {
            Category category = this.categoryOf(hotbar);
            if (category == Category.NONE || !category.matches(stack)) continue;
            if (!category.keepsOnlyBest) {
                return true;
            }
            double score = category.score(stack);
            boolean better = false;
            for (int i = 9; i < 45; ++i) {
                ItemStack other = mc.thePlayer.inventoryContainer.getSlot(i).getStack();
                if (other == null || other == stack || !category.matches(other) || !(category.score(other) > score)) continue;
                better = true;
                break;
            }
            if (!better) {
                return true;
            }
        }
        return false;
    }

    private boolean isReady() {
        return this.instant.getValue() != false || this.timer.hasTimeElapsed((Double)this.delay.getValue()) && this.openTimer.hasTimeElapsed((Double)this.startDelay.getValue());
    }

    public static float getDamageScore(ItemStack stack) {
        if (stack == null || stack.getItem() == null) {
            return 0.0f;
        }
        float damage = 0.0f;
        Item item = stack.getItem();
        if (item instanceof ItemSword) {
            damage += ((ItemSword)item).getDamageVsEntity();
        } else if (item instanceof ItemTool) {
            damage += (float)item.getMaxDamage();
        }
        return damage + (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack) * 1.25f + (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, stack) * 0.1f;
    }

    public static float getProtScore(ItemStack stack) {
        float prot = 0.0f;
        if (stack.getItem() instanceof ItemArmor) {
            ItemArmor armor = (ItemArmor)stack.getItem();
            prot += (float)armor.damageReduceAmount + (float)((100 - armor.damageReduceAmount) * EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, stack)) * 0.0075f;
            prot += (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.blastProtection.effectId, stack) / 100.0f;
            prot += (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.fireProtection.effectId, stack) / 100.0f;
            prot += (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.thorns.effectId, stack) / 100.0f;
            prot += (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) / 25.0f;
            prot += (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.featherFalling.effectId, stack) / 100.0f;
        }
        return prot;
    }

    static float getToolScore(ItemStack stack) {
        float score = 0.0f;
        Item item = stack.getItem();
        if (item instanceof ItemTool) {
            ItemTool tool = (ItemTool)item;
            String name = item.getUnlocalizedName().toLowerCase();
            if (item instanceof ItemPickaxe) {
                score = tool.getStrVsBlock(stack, Blocks.stone) - (float)(name.contains("gold") ? 5 : 0);
            } else if (item instanceof ItemSpade) {
                score = tool.getStrVsBlock(stack, Blocks.dirt) - (float)(name.contains("gold") ? 5 : 0);
            } else {
                if (!(item instanceof ItemAxe)) {
                    return 1.0f;
                }
                score = tool.getStrVsBlock(stack, Blocks.log) - (float)(name.contains("gold") ? 5 : 0);
            }
            score += (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.efficiency.effectId, stack) * 0.0075f;
            score += (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) / 100.0f;
        }
        return score;
    }

    static float getBowScore(ItemStack stack) {
        float score = 1.0f;
        score += (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.power.effectId, stack);
        score += (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.flame.effectId, stack) * 0.5f;
        score += (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) * 0.1f;
        return score;
    }

    static boolean isServerItem(ItemStack stack) {
        String name = stack.getDisplayName().toLowerCase();
        return Arrays.stream(SERVER_ITEMS).anyMatch(name::contains);
    }

    static boolean isBadPotion(ItemStack stack) {
        if (stack != null && stack.getItem() instanceof ItemPotion) {
            List<PotionEffect> effects = ((ItemPotion)stack.getItem()).getEffects(stack);
            if (effects == null) {
                return true;
            }
            for (PotionEffect effect : effects) {
                if (!BAD_POTION_IDS.contains(effect.getPotionID())) continue;
                return true;
            }
        }
        return false;
    }

    static boolean isGoodPotion(ItemStack stack) {
        return stack != null && stack.getItem() instanceof ItemPotion && !ManagerModule.isBadPotion(stack);
    }

    /** Hardness under 1 (wool, glass, ladders...) counts as soft, anything harder (clay, wood, end stone, obsidian) as hard. */
    static float blockHardness(ItemStack stack) {
        Block block = ((ItemBlock)stack.getItem()).getBlock();
        return block.getBlockHardness(mc.theWorld, null);
    }

    static boolean isPlaceableBlock(ItemStack stack) {
        return stack.getItem() instanceof ItemBlock && BlockUtils.isValidBlock(((ItemBlock)stack.getItem()).getBlock(), true);
    }

    private void dropItems() {
        if (!this.isReady()) {
            return;
        }
        for (int i = 9; i < 45; ++i) {
            if (this.canContinue()) {
                return;
            }
            ItemStack is = mc.thePlayer.inventoryContainer.getSlot(i).getStack();
            if (is == null || !this.isBadItem(is, i, false)) continue;
            InventoryUtils.drop(i);
            this.timer.reset();
            if (!this.instant.getValue().booleanValue()) break;
        }
    }

    public boolean isBadItem(ItemStack stack, int slot, boolean stealing) {
        Item item = stack.getItem();
        String ulName = item.getUnlocalizedName();
        if (ManagerModule.isServerItem(stack)) {
            return stealing;
        }
        // anything a hotbar slot asks for stays, even if it would otherwise count as junk (TNT, shears...)
        if (this.isWanted(stack)) {
            return false;
        }
        if (item instanceof ItemBlock) {
            return !BlockUtils.isValidBlock(((ItemBlock)item).getBlock(), true);
        }
        if (ManagerModule.isGoodPotion(stack) || item == Items.water_bucket || item == Item.getItemFromBlock(Blocks.web)) {
            return false;
        }
        if (item == Items.snowball || item == Items.egg || item == Items.fishing_rod) {
            return false;
        }
        if (item instanceof ItemArmor) {
            for (int type = 1; type < 5; ++type) {
                ItemStack worn = mc.thePlayer.inventoryContainer.getSlot(type + 4).getStack();
                if (worn != null && this.isBestArmor(worn, type) || !this.isBestArmor(stack, type)) continue;
                return false;
            }
            return true;
        }
        if (item == Items.wheat || item == Items.spawn_egg) {
            return true;
        }
        if (item instanceof ItemFood && this.dropFood.getValue().booleanValue() && !(item instanceof ItemAppleGold)) {
            return true;
        }
        if (item instanceof ItemPotion && ManagerModule.isBadPotion(stack)) {
            return true;
        }
        if (item instanceof ItemSword || item instanceof ItemTool || item instanceof ItemHoe) {
            return true;
        }
        if (this.dropArchery.getValue().booleanValue() && !this.isAssigned(Category.BOW) && (item instanceof ItemBow || item == Items.arrow)) {
            return true;
        }
        if (this.dropShears.getValue().booleanValue() && ulName.contains("shears")) {
            return true;
        }
        if (item instanceof ItemGlassBottle) {
            return true;
        }
        return Arrays.stream(this.blacklist).anyMatch(ulName::contains);
    }

    private boolean isBestArmor(ItemStack stack, int type) {
        String typeStr = type == 1 ? "helmet" : (type == 2 ? "chestplate" : (type == 3 ? "leggings" : "boots"));
        if (!stack.getUnlocalizedName().contains(typeStr)) {
            return false;
        }
        float prot = ManagerModule.getProtScore(stack);
        for (int i = 5; i < 45; ++i) {
            ItemStack is;
            Slot slot = mc.thePlayer.inventoryContainer.getSlot(i);
            if (!slot.getHasStack() || !(is = slot.getStack()).getUnlocalizedName().contains(typeStr) || !(ManagerModule.getProtScore(is) > prot)) continue;
            return false;
        }
        return true;
    }

    private void moveArrows() {
        if (this.dropArchery.getValue().booleanValue() || !this.moveArrows.getValue().booleanValue() || !this.isReady()) {
            return;
        }
        block0: for (int i = 36; i < 45; ++i) {
            ItemStack is = mc.thePlayer.inventoryContainer.getSlot(i).getStack();
            if (is == null || is.getItem() != Items.arrow) continue;
            for (int j = 9; j < 36; ++j) {
                if (mc.thePlayer.inventoryContainer.getSlot(j).getStack() != null) continue;
                this.fakeOpen();
                InventoryUtils.click(i, 0, true);
                this.fakeClose();
                this.timer.reset();
                if (this.instant.getValue().booleanValue()) continue block0;
                return;
            }
        }
    }

    private void fakeOpen() {
        if (!isInvOpen) {
            this.timer.reset();
            if (!this.invOnly.getValue().booleanValue() && this.sendInvPackets.getValue().booleanValue()) {
                PacketUtils.sendSilentPacket(new C16PacketClientStatus(C16PacketClientStatus.EnumState.OPEN_INVENTORY_ACHIEVEMENT));
            }
            isInvOpen = true;
        }
    }

    private void fakeClose() {
        if (isInvOpen) {
            if (!this.invOnly.getValue().booleanValue() && this.sendInvPackets.getValue().booleanValue()) {
                PacketUtils.sendSilentPacket(new C0DPacketCloseWindow(mc.thePlayer.inventoryContainer.windowId));
            }
            isInvOpen = false;
        }
    }

    private void swap(int slot, int hotbar) {
        this.fakeOpen();
        InventoryUtils.swap(slot, hotbar);
        this.fakeClose();
        this.timer.reset();
    }

    private boolean canContinue() {
        return this.invOnly.getValue() != false && !(mc.currentScreen instanceof GuiInventory) || this.notMoving.getValue() != false && MoveUtils.isMoving();
    }

    public static enum Category {
        NONE("None", false, s -> false, s -> 0.0),
        SWORD("Sword", true, s -> s.getItem() instanceof ItemSword, s -> ManagerModule.getDamageScore(s)),
        BOW("Bow", true, s -> s.getItem() instanceof ItemBow, s -> ManagerModule.getBowScore(s)),
        PICKAXE("Pickaxe", true, s -> s.getItem() instanceof ItemPickaxe, s -> ManagerModule.getToolScore(s)),
        AXE("Axe", true, s -> s.getItem() instanceof ItemAxe, s -> ManagerModule.getToolScore(s)),
        SHOVEL("Shovel", true, s -> s.getItem() instanceof ItemSpade, s -> ManagerModule.getToolScore(s)),
        SHEARS("Shears", true, s -> s.getItem() instanceof ItemShears, s -> s.getMaxDamage() - s.getItemDamage()),
        ANY_BLOCK("Any Block", false, ManagerModule::isPlaceableBlock, s -> s.stackSize),
        SOFT_BLOCK("Soft Block", false, s -> ManagerModule.isPlaceableBlock(s) && ManagerModule.blockHardness(s) < 1.0f, s -> s.stackSize),
        HARD_BLOCK("Hard Block", false, s -> ManagerModule.isPlaceableBlock(s) && ManagerModule.blockHardness(s) >= 1.0f, s -> s.stackSize),
        HEALING("Healing", false, s -> s.getItem() instanceof ItemAppleGold, s -> s.stackSize + (s.getMetadata() > 0 ? 100 : 0)),
        FOOD("Food", false, s -> s.getItem() instanceof ItemFood && !(s.getItem() instanceof ItemAppleGold), s -> ((ItemFood)s.getItem()).getHealAmount(s) * s.stackSize),
        POTION("Potion", false, ManagerModule::isGoodPotion, s -> s.stackSize),
        PEARL("Ender Pearl", false, s -> s.getItem() instanceof ItemEnderPearl, s -> s.stackSize),
        PROJECTILE("Snowball / Egg", false, s -> s.getItem() instanceof ItemSnowball || s.getItem() instanceof ItemEgg, s -> s.stackSize),
        ROD("Fishing Rod", true, s -> s.getItem() instanceof ItemFishingRod, s -> s.getMaxDamage() - s.getItemDamage()),
        CLUTCH("Clutch (Water / Web)", false, s -> s.getItem() == Items.water_bucket || s.getItem() == Item.getItemFromBlock(Blocks.web), s -> s.getItem() == Items.water_bucket ? 1000.0 : (double)s.stackSize),
        FIREBALL("Fireball", false, s -> s.getItem() instanceof ItemFireball, s -> s.stackSize),
        TNT("TNT", false, s -> s.getItem() == Item.getItemFromBlock(Blocks.tnt), s -> s.stackSize);

        private final String name;
        final boolean keepsOnlyBest;
        private final Predicate<ItemStack> matcher;
        private final ToDoubleFunction<ItemStack> scorer;

        private Category(String name, boolean keepsOnlyBest, Predicate<ItemStack> matcher, ToDoubleFunction<ItemStack> scorer) {
            this.name = name;
            this.keepsOnlyBest = keepsOnlyBest;
            this.matcher = matcher;
            this.scorer = scorer;
        }

        boolean matches(ItemStack stack) {
            return stack != null && stack.getItem() != null && this.matcher.test(stack);
        }

        double score(ItemStack stack) {
            return stack == null ? Double.NEGATIVE_INFINITY : this.scorer.applyAsDouble(stack);
        }

        public String toString() {
            return this.name;
        }
    }
}
