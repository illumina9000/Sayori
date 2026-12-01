package ddlc.yuri.modules.impl.misc;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.PacketReceivedEvent;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.events.impl.render.Render3DEvent;
import ddlc.yuri.api.events.impl.render.Shader2DEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.commands.impl.StatsCommand;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.DescriptorProperty;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.api.properties.impl.Representation;
import ddlc.yuri.managers.impl.CommandManager;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.modules.impl.misc.IgnoreTeamModule.TeamColor;
import ddlc.yuri.modules.impl.misc.bedwars.AlertsFeature;
import ddlc.yuri.modules.impl.misc.bedwars.ChaseFeature;
import ddlc.yuri.modules.impl.misc.bedwars.GearFeature;
import ddlc.yuri.modules.impl.misc.bedwars.IncomingFeature;
import ddlc.yuri.modules.impl.misc.bedwars.StatsFeature;
import ddlc.yuri.utils.bedwars.BedWarsTeams;
import ddlc.yuri.utils.bedwars.BedWarsText;
import ddlc.yuri.utils.bedwars.GearTracker;
import ddlc.yuri.utils.bedwars.HudPanel;
import ddlc.yuri.utils.bedwars.StatsService;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.network.play.server.S0EPacketSpawnObject;
import net.minecraft.network.play.server.S0FPacketSpawnMob;
import net.minecraft.network.play.server.S25PacketBlockBreakAnim;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StringUtils;

/**
 * Bed Wars helper. The original 1.3.1 features (walk to gen, event timers, sweat and gear
 * popups) are kept; the rest is split into sections, each with its own switch, whose logic lives
 * in modules/impl/misc/bedwars/*Feature.
 */
@ModuleInfo(label="Bed Wars Utils", description="Utility module for BedWars", category=ModuleCategory.MISC)
public class BedWarsUtilsModule
extends Module {
    // ---- General
    public final DescriptorProperty generalHeader = new DescriptorProperty("GENERAL", 2, 2);
    public final Property<Boolean> walkToGen = new Property<Boolean>("Walk To Gen", true);
    public final Property<Boolean> autoLocraw = new Property<Boolean>("Auto /locraw", true);
    public final Property<Boolean> showStars = new Property<Boolean>("Show Stars", true);
    public final NumberProperty panelScale = new NumberProperty("Panel Scale", 1.0, 0.5, 2.0, 0.05);
    public final NumberProperty panelOpacity = new NumberProperty("Panel Opacity", 140.0, 0.0, 255.0, 1.0);
    // ---- Stats
    public final DescriptorProperty statsHeader = new DescriptorProperty("STATS", 6, 2);
    public final Property<Boolean> stats = new Property<Boolean>("Enable Stats", true);
    public final ModeProperty<StatMode> statMode = new ModeProperty<StatMode>("Stat Mode", StatMode.AUTO, this.stats::getValue);
    public final ModeProperty<StatsService.Stat> panelStat = new ModeProperty<StatsService.Stat>("Panel Stat", StatsService.Stat.FKDR, this.stats::getValue);
    public final Property<Boolean> notifySweats = new Property<Boolean>("Notify Sweats", true, this.stats::getValue);
    public final NumberProperty sweatThreshold = new NumberProperty("FKDR Threshold", 2.0, 0.5, 10.0, 0.1, () -> this.stats.getValue() && this.notifySweats.getValue());
    public final Property<Boolean> rankSweats = new Property<Boolean>("Rank Sweats", false, this.stats::getValue);
    public final Property<Boolean> teamPanel = new Property<Boolean>("Team Panel", true, this.stats::getValue);
    public final ModeProperty<TeamMetric> teamMetric = new ModeProperty<TeamMetric>("Team Metric", TeamMetric.AVERAGE, () -> this.stats.getValue() && this.teamPanel.getValue());
    public final Property<Boolean> showPlayers = new Property<Boolean>("Show Players", false, () -> this.stats.getValue() && this.teamPanel.getValue());
    public final Property<Boolean> ignoreNicks = new Property<Boolean>("Ignore Nicks", true, () -> this.stats.getValue() && this.teamPanel.getValue());
    public final Property<Boolean> teamUpgrades = new Property<Boolean>("Team Upgrades", true, () -> this.stats.getValue() && this.teamPanel.getValue());
    public final Property<Boolean> fkdrTags = new Property<Boolean>("FKDR Tags", true, this.stats::getValue);
    public final Property<Boolean> nickMarker = new Property<Boolean>("Nick Marker", true, this.stats::getValue);
    public final Property<Boolean> chatSummary = new Property<Boolean>("Chat Summary", true, this.stats::getValue);
    public final Property<Boolean> preGameScan = new Property<Boolean>("Pre-game Scan", true, this.stats::getValue);
    public final Property<Boolean> dodgeAlert = new Property<Boolean>("Dodge Alert", true, this.stats::getValue);
    public final NumberProperty dodgeAverage = new NumberProperty("Dodge Average", 2.0, 0.5, 10.0, 0.1, () -> this.stats.getValue() && this.dodgeAlert.getValue());
    public final NumberProperty dodgePlayer = new NumberProperty("Dodge Player", 6.0, 1.0, 30.0, 0.5, () -> this.stats.getValue() && this.dodgeAlert.getValue());
    // ---- Incoming
    public final DescriptorProperty incomingHeader = new DescriptorProperty("INCOMING", 6, 2);
    public final Property<Boolean> incoming = new Property<Boolean>("Enable Incoming", true);
    public final NumberProperty warnRadius = new NumberProperty("Warn Radius", 60.0, 20.0, 120.0, 1.0, this.incoming::getValue, Representation.DISTANCE);
    public final NumberProperty dangerRadius = new NumberProperty("Danger Radius", 15.0, 5.0, 40.0, 1.0, this.incoming::getValue, Representation.DISTANCE);
    public final NumberProperty approachSpeed = new NumberProperty("Min Approach Speed", 1.5, 0.5, 6.0, 0.1, this.incoming::getValue);
    public final NumberProperty confirmTime = new NumberProperty("Confirm Time", 750.0, 0.0, 3000.0, 50.0, this.incoming::getValue, Representation.MILLISECONDS);
    public final NumberProperty incomingCooldown = new NumberProperty("Incoming Cooldown", 15.0, 3.0, 60.0, 1.0, this.incoming::getValue);
    public final Property<Boolean> incomingSound = new Property<Boolean>("Incoming Sound", true, this.incoming::getValue);
    public final Property<Boolean> incomingHud = new Property<Boolean>("Incoming HUD", true, this.incoming::getValue);
    public final Property<Boolean> bedTracer = new Property<Boolean>("Bed Tracer", false, this.incoming::getValue);
    public final Property<Boolean> bedBreakAlarm = new Property<Boolean>("Bed Break Alarm", true, this.incoming::getValue);
    public final Property<Boolean> throwAlert = new Property<Boolean>("Pearl / Egg Alert", true, this.incoming::getValue);
    // ---- Chasing
    public final DescriptorProperty chaseHeader = new DescriptorProperty("CHASING", 6, 2);
    public final Property<Boolean> chasing = new Property<Boolean>("Enable Chasing", true);
    public final NumberProperty chaseRange = new NumberProperty("Chase Range", 10.0, 4.0, 24.0, 0.5, this.chasing::getValue, Representation.DISTANCE);
    public final NumberProperty chaseTime = new NumberProperty("Chase Time", 1000.0, 200.0, 3000.0, 50.0, this.chasing::getValue, Representation.MILLISECONDS);
    public final Property<Boolean> behindYou = new Property<Boolean>("Behind You", true, this.chasing::getValue);
    public final NumberProperty behindRange = new NumberProperty("Behind Range", 4.0, 2.0, 8.0, 0.5, () -> this.chasing.getValue() && this.behindYou.getValue(), Representation.DISTANCE);
    public final Property<Boolean> chaseHealth = new Property<Boolean>("Show Health", true, this.chasing::getValue);
    public final Property<Boolean> chaseFkdr = new Property<Boolean>("Show FKDR", true, this.chasing::getValue);
    public final NumberProperty maxChasers = new NumberProperty("Max Chasers", 3.0, 1.0, 5.0, 1.0, this.chasing::getValue, Representation.INT);
    public final Property<Boolean> chaseSound = new Property<Boolean>("Chase Sound", true, this.chasing::getValue);
    // ---- Gear Display
    public final DescriptorProperty gearHeader = new DescriptorProperty("GEAR DISPLAY", 6, 2);
    public final Property<Boolean> gearDisplay = new Property<Boolean>("Enable Gear Display", true);
    public final NumberProperty gearRadius = new NumberProperty("Gear Radius", 30.0, 5.0, 100.0, 1.0, this.gearDisplay::getValue, Representation.DISTANCE);
    public final ModeProperty<GearSort> gearSort = new ModeProperty<GearSort>("Gear Sort", GearSort.DISTANCE, this.gearDisplay::getValue);
    public final NumberProperty gearRows = new NumberProperty("Max Rows", 6.0, 1.0, 16.0, 1.0, this.gearDisplay::getValue, Representation.INT);
    public final Property<Boolean> showSeen = new Property<Boolean>("Show Seen Items", true, this.gearDisplay::getValue);
    public final Property<Boolean> showInferred = new Property<Boolean>("Show Inferred", true, this.gearDisplay::getValue);
    public final Property<Boolean> showCounts = new Property<Boolean>("Show Counts", true, this.gearDisplay::getValue);
    // ---- Alerts
    public final DescriptorProperty alertsHeader = new DescriptorProperty("ALERTS", 6, 2);
    public final Property<Boolean> alerts = new Property<Boolean>("Enable Alerts", true);
    public final Property<Boolean> notifyEvents = new Property<Boolean>("Notify Events", true, this.alerts::getValue);
    public final Property<Boolean> upgradeTimers = new Property<Boolean>("Upgrade Timers", true, this.alerts::getValue);
    public final Property<Boolean> swords = new Property<Boolean>("Notify Sword", true, this.alerts::getValue);
    public final Property<Boolean> includeStone = new Property<Boolean>("Include Stone Swords", false, () -> this.alerts.getValue() && this.swords.getValue());
    public final Property<Boolean> armor = new Property<Boolean>("Notify Armor", true, this.alerts::getValue);
    public final Property<Boolean> killStreak = new Property<Boolean>("Kill Streak Alert", true, this.alerts::getValue);
    public final NumberProperty streakSize = new NumberProperty("Streak Size", 3.0, 2.0, 10.0, 1.0, () -> this.alerts.getValue() && this.killStreak.getValue(), Representation.INT);
    public final Property<Boolean> topKiller = new Property<Boolean>("Top Killer", true, this.alerts::getValue);
    public final Property<Boolean> invisAlert = new Property<Boolean>("Invisibility Alert", true, this.alerts::getValue);
    public final NumberProperty invisRange = new NumberProperty("Invis Range", 20.0, 5.0, 60.0, 1.0, () -> this.alerts.getValue() && this.invisAlert.getValue(), Representation.DISTANCE);
    public final Property<Boolean> resourceCounter = new Property<Boolean>("Resource Counter", true, this.alerts::getValue);

    private static final int MAX_WALK_TICKS = 400;
    // sidebar lines, colour stripped: "G Green: ✓ YOU", "B Blue: ✗", "Y Yellow: 2" / "Diamond II in 0:04"
    private static final Pattern TEAM_LINE = Pattern.compile("(?:^|\\s)[A-Z] (?:Red|Blue|Green|Yellow|Aqua|White|Pink|Gray|Grey): ");
    private static final Pattern PLAYERS = Pattern.compile("^Players: \\d+/(\\d+)");
    private static final Pattern COUNTDOWN = Pattern.compile("(Diamond III|Diamond II|Emerald III|Emerald II|Bed Gone|Bed Destruction|Sudden Death|Game End) in (\\d+):(\\d{2})", Pattern.CASE_INSENSITIVE);
    private static BedWarsUtilsModule instance;
    // panels must exist before the features, whose constructors register theirs
    private final List<HudPanel> panels = new ArrayList<HudPanel>();
    private final GearTracker gearTracker = new GearTracker();
    private final StatsFeature statsFeature = new StatsFeature(this);
    private final IncomingFeature incomingFeature = new IncomingFeature(this);
    private final ChaseFeature chaseFeature = new ChaseFeature(this);
    private final GearFeature gearFeature = new GearFeature(this);
    private final AlertsFeature alertsFeature = new AlertsFeature(this);
    private boolean check;
    private boolean gameStarted;
    private long gameStartTime;
    private int walkTicks;
    private int ticks;
    private boolean pregame;
    private boolean announced;
    private int notInGameReads;
    // mode sources, best first: /locraw, the pre-game sidebar "Mode:" line, team counts.
    // The first two survive the world change at game start (it used to wipe them).
    private volatile String locrawMode;
    private String lobbyMode;
    private int lobbyCapacity;
    private String detectedMode;
    private int teamLines;
    private int idleReads;
    private int worldTicks;
    private int locrawAttempts;
    private volatile long locrawSentAt;
    private volatile boolean locrawAnswered;

    public BedWarsUtilsModule() {
        instance = this;
        CommandManager.INSTANCE.addCommand(new StatsCommand());
    }

    public void registerPanel(HudPanel panel) {
        this.panels.add(panel);
    }

    @Override
    public void onEnable() {
        this.resetState();
    }

    @Override
    public void onDisable() {
        if (mc.gameSettings != null) {
            mc.gameSettings.keyBindBack.setPressed(false);
        }
        this.resetState();
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        if (mc.gameSettings != null) {
            mc.gameSettings.keyBindBack.setPressed(false);
        }
        this.resetState();
    }

    private void resetState() {
        this.check = false;
        this.gameStarted = false;
        this.gameStartTime = 0L;
        this.walkTicks = 0;
        this.ticks = 0;
        this.pregame = false;
        this.announced = false;
        this.notInGameReads = 0;
        this.detectedMode = null;
        this.teamLines = 0;
        this.idleReads = 0;
        this.worldTicks = 0;
        this.locrawAttempts = 0;
        this.locrawSentAt = 0L;
        this.locrawAnswered = false;
        this.gearTracker.reset();
        this.statsFeature.reset();
        this.incomingFeature.reset();
        this.chaseFeature.reset();
        this.gearFeature.reset();
        this.alertsFeature.reset();
    }

    @EventHook
    public void onPacketReceived(PacketReceivedEvent event) {
        if (mc.thePlayer == null) {
            return;
        }
        // netty thread: everything except the original start detection is handed to the client thread
        if (event.getPacket() instanceof S02PacketChat) {
            S02PacketChat packet = (S02PacketChat)event.getPacket();
            if (packet.getType() == 2) {
                return;
            }
            String message = StringUtils.stripColor(packet.getChatComponent().getUnformattedText()).trim();
            if (this.handleLocraw(message)) {
                event.setCancelled(true);
                return;
            }
            if (message.contains("Protect your bed and destroy the enemy beds.") || message.contains("Goodluck with your BedWars Game") || message.contains("The game has started!")) {
                mc.addScheduledTask(() -> this.startGame(true, 0L));
            }
            mc.addScheduledTask(() -> this.alertsFeature.onChat(message));
            return;
        }
        if (event.getPacket() instanceof S0EPacketSpawnObject) {
            S0EPacketSpawnObject packet = (S0EPacketSpawnObject)event.getPacket();
            int type = packet.getType();
            if (type != 63 && type != 50 && type != 65 && type != 62 && type != 61) {
                return;
            }
            double x = (double)packet.getX() / 32.0;
            double y = (double)packet.getY() / 32.0;
            double z = (double)packet.getZ() / 32.0;
            double mx = (double)packet.getSpeedX() / 8000.0;
            double my = (double)packet.getSpeedY() / 8000.0;
            double mz = (double)packet.getSpeedZ() / 8000.0;
            int data = packet.func_149009_m();
            mc.addScheduledTask(() -> this.incomingFeature.onThrow(type, this.gearTracker.onObjectSpawn(type, x, y, z, data), x, y, z, mx, my, mz));
            return;
        }
        if (event.getPacket() instanceof S0FPacketSpawnMob) {
            S0FPacketSpawnMob packet = (S0FPacketSpawnMob)event.getPacket();
            int type = packet.getEntityType();
            double x = (double)packet.getX() / 32.0;
            double y = (double)packet.getY() / 32.0;
            double z = (double)packet.getZ() / 32.0;
            mc.addScheduledTask(() -> this.gearTracker.onMobSpawn(type, x, y, z));
            return;
        }
        if (event.getPacket() instanceof S25PacketBlockBreakAnim) {
            S25PacketBlockBreakAnim packet = (S25PacketBlockBreakAnim)event.getPacket();
            mc.addScheduledTask(() -> this.incomingFeature.onBreakAnim(packet.getBreakerId(), packet.getPosition(), packet.getProgress()));
        }
    }

    /**
     * fromChat: the start message (fresh game). Otherwise the sidebar showed a running game we
     * had not noticed; elapsedSeconds comes from its countdown (-1 if unknown). Only a fresh
     * start pops "Game has started!" and walks to the generator.
     */
    private void startGame(boolean fromChat, long elapsedSeconds) {
        if (mc.thePlayer == null) {
            return;
        }
        boolean fresh = fromChat || elapsedSeconds >= 0L && elapsedSeconds < 10L;
        if (this.gameStarted) {
            // the sidebar can beat the start message by a moment: still announce / walk once
            if (fresh && !this.announced && System.currentTimeMillis() - this.gameStartTime < 20000L) {
                this.announce();
            }
            return;
        }
        this.check = true;
        this.gameStarted = true;
        this.gameStartTime = System.currentTimeMillis() - Math.max(0L, elapsedSeconds) * 1000L;
        this.walkTicks = 0;
        this.pregame = false;
        this.notInGameReads = 0;
        this.statsFeature.onGameStart();
        this.incomingFeature.onGameStart();
        this.alertsFeature.onGameStart();
        this.announced = false;
        if (fresh) {
            this.announce();
        }
    }

    private void announce() {
        this.announced = true;
        Yuri.INSTANCE.getNotificationHandler().pop(this.getLabel(), EnumChatFormatting.GREEN + "Game has started!");
        mc.thePlayer.playSound("note.pling", 1.0f, 1.0f);
        if (this.walkToGen.getValue().booleanValue()) {
            mc.gameSettings.keyBindBack.setPressed(true);
        }
    }

    @EventHook
    public void onPreUpdate(PreUpdateEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        ++this.ticks;
        ++this.worldTicks;
        if (this.ticks % 10 == 0) {
            this.readSidebar();
        }
        // recomputed rather than locked in: early on the teams can still be filling up
        if (this.gameStarted && this.ticks % 40 == 0) {
            this.detectedMode = this.modeFromTeams();
        }
        this.gearTracker.tick();
        this.statsFeature.tick();
        this.alertsFeature.tick();
        if (this.gameStarted) {
            this.incomingFeature.tick();
            this.chaseFeature.tick();
        }
        this.gearFeature.tick();
        if (!this.check) {
            return;
        }
        if (this.walkToGen.getValue().booleanValue() && mc.gameSettings.keyBindBack.isKeyDown()) {
            ++this.walkTicks;
            boolean manualInput = mc.gameSettings.keyBindForward.isKeyDown() || mc.gameSettings.keyBindLeft.isKeyDown() || mc.gameSettings.keyBindRight.isKeyDown() || mc.gameSettings.keyBindJump.isKeyDown();
            if (mc.thePlayer.isCollidedHorizontally || this.walkTicks >= MAX_WALK_TICKS || manualInput) {
                mc.gameSettings.keyBindBack.setPressed(false);
                this.walkTicks = 0;
            }
        }
    }

    @EventHook
    public void onRender2D(Render2DEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null || mc.gameSettings.showDebugInfo) {
            return;
        }
        for (HudPanel panel : this.panels) {
            panel.resetFrame();
        }
        this.statsFeature.render2D();
        this.incomingFeature.render2D();
        this.chaseFeature.render2D();
        this.gearFeature.render2D();
        this.alertsFeature.render2D();
    }

    @EventHook
    public void onShader2D(Shader2DEvent event) {
        for (HudPanel panel : this.panels) {
            panel.shaderPass();
        }
    }

    @EventHook
    public void onRender3D(Render3DEvent event) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        this.statsFeature.render3D();
        this.incomingFeature.render3D();
    }

    /**
     * Reads the Hypixel sidebar: pre-game lobby ("Players:", "Mode:"), and in-game (team status
     * lines like "G Green: ✓"). In-game is what really decides gameStarted, so joining or enabling
     * mid-game, or missing the start chat line, still turns everything on. The "Diamond II in
     * 0:04" countdown re-syncs the game clock.
     */
    private void readSidebar() {
        Scoreboard scoreboard = mc.theWorld.getScoreboard();
        ScoreObjective objective = scoreboard.getObjectiveInDisplaySlot(1);
        boolean bedWars = objective != null && StringUtils.stripColor(objective.getDisplayName()).toUpperCase().contains("BED WARS");
        boolean waiting = false;
        boolean inGame = false;
        int teams = 0;
        long elapsed = -1L;
        if (bedWars) {
            for (Score score : scoreboard.getSortedScores(objective)) {
                ScorePlayerTeam team = scoreboard.getPlayersTeam(score.getPlayerName());
                String line = StringUtils.stripColor(ScorePlayerTeam.formatPlayerName(team, score.getPlayerName())).trim();
                if (line.startsWith("Players:") || line.contains("Waiting") || line.startsWith("Starting in")) {
                    waiting = true;
                }
                Matcher players = PLAYERS.matcher(line);
                if (players.find()) {
                    this.lobbyCapacity = Integer.parseInt(players.group(1));
                }
                if (line.startsWith("Mode:")) {
                    this.lobbyMode = BedWarsUtilsModule.modeKey(line.substring(5).trim());
                }
                if (TEAM_LINE.matcher(line).find()) {
                    inGame = true;
                    ++teams;
                }
                Matcher countdown = COUNTDOWN.matcher(line);
                if (!countdown.find()) continue;
                int at = BedWarsUtilsModule.eventSeconds(countdown.group(1));
                if (at < 0) continue;
                elapsed = (long)at - (Long.parseLong(countdown.group(2)) * 60L + Long.parseLong(countdown.group(3)));
            }
        }
        this.pregame = waiting && !inGame;
        if (inGame) {
            this.teamLines = teams;
        }
        // a few seconds in neither a waiting lobby nor a game (e.g. the main lobby): the lobby's
        // mode no longer applies. Short gaps (the world change at game start) keep it.
        if (waiting || inGame) {
            this.idleReads = 0;
        } else if (++this.idleReads == 6) {
            this.lobbyMode = null;
            this.lobbyCapacity = 0;
            this.locrawMode = null;
        }
        // ask Hypixel where we are once per world, a couple of seconds after joining
        if (bedWars && this.autoLocraw.getValue().booleanValue() && !this.locrawAnswered && this.worldTicks >= 40 && this.locrawAttempts < 2 && System.currentTimeMillis() - this.locrawSentAt > 6000L) {
            ++this.locrawAttempts;
            this.locrawSentAt = System.currentTimeMillis();
            mc.thePlayer.sendChatMessage("/locraw");
        }
        if (inGame) {
            this.notInGameReads = 0;
            if (!this.gameStarted) {
                this.startGame(false, elapsed);
            } else if (elapsed >= 0L) {
                long synced = System.currentTimeMillis() - elapsed * 1000L;
                if (Math.abs(synced - this.gameStartTime) > 2000L) {
                    this.gameStartTime = synced;
                }
            }
        } else if (this.gameStarted && ++this.notInGameReads >= 3) {
            // back in a lobby without a world change: the game is over
            this.gameStarted = false;
            this.check = false;
            mc.gameSettings.keyBindBack.setPressed(false);
        }
    }

    /**
     * Netty thread. Our own /locraw reply ({"server":...,"gametype":"BEDWARS","mode":"BEDWARS_FOUR_FOUR"})
     * is read and hidden; replies to a /locraw the user typed are left alone.
     */
    private boolean handleLocraw(String message) {
        if (!message.startsWith("{") || !message.contains("\"server\"") || System.currentTimeMillis() - this.locrawSentAt > 10000L || this.locrawAnswered) {
            return false;
        }
        try {
            JsonObject json = new JsonParser().parse(message).getAsJsonObject();
            String mode = json.has("mode") ? json.get("mode").getAsString() : "";
            this.locrawMode = BedWarsUtilsModule.locrawModeKey(mode);
            this.locrawAnswered = true;
            return true;
        }
        catch (Exception exception) {
            return false;
        }
    }

    /** Hypixel mode ids for the core modes; anything else (Dreams, lobby) has no stats row of its own. */
    private static String locrawModeKey(String mode) {
        switch (mode) {
            case "BEDWARS_EIGHT_ONE": {
                return "Solo";
            }
            case "BEDWARS_EIGHT_TWO": {
                return "Doubles";
            }
            case "BEDWARS_FOUR_THREE": {
                return "3v3v3v3";
            }
            case "BEDWARS_FOUR_FOUR": {
                return "4v4v4v4";
            }
            case "BEDWARS_TWO_FOUR": {
                return "4v4";
            }
        }
        return null;
    }

    private static int eventSeconds(String label) {
        switch (label.toLowerCase()) {
            case "diamond ii": {
                return 322;
            }
            case "emerald ii": {
                return 682;
            }
            case "diamond iii": {
                return 1042;
            }
            case "emerald iii": {
                return 1402;
            }
            case "bed gone":
            case "bed destruction": {
                return 1762;
            }
            case "sudden death": {
                return 2362;
            }
            case "game end": {
                return 2962;
            }
        }
        return -1;
    }

    private static String modeKey(String text) {
        String lower = text.toLowerCase();
        if (lower.contains("4v4v4v4") || lower.contains("fours")) {
            return "4v4v4v4";
        }
        if (lower.contains("3v3v3v3") || lower.contains("threes")) {
            return "3v3v3v3";
        }
        if (lower.contains("4v4")) {
            return "4v4";
        }
        if (lower.contains("doubles")) {
            return "Doubles";
        }
        return lower.contains("solo") ? "Solo" : null;
    }

    /**
     * Last-resort mode guess. The number of team lines on the sidebar is fixed by the mode
     * (8 Solo/Doubles, 4 Threes/Fours, 2 for 4v4), but team sizes are not: games start short, so a
     * 4v4v4v4 can have no team of 4. Ambiguous cases return null (= Overall) rather than a guess.
     */
    private String modeFromTeams() {
        if (this.teamLines == 2) {
            return "4v4";
        }
        if (this.teamLines != 4 && this.teamLines != 8) {
            return null;
        }
        Map<TeamColor, Integer> sizes = new EnumMap<TeamColor, Integer>(TeamColor.class);
        for (NetworkPlayerInfo info : mc.getNetHandler().getPlayerInfoMap()) {
            String name = info.getGameProfile() == null ? null : info.getGameProfile().getName();
            if (!StatsService.isValidName(name)) continue;
            TeamColor team = BedWarsTeams.teamOf(name);
            if (team == null) continue;
            sizes.merge(team, 1, Integer::sum);
        }
        int largest = 0;
        for (int size : sizes.values()) {
            largest = Math.max(largest, size);
        }
        if (this.teamLines == 8) {
            return largest >= 2 ? "Doubles" : (largest == 1 ? "Solo" : null);
        }
        if (largest >= 4 || this.lobbyCapacity == 16) {
            return "4v4v4v4";
        }
        return this.lobbyCapacity == 12 ? "3v3v3v3" : null;
    }

    /** Stats row the panels use ("Overall", "Doubles", ...): /locraw, else the lobby's Mode: line, else team counts. */
    public String statModeName() {
        if (this.statMode.getValue() == StatMode.OVERALL) {
            return "Overall";
        }
        String mode = this.locrawMode != null ? this.locrawMode : this.lobbyMode;
        if (mode == null && this.gameStarted) {
            mode = this.detectedMode;
        }
        return mode == null ? "Overall" : mode;
    }

    /** For .stats: the active module's stats row, or null when the module is off. */
    public static String statModeKey() {
        return instance != null && instance.isEnabled() ? instance.statModeName() : null;
    }

    /** Player name with star / nick marker per the settings, in team colour. */
    public String display(String name) {
        return BedWarsText.name(name, this.showStars.getValue(), this.nickMarker.getValue());
    }

    public void notify(String message) {
        Yuri.INSTANCE.getNotificationHandler().pop(this.getLabel(), message);
    }

    public void sound(String name, float pitch) {
        if (mc.thePlayer != null) {
            mc.thePlayer.playSound(name, 1.0f, pitch);
        }
    }

    public boolean isGameStarted() {
        return this.gameStarted;
    }

    public long getGameStartTime() {
        return this.gameStartTime;
    }

    public boolean isPregame() {
        return this.pregame;
    }

    public boolean isEditingHud() {
        return mc.currentScreen instanceof GuiChat;
    }

    public GearTracker gear() {
        return this.gearTracker;
    }

    public AlertsFeature alertsFeature() {
        return this.alertsFeature;
    }

    public float scale() {
        return this.panelScale.getValue().floatValue();
    }

    public int opacity() {
        return this.panelOpacity.getValue().intValue();
    }

    public static enum StatMode {
        AUTO("Auto"),
        OVERALL("Overall");

        private final String name;

        private StatMode(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum TeamMetric {
        AVERAGE("Average"),
        MAX("Max"),
        SUM("Sum");

        private final String name;

        private TeamMetric(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum GearSort {
        DISTANCE("Distance"),
        THREAT("Threat");

        private final String name;

        private GearSort(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}
