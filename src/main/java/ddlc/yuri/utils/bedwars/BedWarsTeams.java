package ddlc.yuri.utils.bedwars;

import ddlc.yuri.Yuri;
import ddlc.yuri.modules.impl.misc.IgnoreTeamModule;
import ddlc.yuri.modules.impl.misc.IgnoreTeamModule.TeamColor;
import ddlc.yuri.utils.misc.IMinecraft;
import ddlc.yuri.utils.player.FriendUtils;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.ScorePlayerTeam;

/**
 * Team lookups for the Bed Wars features. "Innocent until proven guilty": a player only counts
 * as a confirmed enemy when there is positive evidence of a different team (scoreboard team,
 * name colour or leather colour); missing data means unknown, and unknown never alerts.
 * With IgnoreTeam off, every real player counts as an enemy.
 */
public final class BedWarsTeams
implements IMinecraft {
    private BedWarsTeams() {
    }

    public static boolean ignoreTeamEnabled() {
        if (Yuri.INSTANCE == null || Yuri.INSTANCE.getModuleManager() == null) {
            return false;
        }
        IgnoreTeamModule module = Yuri.INSTANCE.getModuleManager().getModule(IgnoreTeamModule.class);
        return module != null && module.isEnabled();
    }

    /** Team from the scoreboard team prefix (what Hypixel uses for name tags and tab). */
    public static TeamColor scoreboardTeam(String name) {
        if (mc.theWorld == null || name == null) {
            return null;
        }
        ScorePlayerTeam team = mc.theWorld.getScoreboard().getPlayersTeam(name);
        return team == null ? null : BedWarsTeams.lastColor(team.getColorPrefix());
    }

    public static TeamColor teamOf(String name) {
        EntityPlayer player = mc.theWorld == null ? null : mc.theWorld.getPlayerEntityByName(name);
        return player != null ? BedWarsTeams.teamOf(player) : BedWarsTeams.scoreboardTeam(name);
    }

    public static TeamColor teamOf(EntityPlayer player) {
        TeamColor color = BedWarsTeams.scoreboardTeam(player.getName());
        if (color == null) {
            color = BedWarsTeams.usable(IgnoreTeamModule.nameColorOf(player));
        }
        if (color == null) {
            color = BedWarsTeams.usable(IgnoreTeamModule.armorColorOf(player));
        }
        return color;
    }

    public static TeamColor ownTeam() {
        return mc.thePlayer == null ? null : BedWarsTeams.teamOf(mc.thePlayer);
    }

    /** A real other player: in the tab list (not an NPC), alive, not a friend, not a teammate. */
    public static boolean isCandidate(EntityPlayer player) {
        if (player == null || player == mc.thePlayer || player.isDead || player.getHealth() <= 0.0f) {
            return false;
        }
        if (mc.getNetHandler() == null || mc.getNetHandler().getPlayerInfo(player.getUniqueID()) == null) {
            return false;
        }
        if (FriendUtils.isFriend(player)) {
            return false;
        }
        return !IgnoreTeamModule.isTeammate(player);
    }

    public static boolean isConfirmedEnemy(EntityPlayer player) {
        if (!BedWarsTeams.isCandidate(player)) {
            return false;
        }
        if (!BedWarsTeams.ignoreTeamEnabled()) {
            return true;
        }
        TeamColor mine = BedWarsTeams.ownTeam();
        TeamColor theirs = BedWarsTeams.teamOf(player);
        return mine != null && theirs != null && mine != theirs;
    }

    /** Lobby players are gray (§7); no Bed Wars team uses it. */
    private static TeamColor usable(TeamColor color) {
        return color == TeamColor.GRAY ? null : color;
    }

    public static TeamColor lastColor(String text) {
        if (text == null) {
            return null;
        }
        for (int i = text.length() - 2; i >= 0; --i) {
            TeamColor color;
            if (text.charAt(i) != '§' || (color = TeamColor.byCode(text.charAt(i + 1))) == null) continue;
            return BedWarsTeams.usable(color);
        }
        return null;
    }
}
