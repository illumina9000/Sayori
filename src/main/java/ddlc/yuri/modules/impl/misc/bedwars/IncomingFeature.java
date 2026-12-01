package ddlc.yuri.modules.impl.misc.bedwars;

import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.modules.impl.misc.BedWarsUtilsModule;
import ddlc.yuri.modules.impl.misc.IgnoreTeamModule;
import ddlc.yuri.modules.impl.misc.IgnoreTeamModule.TeamColor;
import ddlc.yuri.utils.bedwars.BedWarsTeams;
import ddlc.yuri.utils.bedwars.HudPanel;
import ddlc.yuri.utils.bedwars.WorldRender;
import ddlc.yuri.utils.misc.IMinecraft;
import ddlc.yuri.utils.player.ProjectileSim;
import java.awt.Color;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;

/**
 * Warns when enemies head for your bed. Every non-teammate near the bed is tracked, but only
 * confirmed enemies (BedWarsTeams) alert; a player whose team shows up late alerts as soon as it
 * is confirmed if they are still approaching. Also: bed break alarm and pearl / bridge egg alerts.
 *
 * A teammate's team data is briefly wrong while they respawn (at your base, inside the danger radius),
 * so anyone seen on our team once this game is remembered as a teammate, and an enemy verdict has to
 * hold for CONFIRM_TICKS in a row before it can alert.
 */
public final class IncomingFeature
implements IMinecraft {
    private static final int WINDOW = 10;
    private static final int CONFIRM_TICKS = 20;
    private static final double HEADING_COS = Math.cos(Math.toRadians(35.0));
    private final BedWarsUtilsModule m;
    private final HudPanel panel;
    private final Map<String, Track> tracks = new HashMap<String, Track>();
    private final Map<Integer, Long> breakCooldown = new HashMap<Integer, Long>();
    private final Set<String> teammates = new HashSet<String>();
    private BlockPos bed;
    private double bedX;
    private double bedY;
    private double bedZ;
    private boolean bedGone;
    private int ticks;

    public IncomingFeature(BedWarsUtilsModule m) {
        this.m = m;
        this.panel = new HudPanel("BedWarsIncoming", HudPanel.Anchor.CENTER, 30.0f);
        m.registerPanel(this.panel);
    }

    public void reset() {
        this.bed = null;
        this.bedGone = false;
        this.tracks.clear();
        this.breakCooldown.clear();
        this.teammates.clear();
        this.ticks = 0;
    }

    public void onGameStart() {
        this.reset();
    }

    public void tick() {
        ++this.ticks;
        if (!this.m.incoming.getValue().booleanValue()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (this.bed == null && !this.bedGone && this.ticks % 20 == 1 && now - this.m.getGameStartTime() < 60000L) {
            this.findBed();
        }
        if (this.bed == null) {
            return;
        }
        if (this.ticks % 20 == 0 && mc.theWorld.isBlockLoaded(this.bed) && mc.theWorld.getBlockState(this.bed).getBlock() != Blocks.bed) {
            this.bed = null;
            this.bedGone = true;
            this.tracks.clear();
            return;
        }
        double warnRadius = this.m.warnRadius.getValue();
        double dangerRadius = this.m.dangerRadius.getValue();
        double minSpeed = this.m.approachSpeed.getValue();
        long confirmMs = this.m.confirmTime.getValue().longValue();
        long cooldownMs = (long)(this.m.incomingCooldown.getValue() * 1000.0);
        List<Track> warn = new ArrayList<Track>();
        List<Track> danger = new ArrayList<Track>();
        Set<String> present = new HashSet<String>();
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            this.rememberTeammate(player);
            if (!BedWarsTeams.isCandidate(player) || this.isKnownTeammate(player)) continue;
            String key = player.getName().toLowerCase();
            double distance = this.horizontal(player.posX, player.posZ);
            if (distance > warnRadius + 16.0) continue;
            present.add(key);
            Track track = this.tracks.computeIfAbsent(key, k -> new Track(player.getName()));
            track.history.addLast(new double[]{player.posX, player.posZ});
            while (track.history.size() > WINDOW + 1) {
                track.history.removeFirst();
            }
            track.distance = distance;
            if (track.history.size() > WINDOW) {
                double[] old = track.history.peekFirst();
                track.speed = (this.horizontal(old[0], old[1]) - distance) / ((double)WINDOW / 20.0);
                double mx = player.posX - old[0];
                double mz = player.posZ - old[1];
                double moved = Math.hypot(mx, mz);
                double tx = this.bedX - player.posX;
                double tz = this.bedZ - player.posZ;
                double heading = moved < 1.0E-6 || distance < 1.0E-6 ? -1.0 : (mx * tx + mz * tz) / (moved * distance);
                if (track.speed >= minSpeed && moved >= 0.3 && heading >= HEADING_COS) {
                    ++track.approachTicks;
                    track.grace = 6;
                    track.lastApproach = now;
                } else if (track.grace > 0) {
                    --track.grace;
                } else {
                    track.approachTicks = 0;
                }
            }
            if (distance > dangerRadius + 5.0) {
                track.dangerWarned = false;
            }
            // innocent until proven guilty: keep tracking, alert only once the team is confirmed
            track.confirmed = BedWarsTeams.isConfirmedEnemy(player);
            track.confirmedTicks = track.confirmed ? track.confirmedTicks + 1 : 0;
            if (track.confirmedTicks < CONFIRM_TICKS) continue;
            if (distance <= dangerRadius && !track.dangerWarned) {
                track.dangerWarned = true;
                track.lastWarn = now;
                danger.add(track);
                continue;
            }
            if (!track.approaching(confirmMs) || distance > warnRadius || now - track.lastWarn < cooldownMs) continue;
            track.lastWarn = now;
            warn.add(track);
        }
        this.tracks.keySet().retainAll(present);
        if (!danger.isEmpty()) {
            StringBuilder names = new StringBuilder();
            for (Track track : danger) {
                if (names.length() > 0) {
                    names.append("§7, ");
                }
                names.append(this.m.display(track.name)).append(" §7").append(Math.round(track.distance)).append("m");
            }
            this.m.notify("§c§lDanger: " + names + " §cfrom your bed!");
            if (this.m.incomingSound.getValue().booleanValue()) {
                this.m.sound("random.anvil_land", 1.0f);
            }
        }
        if (!warn.isEmpty()) {
            if (warn.size() == 1) {
                Track track = warn.get(0);
                this.m.notify("§eIncoming: " + this.m.display(track.name) + " §7· " + Math.round(track.distance) + "m" + track.eta());
            } else {
                StringBuilder names = new StringBuilder();
                for (Track track : warn) {
                    if (names.length() > 0) {
                        names.append("§7, ");
                    }
                    names.append(this.m.display(track.name));
                }
                this.m.notify("§e" + warn.size() + " incoming: " + names);
            }
            if (this.m.incomingSound.getValue().booleanValue()) {
                this.m.sound("note.pling", 0.7f);
            }
        }
    }

    /** Hypixel never moves anyone between teams mid-game, so one sighting on our team is enough. */
    private void rememberTeammate(EntityPlayer player) {
        if (player == null || player == mc.thePlayer || !BedWarsTeams.ignoreTeamEnabled()) {
            return;
        }
        TeamColor mine = BedWarsTeams.ownTeam();
        if (IgnoreTeamModule.isTeammate(player) || mine != null && mine == BedWarsTeams.teamOf(player)) {
            this.teammates.add(player.getName().toLowerCase());
        }
    }

    private boolean isKnownTeammate(EntityPlayer player) {
        return BedWarsTeams.ignoreTeamEnabled() && this.teammates.contains(player.getName().toLowerCase());
    }

    private double horizontal(double x, double z) {
        return Math.hypot(x - this.bedX, z - this.bedZ);
    }

    /** Own bed = nearest bed to where you spawned (centre between its two halves). */
    private void findBed() {
        BlockPos origin = new BlockPos(mc.thePlayer);
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -20; dx <= 20; ++dx) {
            for (int dz = -20; dz <= 20; ++dz) {
                for (int dy = -8; dy <= 8; ++dy) {
                    BlockPos pos = origin.add(dx, dy, dz);
                    if (mc.theWorld.getBlockState(pos).getBlock() != Blocks.bed) continue;
                    double distance = pos.distanceSq(origin);
                    if (distance >= bestDistance) continue;
                    bestDistance = distance;
                    best = pos;
                }
            }
        }
        if (best == null) {
            return;
        }
        this.bed = best;
        this.bedX = (double)best.getX() + 0.5;
        this.bedY = (double)best.getY() + 0.5;
        this.bedZ = (double)best.getZ() + 0.5;
        for (BlockPos other : new BlockPos[]{best.north(), best.south(), best.east(), best.west()}) {
            if (mc.theWorld.getBlockState(other).getBlock() != Blocks.bed) continue;
            this.bedX = ((double)best.getX() + (double)other.getX()) / 2.0 + 0.5;
            this.bedZ = ((double)best.getZ() + (double)other.getZ()) / 2.0 + 0.5;
            break;
        }
    }

    /** S25: somebody's dig progress on a block (only sent while you are within 32 blocks of it). */
    public void onBreakAnim(int breakerId, BlockPos pos, int progress) {
        if (!this.m.incoming.getValue().booleanValue() || !this.m.bedBreakAlarm.getValue().booleanValue() || this.bed == null || mc.theWorld == null) {
            return;
        }
        if (progress < 0 || progress > 9 || breakerId == mc.thePlayer.getEntityId()) {
            return;
        }
        double dx = (double)pos.getX() + 0.5 - this.bedX;
        double dy = (double)pos.getY() + 0.5 - this.bedY;
        double dz = (double)pos.getZ() + 0.5 - this.bedZ;
        if (dx * dx + dy * dy + dz * dz > 20.25) {
            return;
        }
        Entity entity = mc.theWorld.getEntityByID(breakerId);
        if (!(entity instanceof EntityPlayer) || IgnoreTeamModule.isTeammate((EntityPlayer)entity) || this.isKnownTeammate((EntityPlayer)entity)) {
            return;
        }
        EntityPlayer player = (EntityPlayer)entity;
        boolean isBed = mc.theWorld.getBlockState(pos).getBlock() == Blocks.bed;
        // teammates dig through their own defense, so defense blocks need a confirmed enemy
        if (!isBed && !BedWarsTeams.isConfirmedEnemy(player)) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = this.breakCooldown.get(breakerId);
        if (last != null && now - last < 3000L) {
            return;
        }
        this.breakCooldown.put(breakerId, now);
        this.m.notify(isBed ? "§c§lBED! " + this.m.display(player.getName()) + " §cis breaking your bed!" : "§c" + this.m.display(player.getName()) + " §7is breaking your bed defense");
        this.m.sound("random.anvil_land", 1.0f);
    }

    /** Thrown pearl (65) or bridge egg (62) attributed to `thrower`; alert if it heads for your base. */
    public void onThrow(int type, EntityPlayer thrower, double x, double y, double z, double mx, double my, double mz) {
        if (type != 65 && type != 62 || thrower == null || thrower == mc.thePlayer || this.bed == null) {
            return;
        }
        if (!this.m.incoming.getValue().booleanValue() || !this.m.throwAlert.getValue().booleanValue() || this.isKnownTeammate(thrower) || !BedWarsTeams.isConfirmedEnemy(thrower)) {
            return;
        }
        ProjectileSim.Result result = ProjectileSim.simulate(x, y, z, mx, my, mz, ProjectileSim.THROWABLE, 300, thrower, false);
        if (type == 65) {
            Vec3 landing = result.landing != null ? result.landing : (result.points.isEmpty() ? null : result.points.get(result.points.size() - 1));
            if (landing == null) {
                return;
            }
            double distance = this.horizontal(landing.xCoord, landing.zCoord);
            if (distance > 12.0) {
                return;
            }
            this.m.notify("§dPearl: " + this.m.display(thrower.getName()) + " §7pearled toward your base (~" + Math.round(distance) + "m from bed)");
        } else {
            double closest = Double.MAX_VALUE;
            for (Vec3 point : result.points) {
                closest = Math.min(closest, this.horizontal(point.xCoord, point.zCoord));
            }
            if (closest > 15.0) {
                return;
            }
            this.m.notify("§eBridge egg: " + this.m.display(thrower.getName()) + " §7is bridging toward your base");
        }
        if (this.m.incomingSound.getValue().booleanValue()) {
            this.m.sound("note.pling", 0.7f);
        }
    }

    private List<Track> active() {
        List<Track> active = new ArrayList<Track>();
        if (this.bed == null) {
            return active;
        }
        long now = System.currentTimeMillis();
        long confirmMs = this.m.confirmTime.getValue().longValue();
        for (Track track : this.tracks.values()) {
            if (track.confirmedTicks < CONFIRM_TICKS || track.distance > this.m.warnRadius.getValue() || !track.approaching(confirmMs) && now - track.lastWarn > 3000L) continue;
            active.add(track);
        }
        active.sort((a, b) -> Double.compare(a.distance, b.distance));
        return active;
    }

    public void render2D() {
        if (!this.m.incoming.getValue().booleanValue() || !this.m.incomingHud.getValue().booleanValue()) {
            return;
        }
        List<Track> active = this.active();
        boolean editing = this.m.isEditingHud();
        if (active.isEmpty() && !editing) {
            return;
        }
        CustomFontRenderer font = HudPanel.font();
        CustomFontRenderer bold = HudPanel.bold();
        float line = (float)font.getHeight() + 2.0f;
        String title = "§c⚠ INCOMING";
        List<String> rows = new ArrayList<String>();
        for (Track track : active) {
            rows.add(this.m.display(track.name) + " §f" + Math.round(track.distance) + "m" + track.eta());
        }
        if (rows.isEmpty()) {
            rows.add("§7Incoming banner (drag me)");
        }
        float width = (float)bold.getStringWidth(title);
        for (String row : rows) {
            width = Math.max(width, (float)font.getStringWidth(row));
        }
        width += 2.0f * HudPanel.PAD;
        this.panel.begin(width, line * (float)(rows.size() + 1) + 2.0f * HudPanel.PAD, this.m.scale(), this.m.opacity(), 1.0f);
        bold.drawStringWithShadow(title, HudPanel.PAD, HudPanel.PAD, -1);
        float y = HudPanel.PAD + line;
        for (String row : rows) {
            font.drawStringWithShadow(row, HudPanel.PAD, y, -1);
            y += line;
        }
        this.panel.end();
    }

    public void render3D() {
        if (!this.m.incoming.getValue().booleanValue() || !this.m.bedTracer.getValue().booleanValue() || this.bed == null) {
            return;
        }
        for (Track track : this.active()) {
            EntityPlayer player = mc.theWorld.getPlayerEntityByName(track.name);
            if (player == null) continue;
            WorldRender.line(this.bedX, this.bedY, this.bedZ, player, new Color(255, 70, 70));
        }
    }

    private static final class Track {
        final String name;
        final ArrayDeque<double[]> history = new ArrayDeque<double[]>();
        double distance;
        double speed;
        int approachTicks;
        int grace;
        long lastApproach;
        long lastWarn;
        boolean dangerWarned;
        boolean confirmed;
        int confirmedTicks;

        Track(String name) {
            this.name = name;
        }

        boolean approaching(long confirmMs) {
            return this.approachTicks > 0 && (long)this.approachTicks * 50L >= confirmMs;
        }

        String eta() {
            return this.speed > 0.3 ? " §7· ETA " + Math.round(this.distance / this.speed) + "s" : "";
        }
    }
}
