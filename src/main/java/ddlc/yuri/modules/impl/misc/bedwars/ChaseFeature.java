package ddlc.yuri.modules.impl.misc.bedwars;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.modules.impl.misc.BedWarsUtilsModule;
import ddlc.yuri.utils.bedwars.BedWarsTeams;
import ddlc.yuri.utils.bedwars.BedWarsText;
import ddlc.yuri.utils.bedwars.GearTracker;
import ddlc.yuri.utils.bedwars.HudPanel;
import ddlc.yuri.utils.bedwars.StatsService;
import ddlc.yuri.utils.misc.IMinecraft;
import ddlc.yuri.utils.player.TargetUtils;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/**
 * Sticky top-right warning (not a popup) while a confirmed enemy chases you or is right behind
 * you. Card layout: ⚠ CHASING ⚠ / name / sword + boots / other items / distance.
 */
public final class ChaseFeature
implements IMinecraft {
    private static final int WINDOW = 10;
    private static final long HOLD = 1500L;
    private static final long FADE = 500L;
    private static final double TOWARD_COS = Math.cos(Math.toRadians(50.0));
    private static final double SAME_WAY_COS = Math.cos(Math.toRadians(40.0));
    private static final float ICON = 12.0f;
    private final BedWarsUtilsModule m;
    private final HudPanel panel;
    private final ArrayDeque<double[]> myHistory = new ArrayDeque<double[]>();
    private final Map<String, Chaser> chasers = new HashMap<String, Chaser>();

    public ChaseFeature(BedWarsUtilsModule m) {
        this.m = m;
        this.panel = new HudPanel("BedWarsChase", HudPanel.Anchor.RIGHT, 140.0f);
        m.registerPanel(this.panel);
    }

    public void reset() {
        this.myHistory.clear();
        this.chasers.clear();
    }

    public void tick() {
        if (!this.m.chasing.getValue().booleanValue()) {
            return;
        }
        long now = System.currentTimeMillis();
        this.myHistory.addLast(new double[]{mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ});
        while (this.myHistory.size() > WINDOW + 1) {
            this.myHistory.removeFirst();
        }
        double range = this.m.chaseRange.getValue();
        long chaseMs = this.m.chaseTime.getValue().longValue();
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            if (!BedWarsTeams.isCandidate(player)) continue;
            double distance = mc.thePlayer.getDistanceToEntity(player);
            String key = player.getName().toLowerCase();
            if (distance > range + 6.0) {
                Chaser gone = this.chasers.get(key);
                if (gone != null) {
                    gone.history.clear();
                    gone.ticks = 0;
                }
                continue;
            }
            Chaser chaser = this.chasers.computeIfAbsent(key, k -> new Chaser(player.getName()));
            chaser.history.addLast(new double[]{player.posX, player.posY, player.posZ});
            while (chaser.history.size() > WINDOW + 1) {
                chaser.history.removeFirst();
            }
            chaser.distance = distance;
            boolean following = false;
            if (chaser.history.size() > WINDOW && this.myHistory.size() > WINDOW) {
                double[] old = chaser.history.peekFirst();
                double[] myOld = this.myHistory.peekFirst();
                double mx = player.posX - old[0];
                double mz = player.posZ - old[2];
                double moved = Math.hypot(mx, mz);
                double oldDistance = Math.sqrt((old[0] - myOld[0]) * (old[0] - myOld[0]) + (old[1] - myOld[1]) * (old[1] - myOld[1]) + (old[2] - myOld[2]) * (old[2] - myOld[2]));
                double tx = mc.thePlayer.posX - player.posX;
                double tz = mc.thePlayer.posZ - player.posZ;
                double myX = mc.thePlayer.posX - myOld[0];
                double myZ = mc.thePlayer.posZ - myOld[2];
                double myMoved = Math.hypot(myX, myZ);
                boolean towardMe = ChaseFeature.cos(mx, mz, tx, tz) >= TOWARD_COS;
                boolean sameWay = myMoved >= 1.0 && ChaseFeature.cos(mx, mz, myX, myZ) >= SAME_WAY_COS;
                following = distance <= range && moved >= 1.0 && distance - oldDistance <= 0.5 && (towardMe || sameWay);
            }
            if (following) {
                ++chaser.ticks;
                chaser.grace = 6;
            } else if (chaser.grace > 0) {
                --chaser.grace;
            } else {
                chaser.ticks = 0;
            }
            if (!BedWarsTeams.isConfirmedEnemy(player)) continue;
            boolean chasing = chaser.ticks > 0 && (long)chaser.ticks * 50L >= chaseMs;
            boolean behind = this.m.behindYou.getValue() != false && distance <= this.m.behindRange.getValue() && TargetUtils.yawDistance(player) > 110.0f;
            if (!chasing && !behind) continue;
            if (now - chaser.lastActive > HOLD + FADE && this.m.chaseSound.getValue().booleanValue()) {
                this.m.sound("note.bass", 0.6f);
            }
            chaser.lastActive = now;
            chaser.behind = behind && !chasing;
        }
        Iterator<Chaser> iterator = this.chasers.values().iterator();
        while (iterator.hasNext()) {
            Chaser chaser = iterator.next();
            if (!chaser.history.isEmpty() || now - chaser.lastActive <= HOLD + FADE) continue;
            iterator.remove();
        }
    }

    private static double cos(double ax, double az, double bx, double bz) {
        double length = Math.hypot(ax, az) * Math.hypot(bx, bz);
        return length < 1.0E-6 ? -1.0 : (ax * bx + az * bz) / length;
    }

    public void render2D() {
        if (!this.m.chasing.getValue().booleanValue()) {
            return;
        }
        long now = System.currentTimeMillis();
        List<Card> cards = new ArrayList<Card>();
        List<Chaser> shown = new ArrayList<Chaser>();
        for (Chaser chaser : this.chasers.values()) {
            if (now - chaser.lastActive >= HOLD + FADE || mc.theWorld.getPlayerEntityByName(chaser.name) == null) continue;
            shown.add(chaser);
        }
        shown.sort((a, b) -> Double.compare(a.distance, b.distance));
        for (int i = 0; i < Math.min(shown.size(), this.m.maxChasers.getValue().intValue()); ++i) {
            Chaser chaser = shown.get(i);
            long since = now - chaser.lastActive;
            float alpha = since < HOLD ? 1.0f : 1.0f - (float)(since - HOLD) / (float)FADE;
            cards.add(this.card(chaser, mc.theWorld.getPlayerEntityByName(chaser.name), alpha));
        }
        if (cards.isEmpty()) {
            if (!this.m.isEditingHud()) {
                return;
            }
            cards.add(ChaseFeature.sample());
        }
        CustomFontRenderer font = HudPanel.font();
        CustomFontRenderer bold = HudPanel.bold();
        float line = (float)font.getHeight() + 2.0f;
        float iconLine = ICON + 2.0f;
        float width = 0.0f;
        float height = 0.0f;
        float alpha = 0.0f;
        for (Card card : cards) {
            width = Math.max(width, card.width(font, bold));
            height += card.height(line, iconLine);
            alpha = Math.max(alpha, card.alpha);
        }
        height += 6.0f * (float)(cards.size() - 1);
        width = Math.max(80.0f, width) + 2.0f * HudPanel.PAD;
        this.panel.begin(width, height + 2.0f * HudPanel.PAD, this.m.scale(), this.m.opacity(), alpha);
        float y = HudPanel.PAD;
        for (Card card : cards) {
            int white = HudPanel.alpha(0xFFFFFF, card.alpha);
            bold.drawStringWithShadow(card.title, HudPanel.PAD, y, white);
            y += line;
            font.drawStringWithShadow(card.name, HudPanel.PAD, y, white);
            y += line;
            float x = HudPanel.PAD;
            x = ChaseFeature.icon(font, card.sword, x, y, white);
            ChaseFeature.icon(font, card.boots, x + 2.0f, y, white);
            y += iconLine;
            if (!card.items.isEmpty()) {
                x = HudPanel.PAD;
                for (int i = 0; i < card.items.size(); ++i) {
                    HudPanel.item(card.items.get(i), x, y, ICON);
                    x += ICON + 1.0f;
                    String count = card.counts.get(i);
                    if (!count.isEmpty()) {
                        font.drawStringWithShadow(count, x, y + (ICON - (float)font.getHeight()) / 2.0f, white);
                        x += (float)font.getStringWidth(count);
                    }
                    x += 4.0f;
                }
                y += iconLine;
            }
            font.drawStringWithShadow(card.distance, HudPanel.PAD, y, white);
            y += line + 6.0f;
        }
        this.panel.end();
    }

    /** Item icon, or a "?" when we have never seen it. Returns the x after it. */
    private static float icon(CustomFontRenderer font, ItemStack stack, float x, float y, int color) {
        if (stack == null) {
            font.drawStringWithShadow("§7?", x + 3.0f, y + (ICON - (float)font.getHeight()) / 2.0f, color);
            return x + ICON;
        }
        HudPanel.item(stack, x, y, ICON);
        return x + ICON;
    }

    private Card card(Chaser chaser, EntityPlayer player, float alpha) {
        Card card = new Card();
        card.alpha = alpha;
        card.title = chaser.behind ? "§c⚠ BEHIND YOU ⚠" : "§c⚠ CHASING ⚠";
        StringBuilder name = new StringBuilder(this.m.display(chaser.name));
        if (this.m.chaseHealth.getValue().booleanValue()) {
            float health = player.getHealth() + player.getAbsorptionAmount();
            String color = health > 14.0f ? "§a" : (health > 8.0f ? "§e" : "§c");
            name.append(" ").append(color).append(Math.round(health)).append("§c❤");
        }
        StatsService.PlayerStats stats = StatsService.stats(chaser.name);
        if (this.m.chaseFkdr.getValue().booleanValue() && stats != null) {
            name.append(" §7· ").append(BedWarsText.colored(stats.fkdr(this.m.statModeName())));
        }
        card.name = name.toString();
        GearTracker.Gear gear = this.m.gear().get(chaser.name);
        ItemStack held = player.getHeldItem();
        card.sword = gear != null && gear.sword != null ? gear.sword : (held != null && held.getItem() instanceof net.minecraft.item.ItemSword ? held : null);
        ItemStack boots = player.getCurrentArmor(0);
        card.boots = boots != null ? boots : (gear == null ? null : gear.boots);
        if (gear != null) {
            for (Map.Entry<GearTracker.Kind, GearTracker.Seen> item : gear.items.entrySet()) {
                if (card.items.size() >= 8) break;
                GearTracker.Seen seen = item.getValue();
                if (!seen.held && seen.uses == 0) continue;
                card.items.add(seen.icon);
                card.counts.add(seen.uses > 0 ? "x" + seen.uses : "");
            }
        }
        card.distance = "§f" + Math.round(chaser.distance) + "m away";
        return card;
    }

    /** What the panel looks like, for positioning it in the chat screen. */
    private static Card sample() {
        Card card = new Card();
        card.alpha = 1.0f;
        card.title = "§c⚠ CHASING ⚠";
        card.name = "§9Player123";
        card.sword = new ItemStack(Items.iron_sword);
        card.boots = new ItemStack(Items.iron_boots);
        card.items.add(new ItemStack(Items.golden_apple));
        card.counts.add("x3");
        card.items.add(new ItemStack(Items.spawn_egg));
        card.counts.add("x2");
        card.distance = "§f15m away";
        return card;
    }

    private static final class Chaser {
        final String name;
        final ArrayDeque<double[]> history = new ArrayDeque<double[]>();
        double distance;
        int ticks;
        int grace;
        long lastActive;
        boolean behind;

        Chaser(String name) {
            this.name = name;
        }
    }

    private static final class Card {
        String title;
        String name;
        ItemStack sword;
        ItemStack boots;
        final List<ItemStack> items = new ArrayList<ItemStack>();
        final List<String> counts = new ArrayList<String>();
        String distance;
        float alpha;

        float width(CustomFontRenderer font, CustomFontRenderer bold) {
            float width = Math.max((float)bold.getStringWidth(this.title), (float)font.getStringWidth(this.name));
            width = Math.max(width, 2.0f * ICON + 2.0f);
            float items = 0.0f;
            for (String count : this.counts) {
                items += ICON + 1.0f + (float)font.getStringWidth(count) + 4.0f;
            }
            width = Math.max(width, items);
            return Math.max(width, (float)font.getStringWidth(this.distance));
        }

        float height(float line, float iconLine) {
            return line * 3.0f + iconLine * (float)(this.items.isEmpty() ? 1 : 2);
        }
    }
}
