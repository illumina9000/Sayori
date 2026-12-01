package ddlc.yuri.utils.bedwars;

import ddlc.yuri.modules.impl.misc.IgnoreTeamModule.TeamColor;
import java.util.Locale;

/** Shared formatting for stats and names. */
public final class BedWarsText {
    private BedWarsText() {
    }

    /** One decimal, e.g. 3.4. */
    public static String number(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** Colour code by FKDR (or any ratio) tier. */
    public static String tier(double value) {
        if (value < 1.0) {
            return "§7";
        }
        if (value < 2.0) {
            return "§f";
        }
        if (value < 3.0) {
            return "§e";
        }
        if (value < 5.0) {
            return "§6";
        }
        return value < 10.0 ? "§c" : "§5";
    }

    public static String colored(double value) {
        return BedWarsText.tier(value) + BedWarsText.number(value);
    }

    /** Hypixel-style prestige colours by hundreds of stars. */
    public static String star(int stars) {
        if (stars < 0) {
            return "";
        }
        String[] colors = new String[]{"7", "f", "6", "b", "2", "3", "4", "d", "9", "5"};
        String color = stars >= 1000 ? "e" : colors[Math.min(colors.length - 1, stars / 100)];
        return "§" + color + "[" + stars + "✫]";
    }

    /** "[223✫] §cName" (star if known and wanted, team colour, [NICK?] for names the site lacks). */
    public static String name(String name, boolean stars, boolean nickMarker) {
        StatsService.Entry entry = StatsService.get(name);
        String prefix = "";
        if (entry != null && entry.status == StatsService.Status.LOADED && stars && entry.stats.stars >= 0) {
            prefix = BedWarsText.star(entry.stats.stars) + " ";
        } else if (entry != null && entry.status == StatsService.Status.NOT_FOUND && nickMarker) {
            prefix = "§8[NICK?] ";
        }
        return prefix + BedWarsText.team(BedWarsTeams.teamOf(name)) + name;
    }

    public static String team(TeamColor team) {
        return team == null ? "§7" : team.chatColor();
    }

    public static String seconds(long millis) {
        long total = Math.max(0L, millis / 1000L);
        return String.format(Locale.ROOT, "%d:%02d", total / 60L, total % 60L);
    }
}
