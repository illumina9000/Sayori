package ddlc.yuri.api.commands.impl;

import ddlc.yuri.api.commands.Command;
import ddlc.yuri.modules.impl.misc.BedWarsUtilsModule;
import ddlc.yuri.utils.bedwars.BedWarsTeams;
import ddlc.yuri.utils.bedwars.BedWarsText;
import ddlc.yuri.utils.bedwars.StatsService;
import ddlc.yuri.utils.client.LoggingUtils;
import ddlc.yuri.utils.misc.IMinecraft;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.network.NetworkPlayerInfo;

/** .stats <name> looks one player up; .stats alone lists the current lobby by FKDR. */
public class StatsCommand
extends Command
implements IMinecraft {
    public StatsCommand() {
        super("stats", "Bed Wars stats: .stats [name]", "fkdr");
    }

    @Override
    public void execute(String[] args) {
        if (args.length >= 1 && !args[0].isEmpty()) {
            String name = args[0];
            if (!StatsService.isValidName(name)) {
                LoggingUtils.sendChatMessage("Not a valid username.");
                return;
            }
            LoggingUtils.sendChatMessage("Looking up §f" + name + "§7...");
            StatsService.request(name, false, entry -> mc.addScheduledTask(() -> StatsCommand.print(entry)));
            return;
        }
        if (mc.getNetHandler() == null) {
            return;
        }
        String mode = BedWarsUtilsModule.statModeKey();
        List<String> loaded = new ArrayList<String>();
        int pending = 0;
        for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
            String name = info.getGameProfile() == null ? null : info.getGameProfile().getName();
            if (!StatsService.isValidName(name)) continue;
            StatsService.Entry entry = StatsService.get(name);
            if (entry == null || entry.status == StatsService.Status.ERROR) {
                StatsService.request(name);
                ++pending;
                continue;
            }
            if (entry.status == StatsService.Status.LOADING) {
                ++pending;
                continue;
            }
            loaded.add(name);
        }
        loaded.sort((a, b) -> Double.compare(StatsCommand.fkdr(b, mode), StatsCommand.fkdr(a, mode)));
        LoggingUtils.sendChatMessage("§fLobby (" + (mode == null ? "Overall" : mode) + "):");
        for (String name : loaded) {
            StatsService.Entry entry = StatsService.get(name);
            String color = BedWarsText.team(BedWarsTeams.teamOf(name));
            if (entry.status != StatsService.Status.LOADED) {
                LoggingUtils.sendChatMessage("§8[NICK?] " + color + name);
                continue;
            }
            LoggingUtils.sendChatMessage(BedWarsText.star(entry.stats.stars) + " " + color + name + " " + BedWarsText.colored(entry.stats.fkdr(mode)) + " §7FKDR");
        }
        if (pending > 0) {
            LoggingUtils.sendChatMessage(pending + " still loading, run .stats again in a moment.");
        }
    }

    private static double fkdr(String name, String mode) {
        StatsService.PlayerStats stats = StatsService.stats(name);
        return stats == null ? -1.0 : stats.fkdr(mode);
    }

    private static void print(StatsService.Entry entry) {
        if (entry.status == StatsService.Status.NOT_FOUND) {
            LoggingUtils.sendChatMessage("§f" + entry.name + "§7: no Bed Wars stats found (nicked or never played).");
            return;
        }
        if (entry.status != StatsService.Status.LOADED) {
            LoggingUtils.sendChatMessage("Lookup failed for §f" + entry.name + "§7, try again shortly.");
            return;
        }
        StatsService.PlayerStats stats = entry.stats;
        LoggingUtils.sendChatMessage(BedWarsText.star(stats.stars) + " §f" + entry.name + "§7 (Overall)");
        LoggingUtils.sendChatMessage("FKDR " + BedWarsText.colored(stats.get(StatsService.Stat.FKDR, "Overall")) + "§7 | WLR " + BedWarsText.colored(stats.get(StatsService.Stat.WLR, "Overall")) + "§7 | BBLR " + BedWarsText.colored(stats.get(StatsService.Stat.BBLR, "Overall")));
        String mode = BedWarsUtilsModule.statModeKey();
        if (mode != null && !mode.equals("Overall")) {
            LoggingUtils.sendChatMessage(mode + ": FKDR " + BedWarsText.colored(stats.get(StatsService.Stat.FKDR, mode)) + "§7 | WLR " + BedWarsText.colored(stats.get(StatsService.Stat.WLR, mode)) + "§7 | BBLR " + BedWarsText.colored(stats.get(StatsService.Stat.BBLR, mode)));
        }
    }
}
