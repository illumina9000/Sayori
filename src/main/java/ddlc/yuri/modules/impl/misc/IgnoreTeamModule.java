package ddlc.yuri.modules.impl.misc;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;

/**
 * The one switch for team handling: every module that picks targets asks isTeammate(). With this
 * off, teammates are valid targets everywhere.
 */
@ModuleInfo(label="IgnoreTeam", description="Makes every module ignore players on your own team", category=ModuleCategory.MISC, enabledByDefault=true)
public final class IgnoreTeamModule
extends Module {
    private final Property<Boolean> scoreboardTeams = new Property<Boolean>("Scoreboard Teams", true);
    private final Property<Boolean> nameColor = new Property<Boolean>("Name Color", true);
    private final Property<Boolean> armorColor = new Property<Boolean>("Armor Color", true);
    private final Property<Boolean> autoDetect = new Property<Boolean>("Auto-Detect Color", true, () -> this.nameColor.getValue() != false || this.armorColor.getValue() != false);
    private final ModeProperty<TeamColor> teamColor = new ModeProperty<TeamColor>("Team Color", TeamColor.DARK_RED, () -> (this.nameColor.getValue() != false || this.armorColor.getValue() != false) && this.autoDetect.getValue() == false);

    public static boolean isTeammate(EntityPlayer player) {
        if (Yuri.INSTANCE == null || Yuri.INSTANCE.getModuleManager() == null) {
            return false;
        }
        IgnoreTeamModule module = Yuri.INSTANCE.getModuleManager().getModule(IgnoreTeamModule.class);
        if (module == null || !module.isEnabled() || mc.thePlayer == null || player == null || player == mc.thePlayer) {
            return false;
        }
        return module.sameTeam(player);
    }

    private boolean sameTeam(EntityPlayer player) {
        if (this.scoreboardTeams.getValue().booleanValue() && mc.thePlayer.getTeam() != null && mc.thePlayer.isOnSameTeam(player)) {
            return true;
        }
        if (!this.nameColor.getValue().booleanValue() && !this.armorColor.getValue().booleanValue()) {
            return false;
        }
        TeamColor mine = this.autoDetect.getValue() != false ? IgnoreTeamModule.detect(mc.thePlayer) : (TeamColor)((Object)this.teamColor.getValue());
        if (mine == null) {
            return false;
        }
        if (this.nameColor.getValue().booleanValue() && IgnoreTeamModule.nameColorOf(player) == mine) {
            return true;
        }
        return this.armorColor.getValue() != false && IgnoreTeamModule.armorColorOf(player) == mine;
    }

    private static TeamColor detect(EntityPlayer self) {
        TeamColor name = IgnoreTeamModule.nameColorOf(self);
        return name != null && name != TeamColor.WHITE && name != TeamColor.GRAY ? name : IgnoreTeamModule.armorColorOf(self);
    }

    /** Colour code directly in front of the player's name in their formatted display name. */
    public static TeamColor nameColorOf(EntityPlayer player) {
        String formatted = player.getDisplayName().getFormattedText();
        int nameAt = formatted.indexOf(player.getName());
        String prefix = nameAt >= 0 ? formatted.substring(0, nameAt) : formatted;
        for (int i = prefix.length() - 2; i >= 0; --i) {
            TeamColor color;
            if (prefix.charAt(i) != '§' || (color = TeamColor.byCode(prefix.charAt(i + 1))) == null) continue;
            return color;
        }
        return null;
    }

    public static TeamColor armorColorOf(EntityPlayer player) {
        for (int slot = 4; slot >= 1; --slot) {
            ItemStack stack = player.getEquipmentInSlot(slot);
            if (stack == null || !(stack.getItem() instanceof ItemArmor)) continue;
            ItemArmor armor = (ItemArmor)stack.getItem();
            if (armor.getArmorMaterial() != ItemArmor.ArmorMaterial.LEATHER || !armor.hasColor(stack)) continue;
            return TeamColor.nearest(armor.getColor(stack));
        }
        return null;
    }

    public static enum TeamColor {
        BLACK("Black", '0', 0x1D1D21, 0x000000),
        DARK_BLUE("Dark Blue", '1', 0x0000AA, 0x0000AA),
        DARK_GREEN("Dark Green", '2', 0x5E7C16, 0x00AA00),
        DARK_AQUA("Dark Aqua", '3', 0x169C9C, 0x00AAAA),
        DARK_RED("Dark Red", '4', 0xB02E26, 0xAA0000),
        DARK_PURPLE("Dark Purple", '5', 0x8932B8, 0xAA00AA),
        GOLD("Gold", '6', 0xF9801D, 0xFFAA00),
        GRAY("Gray", '7', 0x9D9D97, 0xAAAAAA),
        DARK_GRAY("Dark Gray", '8', 0x474F52, 0x555555),
        BLUE("Blue", '9', 0x3C44AA, 0x5555FF),
        GREEN("Green", 'a', 0x80C71F, 0x55FF55),
        AQUA("Aqua", 'b', 0x3AB3DA, 0x55FFFF),
        RED("Red", 'c', 0xFF5555, 0xFF5555),
        LIGHT_PURPLE("Pink", 'd', 0xF38BAA, 0xFF55FF),
        YELLOW("Yellow", 'e', 0xFED83D, 0xFFFF55),
        WHITE("White", 'f', 0xF9FFFE, 0xFFFFFF);

        private final String name;
        private final char code;
        private final int dyeRgb;
        private final int chatRgb;

        private TeamColor(String name, char code, int dyeRgb, int chatRgb) {
            this.name = name;
            this.code = code;
            this.dyeRgb = dyeRgb;
            this.chatRgb = chatRgb;
        }

        public char getCode() {
            return this.code;
        }

        /** "§c"-style chat prefix for this team. */
        public String chatColor() {
            return "§" + this.code;
        }

        public int getChatRgb() {
            return this.chatRgb;
        }

        public static TeamColor byCode(char code) {
            char lower = Character.toLowerCase(code);
            for (TeamColor color : TeamColor.values()) {
                if (color.code != lower) continue;
                return color;
            }
            return null;
        }

        // leather can be dyed with the vanilla dye colours or set straight to the chat colour (Hypixel does the latter), so match either
        static TeamColor nearest(int rgb) {
            TeamColor best = null;
            long bestDistance = Long.MAX_VALUE;
            for (TeamColor color : TeamColor.values()) {
                long distance = Math.min(TeamColor.distance(rgb, color.dyeRgb), TeamColor.distance(rgb, color.chatRgb));
                if (distance >= bestDistance) continue;
                bestDistance = distance;
                best = color;
            }
            return best;
        }

        private static long distance(int a, int b) {
            long dr = (a >> 16 & 0xFF) - (b >> 16 & 0xFF);
            long dg = (a >> 8 & 0xFF) - (b >> 8 & 0xFF);
            long db = (a & 0xFF) - (b & 0xFF);
            return dr * dr + dg * dg + db * db;
        }

        public String toString() {
            return this.name;
        }
    }
}
