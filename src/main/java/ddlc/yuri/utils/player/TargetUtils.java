package ddlc.yuri.utils.player;

import ddlc.yuri.Yuri;
import ddlc.yuri.modules.impl.misc.AntiBotModule;
import ddlc.yuri.modules.impl.misc.IgnoreTeamModule;
import ddlc.yuri.utils.misc.IMinecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.MathHelper;

/**
 * Shared target rules. Only players are ever targets; friends (Friends), bots (Anti Bot) and
 * teammates (IgnoreTeam) are excluded globally, while invisible / naked players are per-module
 * options passed in by the caller.
 */
public final class TargetUtils
implements IMinecraft {
    private TargetUtils() {
    }

    public static boolean isEnemy(Entity entity) {
        if (!(entity instanceof EntityPlayer) || entity == mc.thePlayer || entity.isDead) {
            return false;
        }
        EntityPlayer player = (EntityPlayer)entity;
        if (player.getHealth() <= 0.0f || FriendUtils.isFriend(player)) {
            return false;
        }
        AntiBotModule antiBot = Yuri.INSTANCE.getModuleManager().getModule(AntiBotModule.class);
        if (antiBot != null && antiBot.isBot(player)) {
            return false;
        }
        return !IgnoreTeamModule.isTeammate(player);
    }

    /** isEnemy plus the per-module "Ignore Invisibles" / "Ignore Naked" options. */
    public static boolean isEnemy(Entity entity, boolean ignoreInvisibles, boolean ignoreNaked) {
        if (!TargetUtils.isEnemy(entity)) {
            return false;
        }
        if (ignoreInvisibles && entity.isInvisible()) {
            return false;
        }
        return !ignoreNaked || !TargetUtils.isNaked((EntityPlayer)entity);
    }

    /** No armor in any slot: usually NPCs, bots or lobby players. */
    public static boolean isNaked(EntityPlayer player) {
        for (int slot = 1; slot <= 4; ++slot) {
            if (player.getEquipmentInSlot(slot) == null) continue;
            return false;
        }
        return true;
    }

    /** "Swords Only": holding a sword. */
    public static boolean holdingWeapon() {
        ItemStack held = mc.thePlayer == null ? null : mc.thePlayer.getHeldItem();
        return held != null && held.getItem() instanceof ItemSword;
    }

    public static float yawTo(Entity entity) {
        double dx = entity.posX - mc.thePlayer.posX;
        double dz = entity.posZ - mc.thePlayer.posZ;
        return (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
    }

    /** Absolute yaw difference between where the player looks and the entity. */
    public static float yawDistance(Entity entity) {
        return Math.abs(MathHelper.wrapAngleTo180_float(TargetUtils.yawTo(entity) - mc.thePlayer.rotationYaw));
    }
}
