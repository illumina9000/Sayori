package ddlc.yuri.modules.impl.misc.bedwars;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.modules.impl.misc.BedWarsUtilsModule;
import ddlc.yuri.utils.bedwars.BedWarsTeams;
import ddlc.yuri.utils.bedwars.GearTracker;
import ddlc.yuri.utils.bedwars.HudPanel;
import ddlc.yuri.utils.bedwars.StatsService;
import ddlc.yuri.utils.misc.IMinecraft;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

/** Gear Display panel, plus the gear-upgrade and invisibility alerts. */
public final class GearFeature
implements IMinecraft {
    private static final float ICON = 11.0f;
    private static final String[] SWORDS = new String[]{"Wood", "Stone", "Iron", "Diamond"};
    private static final String[] ARMORS = new String[]{"None", "Leather", "Chain", "Iron", "Diamond"};
    private final BedWarsUtilsModule m;
    private final HudPanel panel;
    private final Map<String, Integer> swordNotified = new HashMap<String, Integer>();
    private final Map<String, Integer> armorNotified = new HashMap<String, Integer>();
    private final Set<String> invisNotified = new HashSet<String>();

    public GearFeature(BedWarsUtilsModule m) {
        this.m = m;
        this.panel = new HudPanel("BedWarsGear", HudPanel.Anchor.LEFT, 120.0f);
        m.registerPanel(this.panel);
    }

    public void reset() {
        this.swordNotified.clear();
        this.armorNotified.clear();
        this.invisNotified.clear();
    }

    public void tick() {
        if (!this.m.isGameStarted() || !this.m.alerts.getValue().booleanValue()) {
            return;
        }
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            if (!BedWarsTeams.isCandidate(player)) continue;
            String key = player.getName().toLowerCase();
            ItemStack held = player.getHeldItem();
            if (this.m.swords.getValue().booleanValue() && held != null && held.getItem() instanceof ItemSword) {
                int tier = GearTracker.swordTier((ItemSword)held.getItem());
                int previous = this.swordNotified.getOrDefault(key, 0);
                if (tier == 0) {
                    // back to wood = died and lost it; alert again on the next buy
                    this.swordNotified.put(key, 0);
                } else if (tier > previous) {
                    this.swordNotified.put(key, tier);
                    if (tier >= 2 || this.m.includeStone.getValue().booleanValue()) {
                        this.m.notify(this.m.display(player.getName()) + " §f→ §b" + SWORDS[tier] + " Sword");
                    }
                }
            }
            if (this.m.armor.getValue().booleanValue()) {
                int tier = 0;
                for (int slot = 0; slot < 4; ++slot) {
                    ItemStack piece = player.getCurrentArmor(slot);
                    if (piece == null || !(piece.getItem() instanceof ItemArmor)) continue;
                    tier = Math.max(tier, GearTracker.armorTier((ItemArmor)piece.getItem()));
                }
                if (tier >= 2 && tier > this.armorNotified.getOrDefault(key, 0)) {
                    this.armorNotified.put(key, tier);
                    this.m.notify(this.m.display(player.getName()) + " §f→ §d" + ARMORS[tier] + " Armor");
                }
            }
            if (!this.m.invisAlert.getValue().booleanValue()) continue;
            if (!player.isInvisible()) {
                this.invisNotified.remove(key);
                continue;
            }
            double distance = mc.thePlayer.getDistanceToEntity(player);
            if (distance > this.m.invisRange.getValue() || !BedWarsTeams.isConfirmedEnemy(player) || !this.invisNotified.add(key)) continue;
            this.m.notify(this.m.display(player.getName()) + " §5went invisible §f(" + Math.round(distance) + "m)");
            this.m.sound("note.bass", 0.8f);
        }
    }

    public void render2D() {
        if (!this.m.gearDisplay.getValue().booleanValue()) {
            return;
        }
        boolean editing = this.m.isEditingHud();
        if (!this.m.isGameStarted() && !editing) {
            return;
        }
        double radius = this.m.gearRadius.getValue();
        List<Row> rows = new ArrayList<Row>();
        for (EntityPlayer player : !this.m.isGameStarted() ? new ArrayList<EntityPlayer>() : mc.theWorld.playerEntities) {
            double distance = mc.thePlayer.getDistanceToEntity(player);
            if (!BedWarsTeams.isCandidate(player) || distance > radius) continue;
            rows.add(this.row(player, distance));
        }
        if (rows.isEmpty() && !editing) {
            return;
        }
        if (this.m.gearSort.getValue() == BedWarsUtilsModule.GearSort.THREAT) {
            rows.sort((a, b) -> Double.compare(b.threat, a.threat));
        } else {
            rows.sort((a, b) -> Double.compare(a.distance, b.distance));
        }
        while (rows.size() > this.m.gearRows.getValue().intValue()) {
            rows.remove(rows.size() - 1);
        }
        CustomFontRenderer font = HudPanel.font();
        CustomFontRenderer bold = HudPanel.bold();
        float line = Math.max((float)font.getHeight(), ICON) + 2.0f;
        String title = "Gear";
        if (rows.isEmpty()) {
            Row sample = new Row();
            sample.name = "§7Gear panel (drag me)";
            sample.distanceText = "";
            rows.add(sample);
        }
        float nameWidth = 0.0f;
        float gearWidth = 0.0f;
        for (Row row : rows) {
            nameWidth = Math.max(nameWidth, (float)font.getStringWidth(row.name + " " + row.distanceText));
            gearWidth = Math.max(gearWidth, row.gearWidth(font));
        }
        float width = Math.max((float)bold.getStringWidth(title), nameWidth + 6.0f + gearWidth) + 2.0f * HudPanel.PAD;
        this.panel.begin(width, line * (float)(rows.size() + 1) + 2.0f * HudPanel.PAD, this.m.scale(), this.m.opacity(), 1.0f);
        bold.drawStringWithShadow(title, HudPanel.PAD, HudPanel.PAD, -1);
        float y = HudPanel.PAD + line;
        float textOffset = (line - 2.0f - (float)font.getHeight()) / 2.0f;
        for (Row row : rows) {
            font.drawStringWithShadow(row.name + " " + row.distanceText, HudPanel.PAD, y + textOffset, -1);
            float x = HudPanel.PAD + nameWidth + 6.0f;
            for (int i = 0; i < row.icons.size(); ++i) {
                HudPanel.item(row.icons.get(i), x, y, ICON);
                x += ICON;
                String label = row.labels.get(i);
                if (!label.isEmpty()) {
                    font.drawStringWithShadow(label, x, y + textOffset, -1);
                    x += (float)font.getStringWidth(label);
                }
                x += 3.0f;
            }
            y += line;
        }
        this.panel.end();
    }

    private Row row(EntityPlayer player, double distance) {
        Row row = new Row();
        row.distance = distance;
        row.distanceText = "§7" + Math.round(distance) + "m";
        StringBuilder name = new StringBuilder(this.m.display(player.getName()));
        GearTracker.Gear gear = this.m.gear().get(player.getName());
        if (gear != null && gear.invisSince > 0L) {
            name.append(" §5invis ").append((System.currentTimeMillis() - gear.invisSince) / 1000L).append("s");
        }
        row.name = name.toString();
        ItemStack sword = gear != null && gear.sword != null ? gear.sword : new ItemStack(Items.wooden_sword);
        row.icons.add(sword);
        row.labels.add(gear != null && gear.sharpness > 0 ? "§bS" + gear.sharpness : "");
        ItemStack boots = player.getCurrentArmor(0) != null ? player.getCurrentArmor(0) : (gear == null ? null : gear.boots);
        if (boots != null) {
            row.icons.add(boots);
            row.labels.add(gear != null && gear.protection > 0 ? "§aP" + gear.protection : "");
        }
        if (gear != null) {
            for (GearTracker.Seen seen : gear.items.values()) {
                boolean show = seen.held ? this.m.showSeen.getValue().booleanValue() : this.m.showInferred.getValue() != false && seen.uses > 0;
                if (!show) continue;
                row.icons.add(seen.icon);
                row.labels.add(this.m.showCounts.getValue() != false && seen.uses > 0 ? "§fx" + seen.uses : "");
            }
        }
        StatsService.PlayerStats stats = StatsService.stats(player.getName());
        int swordTier = gear == null ? 0 : Math.max(0, gear.swordTier);
        int armorTier = gear == null ? 0 : gear.armorTier;
        row.threat = (double)(swordTier * 2 + armorTier * 2) + (gear == null ? 0.0 : (double)(gear.sharpness + gear.protection)) + (stats == null ? 0.0 : Math.min(10.0, stats.fkdr(this.m.statModeName())));
        return row;
    }

    private static final class Row {
        String name;
        String distanceText;
        double distance;
        double threat;
        final List<ItemStack> icons = new ArrayList<ItemStack>();
        final List<String> labels = new ArrayList<String>();

        float gearWidth(CustomFontRenderer font) {
            float width = 0.0f;
            for (String label : this.labels) {
                width += ICON + (float)font.getStringWidth(label) + 3.0f;
            }
            return width;
        }
    }
}
