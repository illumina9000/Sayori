package ddlc.yuri.utils.bedwars;

import ddlc.yuri.utils.misc.IMinecraft;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

/**
 * Per-player gear memory for the current game. The server only sends a player's held item and
 * armor, so "other items" are what we have seen them hold plus what their actions give away
 * (fireballs carry the shooter id, golems/TNT/throwables spawn next to the thrower, eating).
 */
public final class GearTracker
implements IMinecraft {
    private static final int USE_TICKS = 30;
    private final Map<String, Gear> gear = new HashMap<String, Gear>();

    public void reset() {
        this.gear.clear();
    }

    public Gear get(String name) {
        return name == null ? null : this.gear.get(name.toLowerCase());
    }

    public Collection<Gear> all() {
        return this.gear.values();
    }

    private Gear gearOf(EntityPlayer player) {
        return this.gear.computeIfAbsent(player.getName().toLowerCase(), key -> new Gear(player.getName()));
    }

    public void tick() {
        if (mc.theWorld == null) {
            return;
        }
        long now = System.currentTimeMillis();
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            if (player == mc.thePlayer) continue;
            Gear gear = this.gearOf(player);
            ItemStack held = player.getHeldItem();
            if (held != null && held.getItem() instanceof ItemSword) {
                gear.sword = GearTracker.icon(held);
                gear.swordTier = GearTracker.swordTier((ItemSword)held.getItem());
                gear.sharpness = EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, held);
            }
            Kind kind = Kind.of(held);
            if (kind != null) {
                Seen seen = gear.seen(kind);
                seen.held = true;
                seen.lastSeen = now;
                seen.icon = GearTracker.icon(held);
            }
            // eating / drinking: count once per full use
            if (kind != null && kind.consumable && player.isEating()) {
                if (gear.useKind != kind) {
                    gear.useKind = kind;
                    gear.useTicks = 0;
                }
                if (++gear.useTicks == USE_TICKS) {
                    gear.seen(kind).uses++;
                }
            } else {
                gear.useKind = null;
                gear.useTicks = 0;
            }
            int protection = 0;
            for (int slot = 0; slot < 4; ++slot) {
                ItemStack piece = player.getCurrentArmor(slot);
                if (piece == null || !(piece.getItem() instanceof ItemArmor)) continue;
                protection = Math.max(protection, EnchantmentHelper.getEnchantmentLevel(Enchantment.protection.effectId, piece));
            }
            if (protection > 0) {
                gear.protection = protection;
            }
            // armor is permanent in Bed Wars: keep the best boots seen (invisible players send none)
            ItemStack boots = player.getCurrentArmor(0);
            if (boots != null && boots.getItem() instanceof ItemArmor) {
                int tier = GearTracker.armorTier((ItemArmor)boots.getItem());
                if (tier >= gear.armorTier) {
                    gear.armorTier = tier;
                    gear.boots = GearTracker.icon(boots);
                }
            }
            if (player.isInvisible()) {
                if (gear.invisSince == 0L) {
                    gear.invisSince = now;
                }
            } else {
                gear.invisSince = 0L;
            }
        }
    }

    /**
     * A thrown/spawned object (S0E). Returns the player it is attributed to (possibly you), or
     * null. Counts the use on that player.
     */
    public EntityPlayer onObjectSpawn(int type, double x, double y, double z, int data) {
        if (mc.theWorld == null) {
            return null;
        }
        EntityPlayer thrower = null;
        Kind kind = null;
        switch (type) {
            case 63: {
                // large fireball: the data field is the shooter's entity id
                thrower = GearTracker.playerById(data);
                if (thrower == null) {
                    thrower = GearTracker.playerById(data - 1);
                }
                if (thrower == null) {
                    thrower = this.nearest(x, y, z, 3.0, null, 0L);
                }
                kind = Kind.FIREBALL;
                break;
            }
            case 50: {
                thrower = this.nearest(x, y, z, 4.5, Kind.TNT, 5000L);
                kind = Kind.TNT;
                break;
            }
            case 65: {
                thrower = this.nearest(x, y, z, 2.5, null, 0L);
                kind = Kind.PEARL;
                break;
            }
            case 62: {
                thrower = this.nearest(x, y, z, 2.5, null, 0L);
                kind = Kind.BRIDGE_EGG;
                break;
            }
            case 61: {
                // bedbugs are snowballs; plain snowballs don't exist in Bed Wars shops
                thrower = this.nearest(x, y, z, 2.5, Kind.BEDBUG, 3000L);
                kind = Kind.BEDBUG;
                break;
            }
        }
        if (thrower != null && kind != null && thrower != mc.thePlayer) {
            this.gearOf(thrower).seen(kind).uses++;
        }
        return thrower;
    }

    /** A mob spawn (S0F); iron golems next to someone who just held a spawn egg are Dream Defenders. */
    public EntityPlayer onMobSpawn(int type, double x, double y, double z) {
        if (type != 99 || mc.theWorld == null) {
            return null;
        }
        EntityPlayer owner = this.nearest(x, y, z, 8.0, Kind.DEFENDER, 10000L);
        if (owner != null && owner != mc.thePlayer) {
            this.gearOf(owner).seen(Kind.DEFENDER).uses++;
        }
        return owner;
    }

    private static EntityPlayer playerById(int id) {
        if (id <= 0) {
            return null;
        }
        Entity entity = mc.theWorld.getEntityByID(id);
        return entity instanceof EntityPlayer ? (EntityPlayer)entity : null;
    }

    /** Nearest player (eye height) to the point; with `recent`, only players who held it lately. */
    private EntityPlayer nearest(double x, double y, double z, double radius, Kind recent, long within) {
        long now = System.currentTimeMillis();
        EntityPlayer best = null;
        double bestDistance = radius * radius;
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            if (recent != null) {
                if (player == mc.thePlayer) {
                    if (Kind.of(player.getHeldItem()) != recent) continue;
                } else {
                    Gear gear = this.get(player.getName());
                    Seen seen = gear == null ? null : gear.items.get((Object)recent);
                    if (seen == null || !seen.held || now - seen.lastSeen > within) continue;
                }
            }
            double dx = player.posX - x;
            double dy = player.posY + (double)player.getEyeHeight() - y;
            double dz = player.posZ - z;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance >= bestDistance) continue;
            bestDistance = distance;
            best = player;
        }
        return best;
    }

    private static ItemStack icon(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.stackSize = 1;
        return copy;
    }

    /** 0 wood/gold, 1 stone, 2 iron, 3 diamond. */
    public static int swordTier(ItemSword sword) {
        String material = sword.getToolMaterialName().toLowerCase();
        if (material.contains("emerald") || material.contains("diamond")) {
            return 3;
        }
        if (material.contains("iron")) {
            return 2;
        }
        return material.contains("stone") ? 1 : 0;
    }

    /** 1 leather/gold, 2 chain, 3 iron, 4 diamond. */
    public static int armorTier(ItemArmor armor) {
        switch (armor.getArmorMaterial()) {
            case CHAIN: {
                return 2;
            }
            case IRON: {
                return 3;
            }
            case DIAMOND: {
                return 4;
            }
        }
        return 1;
    }

    public static final class Gear {
        public final String name;
        public ItemStack sword;
        public int swordTier = -1;
        public int sharpness;
        public ItemStack boots;
        public int armorTier;
        public int protection;
        public long invisSince;
        public final EnumMap<Kind, Seen> items = new EnumMap<Kind, Seen>(Kind.class);
        private Kind useKind;
        private int useTicks;

        Gear(String name) {
            this.name = name;
        }

        Seen seen(Kind kind) {
            return this.items.computeIfAbsent(kind, k -> new Seen(k.defaultIcon()));
        }
    }

    public static final class Seen {
        public ItemStack icon;
        /** Seen in their hand at least once (otherwise only inferred from a use). */
        public boolean held;
        public long lastSeen;
        public int uses;

        Seen(ItemStack icon) {
            this.icon = icon;
        }
    }

    /** Display order = declaration order. */
    public static enum Kind {
        GAPPLE(true),
        FIREBALL(false),
        TNT(false),
        PEARL(false),
        BRIDGE_EGG(false),
        DEFENDER(false),
        BEDBUG(false),
        INVIS_POTION(true),
        SPEED_POTION(true),
        JUMP_POTION(true),
        BOW(false),
        WATER(false),
        POPUP_TOWER(false),
        SPONGE(false),
        MILK(true);

        final boolean consumable;

        private Kind(boolean consumable) {
            this.consumable = consumable;
        }

        ItemStack defaultIcon() {
            switch (this) {
                case GAPPLE: {
                    return new ItemStack(Items.golden_apple);
                }
                case FIREBALL: {
                    return new ItemStack(Items.fire_charge);
                }
                case TNT: {
                    return new ItemStack(Blocks.tnt);
                }
                case PEARL: {
                    return new ItemStack(Items.ender_pearl);
                }
                case BRIDGE_EGG: {
                    return new ItemStack(Items.egg);
                }
                case DEFENDER: {
                    return new ItemStack(Items.spawn_egg);
                }
                case BEDBUG: {
                    return new ItemStack(Items.snowball);
                }
                case BOW: {
                    return new ItemStack(Items.bow);
                }
                case WATER: {
                    return new ItemStack(Items.water_bucket);
                }
                case POPUP_TOWER: {
                    return new ItemStack(Blocks.chest);
                }
                case SPONGE: {
                    return new ItemStack(Blocks.sponge);
                }
                case MILK: {
                    return new ItemStack(Items.milk_bucket);
                }
            }
            return new ItemStack(Items.potionitem);
        }

        public static Kind of(ItemStack stack) {
            if (stack == null) {
                return null;
            }
            Item item = stack.getItem();
            if (item == Items.golden_apple) {
                return GAPPLE;
            }
            if (item == Items.fire_charge) {
                return FIREBALL;
            }
            if (item == Item.getItemFromBlock(Blocks.tnt)) {
                return TNT;
            }
            if (item == Items.ender_pearl) {
                return PEARL;
            }
            if (item == Items.egg) {
                return BRIDGE_EGG;
            }
            if (item == Items.spawn_egg) {
                return DEFENDER;
            }
            if (item == Items.snowball) {
                return BEDBUG;
            }
            if (item == Items.bow) {
                return BOW;
            }
            if (item == Items.water_bucket) {
                return WATER;
            }
            if (item == Item.getItemFromBlock(Blocks.chest)) {
                return POPUP_TOWER;
            }
            if (item == Item.getItemFromBlock(Blocks.sponge)) {
                return SPONGE;
            }
            if (item == Items.milk_bucket) {
                return MILK;
            }
            if (item == Items.potionitem) {
                List<PotionEffect> effects = Items.potionitem.getEffects(stack);
                if (effects != null) {
                    for (PotionEffect effect : effects) {
                        if (effect.getPotionID() == Potion.invisibility.id) {
                            return INVIS_POTION;
                        }
                        if (effect.getPotionID() == Potion.moveSpeed.id) {
                            return SPEED_POTION;
                        }
                        if (effect.getPotionID() != Potion.jump.id) continue;
                        return JUMP_POTION;
                    }
                }
            }
            return null;
        }
    }
}
