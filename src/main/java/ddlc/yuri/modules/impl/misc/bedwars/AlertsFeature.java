package ddlc.yuri.modules.impl.misc.bedwars;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.modules.impl.misc.BedWarsUtilsModule;
import ddlc.yuri.modules.impl.misc.IgnoreTeamModule.TeamColor;
import ddlc.yuri.utils.bedwars.BedWarsTeams;
import ddlc.yuri.utils.bedwars.BedWarsText;
import ddlc.yuri.utils.bedwars.HudPanel;
import ddlc.yuri.utils.misc.IMinecraft;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

/** Event timers (popups + countdown panel), final-kill streak alerts, top killer, resource counter. */
public final class AlertsFeature
implements IMinecraft {
    private static final List<TimerEntry> BEDWARS_TIMERS = Arrays.asList(new TimerEntry("Diamond II", 322), new TimerEntry("Emerald II", 682), new TimerEntry("Diamond III", 1042), new TimerEntry("Emerald III", 1402), new TimerEntry("Bed gone", 1762), new TimerEntry("Sudden Death", 2362), new TimerEntry("Game End", 2962));
    private static final Item[] RESOURCES = new Item[]{Items.iron_ingot, Items.gold_ingot, Items.diamond, Items.emerald};
    private static final String[] RESOURCE_COLORS = new String[]{"§f", "§6", "§b", "§a"};
    private final BedWarsUtilsModule m;
    private final HudPanel timersPanel;
    private final HudPanel resourcePanel;
    private final Set<String> notifiedEvents = new HashSet<String>();
    private final Map<String, Integer> finals = new HashMap<String, Integer>();

    public AlertsFeature(BedWarsUtilsModule m) {
        this.m = m;
        this.timersPanel = new HudPanel("BedWarsTimers", HudPanel.Anchor.LEFT, 60.0f);
        this.resourcePanel = new HudPanel("BedWarsResources", HudPanel.Anchor.LEFT, 200.0f);
        m.registerPanel(this.timersPanel);
        m.registerPanel(this.resourcePanel);
    }

    public void reset() {
        this.notifiedEvents.clear();
        this.finals.clear();
    }

    public void onGameStart() {
        this.reset();
        // joined / noticed mid-game: events already behind us are not news
        long elapsed = this.elapsedSeconds();
        for (TimerEntry timer : BEDWARS_TIMERS) {
            if ((long)timer.atSeconds > elapsed - 5L) continue;
            this.notifiedEvents.add(timer.label);
        }
    }

    private long elapsedSeconds() {
        return (System.currentTimeMillis() - this.m.getGameStartTime()) / 1000L;
    }

    public void tick() {
        if (!this.m.isGameStarted() || !this.m.alerts.getValue().booleanValue() || !this.m.notifyEvents.getValue().booleanValue()) {
            return;
        }
        long elapsed = this.elapsedSeconds();
        for (TimerEntry timer : BEDWARS_TIMERS) {
            if ((long)timer.atSeconds > elapsed || !this.notifiedEvents.add(timer.label)) continue;
            this.m.sound("note.pling", 1.0f);
            this.m.notify(EnumChatFormatting.GOLD + "Event: " + EnumChatFormatting.WHITE + timer.label + EnumChatFormatting.GREEN + " has started!");
        }
    }

    /** Chat line (colour stripped). Final kills: the first tab name is the victim, the last other one the killer. */
    public void onChat(String message) {
        if (!this.m.isGameStarted() || !message.endsWith("FINAL KILL!") || mc.getNetHandler() == null) {
            return;
        }
        Set<String> names = new HashSet<String>(StatsFeature.tabNames(true));
        String victim = null;
        String killer = null;
        for (String token : message.split("[^A-Za-z0-9_]+")) {
            if (!names.contains(token)) continue;
            if (victim == null) {
                victim = token;
                continue;
            }
            if (token.equals(victim)) continue;
            killer = token;
        }
        if (killer == null) {
            return;
        }
        int count = this.finals.merge(killer, 1, Integer::sum);
        if (!this.m.alerts.getValue().booleanValue() || !this.m.killStreak.getValue().booleanValue() || killer.equalsIgnoreCase(mc.thePlayer.getName())) {
            return;
        }
        int size = this.m.streakSize.getValue().intValue();
        if (count < size || (count - size) % 2 != 0 || !this.isEnemy(killer)) {
            return;
        }
        this.m.notify(this.m.display(killer) + " §chas " + count + " final kills");
        this.m.sound("note.bass", 0.8f);
    }

    private boolean isEnemy(String name) {
        EntityPlayer player = mc.theWorld.getPlayerEntityByName(name);
        if (player != null) {
            return BedWarsTeams.isConfirmedEnemy(player);
        }
        if (!BedWarsTeams.ignoreTeamEnabled()) {
            return true;
        }
        TeamColor mine = BedWarsTeams.ownTeam();
        TeamColor theirs = BedWarsTeams.scoreboardTeam(name);
        return mine != null && theirs != null && mine != theirs;
    }

    /** "Top killer: Name 5 finals", or null before anyone has a final. */
    public String topKillerLine() {
        String best = null;
        int bestCount = 0;
        for (Map.Entry<String, Integer> entry : this.finals.entrySet()) {
            if (entry.getValue() <= bestCount) continue;
            best = entry.getKey();
            bestCount = entry.getValue();
        }
        return best == null ? null : "§7Top killer: " + this.m.display(best) + " §f" + bestCount + (bestCount == 1 ? " final" : " finals");
    }

    public void render2D() {
        if (!this.m.alerts.getValue().booleanValue()) {
            return;
        }
        boolean editing = this.m.isEditingHud();
        if (this.m.upgradeTimers.getValue().booleanValue() && (this.m.isGameStarted() || editing)) {
            this.drawTimers();
        }
        if (this.m.resourceCounter.getValue().booleanValue() && (this.m.isGameStarted() || editing)) {
            this.drawResources();
        }
    }

    private void drawTimers() {
        long elapsed = this.m.isGameStarted() ? this.elapsedSeconds() : 0L;
        List<String[]> rows = new ArrayList<String[]>();
        for (TimerEntry timer : BEDWARS_TIMERS) {
            if ((long)timer.atSeconds <= elapsed) continue;
            rows.add(new String[]{"§7" + timer.label, "§f" + BedWarsText.seconds(((long)timer.atSeconds - elapsed) * 1000L)});
            if (rows.size() == 3) break;
        }
        if (rows.isEmpty()) {
            return;
        }
        CustomFontRenderer font = HudPanel.font();
        CustomFontRenderer bold = HudPanel.bold();
        float line = (float)font.getHeight() + 2.0f;
        String title = "Upgrades";
        float width = (float)bold.getStringWidth(title);
        for (String[] row : rows) {
            width = Math.max(width, (float)(font.getStringWidth(row[0]) + font.getStringWidth(row[1])) + 12.0f);
        }
        width += 2.0f * HudPanel.PAD;
        this.timersPanel.begin(width, line * (float)(rows.size() + 1) + 2.0f * HudPanel.PAD, this.m.scale(), this.m.opacity(), 1.0f);
        bold.drawStringWithShadow(title, HudPanel.PAD, HudPanel.PAD, -1);
        float y = HudPanel.PAD + line;
        for (String[] row : rows) {
            font.drawStringWithShadow(row[0], HudPanel.PAD, y, -1);
            font.drawStringWithShadow(row[1], width - HudPanel.PAD - (float)font.getStringWidth(row[1]), y, -1);
            y += line;
        }
        this.timersPanel.end();
    }

    private void drawResources() {
        int[] counts = new int[RESOURCES.length];
        for (ItemStack stack : mc.thePlayer.inventory.mainInventory) {
            if (stack == null) continue;
            for (int i = 0; i < RESOURCES.length; ++i) {
                if (stack.getItem() != RESOURCES[i]) continue;
                counts[i] += stack.stackSize;
            }
        }
        CustomFontRenderer font = HudPanel.font();
        float icon = 12.0f;
        float width = 0.0f;
        for (int i = 0; i < RESOURCES.length; ++i) {
            width += icon + 1.0f + (float)font.getStringWidth(RESOURCE_COLORS[i] + counts[i]) + 5.0f;
        }
        width += 2.0f * HudPanel.PAD - 5.0f;
        this.resourcePanel.begin(width, icon + 2.0f * HudPanel.PAD, this.m.scale(), this.m.opacity(), 1.0f);
        float x = HudPanel.PAD;
        for (int i = 0; i < RESOURCES.length; ++i) {
            HudPanel.item(new ItemStack(RESOURCES[i]), x, HudPanel.PAD, icon);
            x += icon + 1.0f;
            String text = RESOURCE_COLORS[i] + counts[i];
            font.drawStringWithShadow(text, x, HudPanel.PAD + (icon - (float)font.getHeight()) / 2.0f, -1);
            x += (float)font.getStringWidth(text) + 5.0f;
        }
        this.resourcePanel.end();
    }

    private static final class TimerEntry {
        final String label;
        final int atSeconds;

        TimerEntry(String label, int atSeconds) {
            this.label = label;
            this.atSeconds = atSeconds;
        }
    }
}
