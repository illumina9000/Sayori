package ddlc.yuri.modules.impl.misc.bedwars;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.modules.impl.misc.BedWarsUtilsModule;
import ddlc.yuri.modules.impl.misc.IgnoreTeamModule.TeamColor;
import ddlc.yuri.utils.bedwars.BedWarsTeams;
import ddlc.yuri.utils.bedwars.BedWarsText;
import ddlc.yuri.utils.bedwars.GearTracker;
import ddlc.yuri.utils.bedwars.HudPanel;
import ddlc.yuri.utils.bedwars.StatsService;
import ddlc.yuri.utils.bedwars.WorldRender;
import ddlc.yuri.utils.client.LoggingUtils;
import ddlc.yuri.utils.misc.IMinecraft;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StringUtils;

/** FKDR checker: lookups, sweat / dodge alerts, game-start summary, team panel, FKDR name tags. */
public final class StatsFeature
implements IMinecraft {
    private final BedWarsUtilsModule m;
    private final HudPanel panel;
    private final Set<String> sweatNotified = new HashSet<String>();
    private final List<String> sweatQueue = new ArrayList<String>();
    private final Set<UUID> rankWarned = new HashSet<UUID>();
    private final Set<String> dodgeNotified = new HashSet<String>();
    private long queueSince;
    private boolean summarySent;
    private boolean dodgeAverageNotified;
    private int ticks;

    public StatsFeature(BedWarsUtilsModule m) {
        this.m = m;
        this.panel = new HudPanel("BedWarsTeams", HudPanel.Anchor.RIGHT, 4.0f);
        m.registerPanel(this.panel);
    }

    public void reset() {
        this.sweatNotified.clear();
        this.sweatQueue.clear();
        this.rankWarned.clear();
        this.dodgeNotified.clear();
        this.summarySent = false;
        this.dodgeAverageNotified = false;
    }

    public void onGameStart() {
        this.summarySent = false;
        this.sweatQueue.clear();
        this.ticks = 0;
    }

    static List<String> tabNames(boolean includeSelf) {
        List<String> names = new ArrayList<String>();
        if (mc.getNetHandler() == null) {
            return names;
        }
        for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
            String name = info.getGameProfile() == null ? null : info.getGameProfile().getName();
            if (!StatsService.isValidName(name) || !includeSelf && name.equalsIgnoreCase(mc.thePlayer.getName())) continue;
            names.add(name);
        }
        return names;
    }

    public void tick() {
        if (!this.m.stats.getValue().booleanValue()) {
            return;
        }
        ++this.ticks;
        boolean inGame = this.m.isGameStarted();
        boolean pregame = this.m.isPregame();
        if (this.ticks % 20 == 1 && (inGame || pregame && this.m.preGameScan.getValue().booleanValue())) {
            for (String name : StatsFeature.tabNames(true)) {
                StatsService.request(name);
            }
        }
        if (inGame) {
            this.sweats();
            this.summary();
        }
        if (pregame) {
            this.dodge();
        }
        if (this.m.rankSweats.getValue().booleanValue()) {
            this.rankSweats();
        }
    }

    private static boolean anyPending() {
        for (String name : StatsFeature.tabNames(true)) {
            if (!StatsService.isPending(name)) continue;
            return true;
        }
        return false;
    }

    private void sweats() {
        if (!this.m.notifySweats.getValue().booleanValue()) {
            return;
        }
        String mode = this.m.statModeName();
        double threshold = this.m.sweatThreshold.getValue();
        for (String name : StatsFeature.tabNames(false)) {
            String key = name.toLowerCase();
            StatsService.PlayerStats stats = StatsService.stats(name);
            if (stats == null || this.sweatNotified.contains(key) || stats.fkdr(mode) < threshold) continue;
            this.sweatNotified.add(key);
            if (this.sweatQueue.isEmpty()) {
                this.queueSince = System.currentTimeMillis();
            }
            this.sweatQueue.add(name);
        }
        // batch: wait for the rest of the lookups (max 2s) so a lobby of sweats is one popup
        if (this.sweatQueue.isEmpty() || System.currentTimeMillis() - this.queueSince < 2000L && StatsFeature.anyPending()) {
            return;
        }
        this.sweatQueue.sort((a, b) -> Double.compare(StatsService.stats(b).fkdr(mode), StatsService.stats(a).fkdr(mode)));
        if (this.sweatQueue.size() <= 3) {
            for (String name : this.sweatQueue) {
                this.m.notify("§6Sweat: " + this.display(name) + " " + BedWarsText.colored(StatsService.stats(name).fkdr(mode)) + " §7FKDR");
            }
        } else {
            StringBuilder text = new StringBuilder("§6" + this.sweatQueue.size() + " sweats: ");
            for (int i = 0; i < Math.min(4, this.sweatQueue.size()); ++i) {
                String name = this.sweatQueue.get(i);
                if (i > 0) {
                    text.append("§7, ");
                }
                text.append(BedWarsText.team(BedWarsTeams.teamOf(name))).append(name).append(" ").append(BedWarsText.colored(StatsService.stats(name).fkdr(mode)));
            }
            if (this.sweatQueue.size() > 4) {
                text.append(" §7+").append(this.sweatQueue.size() - 4);
            }
            this.m.notify(text.toString());
        }
        this.m.sound("note.pling", 1.0f);
        this.sweatQueue.clear();
    }

    private void summary() {
        if (!this.m.chatSummary.getValue().booleanValue() || this.summarySent) {
            return;
        }
        long elapsed = System.currentTimeMillis() - this.m.getGameStartTime();
        if (elapsed < 3000L || elapsed < 12000L && StatsFeature.anyPending()) {
            return;
        }
        this.summarySent = true;
        String mode = this.m.statModeName();
        List<String> loaded = new ArrayList<String>();
        double total = 0.0;
        for (String name : StatsFeature.tabNames(false)) {
            StatsService.PlayerStats stats = StatsService.stats(name);
            if (stats == null) continue;
            loaded.add(name);
            total += stats.fkdr(mode);
        }
        if (loaded.isEmpty()) {
            return;
        }
        loaded.sort((a, b) -> Double.compare(StatsService.stats(b).fkdr(mode), StatsService.stats(a).fkdr(mode)));
        StringBuilder text = new StringBuilder("Lobby avg " + BedWarsText.colored(total / (double)loaded.size()) + " §7FKDR · Top: ");
        for (int i = 0; i < Math.min(3, loaded.size()); ++i) {
            String name = loaded.get(i);
            if (i > 0) {
                text.append("§7, ");
            }
            TeamColor team = BedWarsTeams.teamOf(name);
            text.append(BedWarsText.team(team)).append(name).append(" ").append(BedWarsText.colored(StatsService.stats(name).fkdr(mode)));
            if (team != null) {
                text.append(" §7(").append(team).append(")");
            }
        }
        LoggingUtils.sendChatMessage(text.toString());
    }

    private void dodge() {
        if (!this.m.dodgeAlert.getValue().booleanValue()) {
            return;
        }
        String mode = this.m.statModeName();
        int count = 0;
        double total = 0.0;
        for (String name : StatsFeature.tabNames(false)) {
            StatsService.PlayerStats stats = StatsService.stats(name);
            if (stats == null) continue;
            double fkdr = stats.fkdr(mode);
            ++count;
            total += fkdr;
            if (fkdr < this.m.dodgePlayer.getValue() || !this.dodgeNotified.add(name.toLowerCase())) continue;
            this.m.notify("§cDodge? " + this.display(name) + " " + BedWarsText.colored(fkdr) + " §7FKDR");
            this.m.sound("note.bass", 1.0f);
        }
        if (count >= 3 && !this.dodgeAverageNotified && total / (double)count >= this.m.dodgeAverage.getValue()) {
            this.dodgeAverageNotified = true;
            this.m.notify("§cDodge? §7Lobby average " + BedWarsText.colored(total / (double)count) + " §7FKDR (" + count + " players)");
            this.m.sound("note.bass", 1.0f);
        }
    }

    /** The original 1.3.1 sweat check: [MVP++] rank or a name of 3 characters or less. */
    private void rankSweats() {
        if (mc.getNetHandler() == null) {
            return;
        }
        for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
            if (info == null || info.getGameProfile() == null) continue;
            UUID id = info.getGameProfile().getId();
            if (id == null || this.rankWarned.contains(id)) continue;
            String name = info.getGameProfile().getName();
            if (name == null || name.equalsIgnoreCase(mc.thePlayer.getName())) continue;
            String display = info.getDisplayName() != null ? info.getDisplayName().getFormattedText() : name;
            boolean mvpPlusPlus = StringUtils.stripColor(display).contains("[MVP++]");
            boolean shortName = name.length() <= 3;
            if (!mvpPlusPlus && !shortName) continue;
            this.rankWarned.add(id);
            StringBuilder reason = new StringBuilder();
            if (mvpPlusPlus) {
                reason.append("MVP++");
            }
            if (shortName) {
                if (reason.length() > 0) {
                    reason.append(" & ");
                }
                reason.append("Short Name (").append(name.length()).append(" chars)");
            }
            Yuri.INSTANCE.getNotificationHandler().pop(this.m.getLabel(), EnumChatFormatting.GOLD + "Sweat Warning: " + EnumChatFormatting.RED + name + EnumChatFormatting.WHITE + " (" + reason + ")");
        }
    }

    private String display(String name) {
        return BedWarsText.name(name, this.m.showStars.getValue(), this.m.nickMarker.getValue());
    }

    public void render2D() {
        if (!this.m.stats.getValue().booleanValue() || !this.m.teamPanel.getValue().booleanValue()) {
            return;
        }
        boolean editing = this.m.isEditingHud();
        if (!this.m.isGameStarted() && !editing) {
            return;
        }
        String mode = this.m.statModeName();
        StatsService.Stat stat = (StatsService.Stat)((Object)this.m.panelStat.getValue());
        Map<TeamColor, List<String>> teams = new EnumMap<TeamColor, List<String>>(TeamColor.class);
        for (String name : StatsFeature.tabNames(true)) {
            TeamColor team = BedWarsTeams.teamOf(name);
            if (team == null) continue;
            teams.computeIfAbsent(team, k -> new ArrayList<String>()).add(name);
        }
        TeamColor own = BedWarsTeams.ownTeam();
        List<TeamRow> rows = new ArrayList<TeamRow>();
        for (Map.Entry<TeamColor, List<String>> entry : teams.entrySet()) {
            TeamRow row = new TeamRow(entry.getKey(), entry.getValue());
            List<Double> values = new ArrayList<Double>();
            for (String name : row.players) {
                StatsService.Entry stats = StatsService.get(name);
                if (stats == null || stats.status == StatsService.Status.LOADING || stats.status == StatsService.Status.ERROR) {
                    row.loading = true;
                } else if (stats.status == StatsService.Status.LOADED) {
                    values.add(stats.stats.get(stat, mode));
                } else if (!this.m.ignoreNicks.getValue().booleanValue()) {
                    values.add(0.0);
                }
                GearTracker.Gear gear = this.m.gear().get(name);
                if (gear == null) continue;
                row.sharpness = Math.max(row.sharpness, gear.sharpness);
                row.protection = Math.max(row.protection, gear.protection);
            }
            row.value = StatsFeature.metric(values, (BedWarsUtilsModule.TeamMetric)((Object)this.m.teamMetric.getValue()));
            row.players.sort((a, b) -> Double.compare(StatsFeature.statOf(b, stat, mode), StatsFeature.statOf(a, stat, mode)));
            rows.add(row);
        }
        rows.sort((a, b) -> Double.compare(b.value == null ? -1.0 : b.value, a.value == null ? -1.0 : a.value));
        CustomFontRenderer font = HudPanel.font();
        CustomFontRenderer bold = HudPanel.bold();
        float line = (float)font.getHeight() + 2.0f;
        String title = "Teams §7· " + stat + " (" + mode + ")";
        if (rows.isEmpty()) {
            if (!editing) {
                return;
            }
            this.panel.begin(Math.max(90.0f, (float)bold.getStringWidth(title) + 2.0f * HudPanel.PAD), line * 2.0f + 2.0f * HudPanel.PAD, this.m.scale(), this.m.opacity(), 1.0f);
            bold.drawStringWithShadow(title, HudPanel.PAD, HudPanel.PAD, -1);
            font.drawStringWithShadow("§7Team panel (drag me)", HudPanel.PAD, HudPanel.PAD + line, -1);
            this.panel.end();
            return;
        }
        List<String[]> lines = new ArrayList<String[]>();
        for (TeamRow row : rows) {
            StringBuilder left = new StringBuilder(row.team.chatColor() + "■ " + row.team + " §7" + row.players.size());
            if (row.team == own) {
                left.append(" §f«");
            }
            if (this.m.teamUpgrades.getValue().booleanValue()) {
                if (row.sharpness > 0) {
                    left.append(" §bS").append(row.sharpness);
                }
                if (row.protection > 0) {
                    left.append(" §aP").append(row.protection);
                }
            }
            String right = row.value != null ? BedWarsText.colored(row.value) : (row.loading ? "§8…" : "§8-");
            lines.add(new String[]{left.toString(), right});
            if (!this.m.showPlayers.getValue().booleanValue()) continue;
            for (String name : row.players) {
                StatsService.Entry entry = StatsService.get(name);
                String value = entry == null || entry.status == StatsService.Status.LOADING ? "§8…" : (entry.status == StatsService.Status.LOADED ? BedWarsText.colored(entry.stats.get(stat, mode)) : "§8-");
                lines.add(new String[]{"  " + this.display(name), value});
            }
        }
        String killer = this.m.alerts.getValue() && this.m.topKiller.getValue() ? this.m.alertsFeature().topKillerLine() : null;
        if (killer != null) {
            lines.add(new String[]{killer, ""});
        }
        float width = (float)bold.getStringWidth(title);
        for (String[] row : lines) {
            width = Math.max(width, (float)(font.getStringWidth(row[0]) + font.getStringWidth(row[1])) + 12.0f);
        }
        width += 2.0f * HudPanel.PAD;
        float height = line * (float)(lines.size() + 1) + 2.0f * HudPanel.PAD;
        this.panel.begin(width, height, this.m.scale(), this.m.opacity(), 1.0f);
        bold.drawStringWithShadow(title, HudPanel.PAD, HudPanel.PAD, -1);
        float y = HudPanel.PAD + line;
        for (String[] row : lines) {
            font.drawStringWithShadow(row[0], HudPanel.PAD, y, -1);
            font.drawStringWithShadow(row[1], width - HudPanel.PAD - (float)font.getStringWidth(row[1]), y, -1);
            y += line;
        }
        this.panel.end();
    }

    private static double statOf(String name, StatsService.Stat stat, String mode) {
        StatsService.PlayerStats stats = StatsService.stats(name);
        return stats == null ? -1.0 : stats.get(stat, mode);
    }

    private static Double metric(List<Double> values, BedWarsUtilsModule.TeamMetric metric) {
        if (values.isEmpty()) {
            return null;
        }
        double sum = 0.0;
        double max = 0.0;
        for (double value : values) {
            sum += value;
            max = Math.max(max, value);
        }
        switch (metric) {
            case MAX: {
                return max;
            }
            case SUM: {
                return sum;
            }
        }
        return sum / (double)values.size();
    }

    /** FKDR, one decimal, to the left of each player's name tag. */
    public void render3D() {
        if (!this.m.stats.getValue().booleanValue() || !this.m.fkdrTags.getValue().booleanValue()) {
            return;
        }
        String mode = this.m.statModeName();
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            if (player == mc.thePlayer || player.isInvisible() || player.getDistanceSqToEntity(mc.thePlayer) > 4096.0) continue;
            StatsService.Entry entry = StatsService.get(player.getName());
            if (entry == null) continue;
            String text;
            if (entry.status == StatsService.Status.LOADED) {
                text = BedWarsText.colored(entry.stats.fkdr(mode));
            } else {
                if (entry.status != StatsService.Status.NOT_FOUND || !this.m.nickMarker.getValue().booleanValue()) continue;
                text = "§8NICK?";
            }
            WorldRender.besideNameTag(player, text);
        }
    }

    private static final class TeamRow {
        final TeamColor team;
        final List<String> players;
        Double value;
        boolean loading;
        int sharpness;
        int protection;

        TeamRow(TeamColor team, List<String> players) {
            this.team = team;
            this.players = new ArrayList<String>(players);
        }
    }
}
