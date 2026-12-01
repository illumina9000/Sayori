package ddlc.yuri.modules.impl.player;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ddlc.yuri.api.commands.impl.BedPresetCommand;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.managers.impl.CommandManager;
import ddlc.yuri.managers.impl.ProgressBarManager;
import ddlc.yuri.managers.impl.RotationManager;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.client.LoggingUtils;
import ddlc.yuri.utils.player.packet.PacketUtils;
import ddlc.yuri.utils.render.progress.ProgressBarEntry;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * Rebuilt from the 1.3.1 bytecode. Builds a preset defense around the nearest bed. Layouts live in a bed frame:
 * x = right, y = up, z = forward (foot = z 0, head = z 1). Layer 1 = every cell touching the bed above ground,
 * layer 2 = every cell touching layer 1; custom presets (.bedpreset save) capture exactly those two layers.
 * Inner stages are always finished before outer ones so a shell never seals an open inner spot.
 */
@ModuleInfo(label="Bed Defender", description="Automatically builds a defense around your bed", category=ModuleCategory.PLAYER)
public final class BedDefenderModule
extends Module {
    private static final int BED_SEARCH_RADIUS = 8;
    private static final File PRESET_DIR = new File("Yuri", "bedpresets");
    private static final Set<BlockPos> LAYER_1 = BedDefenderModule.shell(new HashSet<BlockPos>());
    private static final Set<BlockPos> LAYER_2 = BedDefenderModule.shell(LAYER_1);
    private static final Material WOOL = new Material("wool", b -> b == Blocks.wool);
    private static final Material WOOD = new Material("wood", b -> b == Blocks.planks || b == Blocks.log || b == Blocks.log2);
    private static final Material END_STONE = new Material("end stone", b -> b == Blocks.end_stone);
    private static BedDefenderModule instance;
    private final ModeProperty<Preset> preset = new ModeProperty<Preset>("Preset", Preset.WOOL);
    private final ModeProperty<Direction> extendToward = new ModeProperty<Direction>("Extend Toward", Direction.HEAD, () -> this.preset.getValue() == Preset.WOOLDOG || this.preset.getValue() == Preset.WSDOG);
    private final Property<String> customPreset = new Property<String>("Custom Preset", "", () -> this.preset.getValue() == Preset.CUSTOM);
    private final NumberProperty range = new NumberProperty("Range", 5.0, 3.0, 7.0, 0.1);
    private final NumberProperty placeDelay = new NumberProperty("Place Delay", 80.0, 0.0, 300.0, 10.0);
    private final NumberProperty speed = new NumberProperty("Speed", 100.0, 30.0, 100.0, 1.0);
    private final NumberProperty rotTol = new NumberProperty("Rotation Tolerance", 35.0, 5.0, 180.0, 1.0);
    private final Property<Boolean> swing = new Property<Boolean>("Swing", true);
    private final Property<Boolean> showProgress = new Property<Boolean>("Show Progress", true);
    private final Property<Boolean> moveFix = new Property<Boolean>("Move Fix", true);
    private ProgressBarEntry barEntry;
    private float aimYaw;
    private float aimPitch;
    private BlockPos targetBlock;
    private EnumFacing targetFacing;
    private boolean targetNeedsSneak;
    private boolean holdingSneak;
    private long lastPlaceTime = 0L;
    private int lastSlot = -1;
    private float progress = 0.0f;
    private BlockPos lockedBedFoot = null;
    private EnumFacing lockedBedFacing = null;
    private boolean checkedSupplies;
    private String loadedCustomName;
    private List<Target> loadedCustom;

    public BedDefenderModule() {
        instance = this;
        CommandManager.INSTANCE.addCommand(new BedPresetCommand());
    }

    public static BedDefenderModule getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        if (mc.thePlayer != null) {
            this.lastSlot = mc.thePlayer.inventory.currentItem;
        }
        this.progress = 0.0f;
        this.resetTarget();
        this.lockedBedFoot = null;
        this.lockedBedFacing = null;
        this.barEntry = null;
        this.checkedSupplies = false;
        this.loadedCustomName = null;
        super.onEnable();
    }

    @Override
    public void onDisable() {
        if (this.lastSlot != -1 && mc.thePlayer != null && mc.thePlayer.inventory.currentItem != this.lastSlot) {
            mc.thePlayer.inventory.currentItem = this.lastSlot;
        }
        ProgressBarManager.remove(this.barEntry);
        this.barEntry = null;
        this.resetTarget();
        this.lockedBedFoot = null;
        this.lockedBedFacing = null;
        this.setSneak(false);
        super.onDisable();
    }

    private void resetTarget() {
        this.targetBlock = null;
        this.targetFacing = null;
        this.targetNeedsSneak = false;
    }

    @EventHook(value=3)
    public void onPreUpdate(PreUpdateEvent event) {
        if (!this.isEnabled() || mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null) {
            return;
        }
        if (this.progress >= 1.0f) {
            this.toggle();
            return;
        }
        if (!this.isValidBed(this.lockedBedFoot)) {
            this.lockedBedFoot = BedDefenderModule.findNearestBedFoot();
            this.lockedBedFacing = this.lockedBedFoot == null ? null : BedDefenderModule.getBedFacing(this.lockedBedFoot);
        }
        List<Target> plan = this.buildPlan();
        this.setSuffix(this.preset.getValue() == Preset.CUSTOM ? this.customPreset.getValue() : this.preset.getValue().toString());
        if (this.preset.getValue() == Preset.CUSTOM && plan.isEmpty()) {
            LoggingUtils.sendChatMessage("Bed Defender: custom preset \"" + this.customPreset.getValue() + "\" not found or empty. Save one with .bedpreset save <name>.");
            this.toggle();
            return;
        }
        if (this.lockedBedFoot == null || this.lockedBedFacing == null) {
            this.progress = 0.0f;
            this.resetTarget();
            this.setSneak(false);
            return;
        }
        this.updateProgress(plan);
        if (!this.checkedSupplies) {
            this.checkedSupplies = true;
            this.warnIfShort(plan);
        }
        int slot = this.chooseTarget(plan);
        this.setSneak(this.targetNeedsSneak);
        if (this.targetBlock == null) {
            return;
        }
        if (mc.thePlayer.inventory.currentItem != slot) {
            mc.thePlayer.inventory.currentItem = slot;
        }
        RotationManager.MovementFix movementFix = this.moveFix.getValue() != false ? RotationManager.MovementFix.NORMAL : RotationManager.MovementFix.OFF;
        RotationManager.setRotations(this.aimYaw, this.aimPitch, (Double)this.speed.getValue(), movementFix);
        long now = System.currentTimeMillis();
        if ((double)(now - this.lastPlaceTime) < (Double)this.placeDelay.getValue()) {
            return;
        }
        if (RotationManager.rotations == null) {
            return;
        }
        if (!this.withinRotationTolerance(RotationManager.rotations.x, RotationManager.rotations.y, this.aimYaw, this.aimPitch)) {
            return;
        }
        // clicking a bed/chest without sneaking would use it instead of placing; the server sees sneak a tick later
        if (this.targetNeedsSneak && !mc.thePlayer.isSneaking()) {
            return;
        }
        MovingObjectPosition mop = this.rayTrace(RotationManager.rotations.x, RotationManager.rotations.y, (Double)this.range.getValue());
        if (mop == null || mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK || !mop.getBlockPos().equals(this.targetBlock) || mop.sideHit != this.targetFacing) {
            return;
        }
        ItemStack held = mc.thePlayer.inventory.getCurrentItem();
        if (held == null || !(held.getItem() instanceof ItemBlock)) {
            return;
        }
        mc.playerController.onPlayerRightClick(mc.thePlayer, mc.theWorld, held, this.targetBlock, this.targetFacing, mop.hitVec);
        if (this.swing.getValue().booleanValue()) {
            mc.thePlayer.swingItem();
        } else {
            PacketUtils.sendPacket(new C0APacketAnimation());
        }
        this.lastPlaceTime = now;
        this.resetTarget();
    }

    /** Picks the first placeable open spot of the innermost unfinished stage; returns its hotbar slot (-1 = none). */
    private int chooseTarget(List<Target> plan) {
        this.resetTarget();
        int stage = -1;
        for (Target t : plan) {
            if (stage != -1 && t.stage != stage) break;
            BlockPos pos = this.toWorld(t.cell);
            if (!BedDefenderModule.isReplaceable(pos)) continue;
            int slot = BedDefenderModule.findSlot(t.material);
            if (slot == -1) continue;
            stage = t.stage;
            if (this.computePlacement(pos)) {
                return slot;
            }
        }
        return -1;
    }

    @EventHook(value=3)
    public void onRender2D(Render2DEvent event) {
        if (!this.showProgress.getValue().booleanValue() || mc.currentScreen != null) {
            if (this.barEntry != null) {
                ProgressBarManager.remove(this.barEntry);
                this.barEntry = null;
            }
            return;
        }
        ScaledResolution sr = new ScaledResolution(mc);
        float centerX = (float)sr.getScaledWidth() / 2.0f;
        float textY = (float)sr.getScaledHeight() / 2.0f + 13.0f;
        if (this.barEntry == null) {
            this.barEntry = ProgressBarManager.add(this.progress, centerX, textY);
        }
        this.barEntry.setProgress(this.progress);
        this.barEntry.setX(centerX);
        this.barEntry.setY(textY);
    }

    // ---- layouts ----

    private List<Target> buildPlan() {
        List<Target> plan = new ArrayList<Target>();
        switch (this.preset.getValue()) {
            case WOOL: {
                BedDefenderModule.addAll(plan, LAYER_1, WOOL, 0);
                break;
            }
            case WOOLDOG: {
                BedDefenderModule.addAll(plan, BedDefenderModule.extend(LAYER_1, 3), WOOL, 0);
                break;
            }
            case WOODSTONE: {
                BedDefenderModule.addAll(plan, LAYER_1, WOOD, 0);
                BedDefenderModule.addAll(plan, LAYER_2, END_STONE, 1);
                break;
            }
            case WSDOG: {
                Set<BlockPos> core = BedDefenderModule.extend(LAYER_1, 2);
                BedDefenderModule.addAll(plan, core, WOOD, 0);
                BedDefenderModule.addAll(plan, BedDefenderModule.shell(core), END_STONE, 1);
                break;
            }
            case CUSTOM: {
                String name = this.customPreset.getValue();
                if (!name.equals(this.loadedCustomName)) {
                    this.loadedCustomName = name;
                    this.loadedCustom = BedDefenderModule.loadPreset(name);
                }
                if (this.loadedCustom != null) {
                    plan.addAll(this.loadedCustom);
                }
            }
        }
        // inner stage first, then bottom up, nearest the bed first: every cell is then supported by one placed before it
        plan.sort(Comparator.<Target>comparingInt(t -> t.stage).thenComparingInt(t -> t.cell.getY()).thenComparingInt(t -> BedDefenderModule.bedDistance(t.cell)).thenComparingInt(t -> t.cell.getZ()).thenComparingInt(t -> t.cell.getX()));
        return plan;
    }

    private static void addAll(List<Target> plan, Collection<BlockPos> cells, Material material, int stage) {
        for (BlockPos cell : cells) {
            plan.add(new Target(cell, material, stage));
        }
    }

    /** Cells (y >= 0) touching the bed or any of {@code inner}, excluding both. */
    private static Set<BlockPos> shell(Set<BlockPos> inner) {
        Set<BlockPos> solid = new HashSet<BlockPos>(inner);
        solid.add(new BlockPos(0, 0, 0));
        solid.add(new BlockPos(0, 0, 1));
        LinkedHashSet<BlockPos> out = new LinkedHashSet<BlockPos>();
        for (BlockPos cell : solid) {
            for (EnumFacing face : EnumFacing.values()) {
                BlockPos n = cell.offset(face);
                if (n.getY() < 0 || solid.contains(n)) continue;
                out.add(n);
            }
        }
        return out;
    }

    /** {@code core} plus {@code n} more cells in front of the frontmost cell of each (x, y) column. */
    private static Set<BlockPos> extend(Set<BlockPos> core, int n) {
        Map<BlockPos, BlockPos> front = new HashMap<BlockPos, BlockPos>();
        for (BlockPos cell : core) {
            BlockPos column = new BlockPos(cell.getX(), cell.getY(), 0);
            BlockPos best = front.get(column);
            if (best != null && best.getZ() >= cell.getZ()) continue;
            front.put(column, cell);
        }
        LinkedHashSet<BlockPos> out = new LinkedHashSet<BlockPos>(core);
        for (BlockPos cell : front.values()) {
            for (int i = 1; i <= n; ++i) {
                out.add(cell.add(0, 0, i));
            }
        }
        return out;
    }

    private static int bedDistance(BlockPos cell) {
        int side = Math.abs(cell.getX()) + cell.getY();
        return side + Math.min(Math.abs(cell.getZ()), Math.abs(cell.getZ() - 1));
    }

    private BlockPos toWorld(BlockPos cell) {
        int forward = cell.getZ();
        // the built-in dogs extend toward the head; mirroring the frame (foot <-> head) points them at the foot side
        if (this.preset.getValue() != Preset.CUSTOM && this.extendToward.getValue() == Direction.FOOT) {
            forward = 1 - forward;
        }
        return BedDefenderModule.toWorld(this.lockedBedFoot, this.lockedBedFacing, cell.getX(), cell.getY(), forward);
    }

    private static BlockPos toWorld(BlockPos foot, EnumFacing fwd, int right, int up, int forward) {
        return foot.offset(BedDefenderModule.leftOf(fwd).getOpposite(), right).up(up).offset(fwd, forward);
    }

    // ---- custom presets (Yuri/bedpresets/<name>.json) ----

    public static boolean isValidPresetName(String name) {
        return name != null && name.matches("[A-Za-z0-9_-]{1,32}");
    }

    /** Captures layers 1-2 around the nearest bed. Returns the number of blocks saved, or -1 if no bed is near. */
    public static int savePreset(String name) throws IOException {
        BlockPos foot = BedDefenderModule.findNearestBedFoot();
        EnumFacing facing = foot == null ? null : BedDefenderModule.getBedFacing(foot);
        if (facing == null) {
            return -1;
        }
        JsonArray blocks = new JsonArray();
        List<BlockPos> region = new ArrayList<BlockPos>(LAYER_1);
        region.addAll(LAYER_2);
        for (BlockPos cell : region) {
            Block block = mc.theWorld.getBlockState(BedDefenderModule.toWorld(foot, facing, cell.getX(), cell.getY(), cell.getZ())).getBlock();
            if (BedDefenderModule.isReplaceable(block) || block instanceof BlockBed) continue;
            JsonObject entry = new JsonObject();
            entry.addProperty("right", cell.getX());
            entry.addProperty("up", cell.getY());
            entry.addProperty("forward", cell.getZ());
            entry.addProperty("block", Block.blockRegistry.getNameForObject(block).toString());
            blocks.add(entry);
        }
        JsonObject root = new JsonObject();
        root.add("blocks", blocks);
        PRESET_DIR.mkdirs();
        Files.write(new File(PRESET_DIR, name + ".json").toPath(), new GsonBuilder().setPrettyPrinting().create().toJson(root).getBytes(StandardCharsets.UTF_8));
        if (instance != null && name.equals(instance.loadedCustomName)) {
            instance.loadedCustomName = null;
        }
        return blocks.size();
    }

    /** Null if missing or unreadable. Cells in layer 1 build before the rest. */
    private static List<Target> loadPreset(String name) {
        if (!BedDefenderModule.isValidPresetName(name)) {
            return null;
        }
        File file = new File(PRESET_DIR, name + ".json");
        if (!file.isFile()) {
            return null;
        }
        try {
            JsonObject root = new JsonParser().parse(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8)).getAsJsonObject();
            List<Target> targets = new ArrayList<Target>();
            for (JsonElement element : root.getAsJsonArray("blocks")) {
                JsonObject entry = element.getAsJsonObject();
                Block block = Block.getBlockFromName(entry.get("block").getAsString());
                if (block == null || block == Blocks.air) continue;
                BlockPos cell = new BlockPos(entry.get("right").getAsInt(), entry.get("up").getAsInt(), entry.get("forward").getAsInt());
                targets.add(new Target(cell, new Material(block.getLocalizedName(), b -> b == block), LAYER_1.contains(cell) ? 0 : 1));
            }
            return targets;
        }
        catch (Exception e) {
            return null;
        }
    }

    public static List<String> listPresets() {
        List<String> names = new ArrayList<String>();
        File[] files = PRESET_DIR.listFiles((dir, file) -> file.endsWith(".json"));
        if (files != null) {
            for (File file : files) {
                names.add(file.getName().substring(0, file.getName().length() - 5));
            }
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public static boolean deletePreset(String name) {
        return BedDefenderModule.isValidPresetName(name) && new File(PRESET_DIR, name + ".json").delete();
    }

    /** "8 wood, 18 end stone" style summary, or null if the preset can't be read. */
    public static String describePreset(String name) {
        List<Target> targets = BedDefenderModule.loadPreset(name);
        return targets == null ? null : BedDefenderModule.describe(BedDefenderModule.countByMaterial(targets, null));
    }

    public void usePreset(String name) {
        this.preset.setValue(Preset.CUSTOM);
        this.customPreset.setValue(name);
        this.loadedCustomName = null;
    }

    // ---- supplies ----

    private void warnIfShort(List<Target> plan) {
        Map<String, Integer> needed = BedDefenderModule.countByMaterial(plan, this);
        Map<String, Integer> have = new LinkedHashMap<String, Integer>();
        boolean short_ = false;
        for (Target t : plan) {
            if (have.containsKey(t.material.name)) continue;
            int count = 0;
            for (int slot = 0; slot < 9; ++slot) {
                ItemStack stack = mc.thePlayer.inventory.getStackInSlot(slot);
                if (stack == null || !(stack.getItem() instanceof ItemBlock) || !t.material.matches.test(((ItemBlock)stack.getItem()).getBlock())) continue;
                count += stack.stackSize;
            }
            have.put(t.material.name, count);
            if (count >= needed.getOrDefault(t.material.name, 0)) continue;
            short_ = true;
        }
        if (short_) {
            LoggingUtils.sendChatMessage("Bed Defender: " + this.getSuffix() + " needs " + BedDefenderModule.describe(needed) + ", hotbar has " + BedDefenderModule.describe(have) + ".");
        }
    }

    /** Blocks needed per material; with a module, only for spots that are still open. */
    private static Map<String, Integer> countByMaterial(List<Target> targets, BedDefenderModule module) {
        Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
        for (Target t : targets) {
            if (module != null && !BedDefenderModule.isReplaceable(module.toWorld(t.cell))) continue;
            counts.merge(t.material.name, 1, Integer::sum);
        }
        return counts;
    }

    private static String describe(Map<String, Integer> counts) {
        if (counts.isEmpty()) {
            return "nothing";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(e.getValue()).append(' ').append(e.getKey());
        }
        return sb.toString();
    }

    private static int findSlot(Material material) {
        for (int slot = 0; slot < 9; ++slot) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(slot);
            if (stack == null || stack.stackSize == 0 || !(stack.getItem() instanceof ItemBlock) || !material.matches.test(((ItemBlock)stack.getItem()).getBlock())) continue;
            return slot;
        }
        return -1;
    }

    // ---- bed ----

    private static BlockPos findNearestBedFoot() {
        if (mc.thePlayer == null || mc.theWorld == null) {
            return null;
        }
        BlockPos origin = new BlockPos(MathHelper.floor_double(mc.thePlayer.posX), MathHelper.floor_double(mc.thePlayer.posY), MathHelper.floor_double(mc.thePlayer.posZ));
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -BED_SEARCH_RADIUS; dx <= BED_SEARCH_RADIUS; ++dx) {
            for (int dy = -2; dy <= 2; ++dy) {
                for (int dz = -BED_SEARCH_RADIUS; dz <= BED_SEARCH_RADIUS; ++dz) {
                    BlockPos p = origin.add(dx, dy, dz);
                    if (!BedDefenderModule.isBedFoot(p) || BedDefenderModule.getBedFacing(p) == null) continue;
                    double dist = mc.thePlayer.getDistanceSq((double)p.getX() + 0.5, (double)p.getY() + 0.5, (double)p.getZ() + 0.5);
                    if (dist >= bestDist) continue;
                    bestDist = dist;
                    best = p;
                }
            }
        }
        return best;
    }

    private static boolean isBedFoot(BlockPos pos) {
        Block b = mc.theWorld.getBlockState(pos).getBlock();
        if (!(b instanceof BlockBed)) {
            return false;
        }
        int meta = b.getMetaFromState(mc.theWorld.getBlockState(pos));
        return (meta & 8) == 0;
    }

    private boolean isValidBed(BlockPos pos) {
        if (pos == null) {
            return false;
        }
        return mc.theWorld.getBlockState(pos).getBlock() instanceof BlockBed;
    }

    private static EnumFacing getBedFacing(BlockPos pos) {
        int meta = mc.theWorld.getBlockState(pos).getBlock().getMetaFromState(mc.theWorld.getBlockState(pos));
        switch (meta & 3) {
            case 0: {
                return EnumFacing.SOUTH;
            }
            case 1: {
                return EnumFacing.WEST;
            }
            case 2: {
                return EnumFacing.NORTH;
            }
            case 3: {
                return EnumFacing.EAST;
            }
        }
        return null;
    }

    // ---- placement ----

    /** Finds a raytrace-valid click on a neighbour of {@code wantPlace}; prefers supports that don't need sneaking. */
    private boolean computePlacement(BlockPos wantPlace) {
        for (int pass = 0; pass < 2; ++pass) {
            boolean allowInteractable = pass == 1;
            if (this.computePlacement(wantPlace, allowInteractable)) {
                this.targetNeedsSneak = allowInteractable;
                return true;
            }
        }
        return false;
    }

    private boolean computePlacement(BlockPos wantPlace, boolean interactable) {
        this.resetTarget();
        Vec3 eyes = mc.thePlayer.getPositionEyes(1.0f);
        double reach = (Double)this.range.getValue();
        double reachSq = reach * reach;
        float serverYaw = RotationManager.lastServerRotations != null ? RotationManager.lastServerRotations.x : mc.thePlayer.rotationYaw;
        float serverPitch = RotationManager.lastServerRotations != null ? RotationManager.lastServerRotations.y : mc.thePlayer.rotationPitch;
        for (EnumFacing face : EnumFacing.values()) {
            BlockPos support = wantPlace.offset(face);
            if (BedDefenderModule.isReplaceable(support)) continue;
            Block supportBlock = mc.theWorld.getBlockState(support).getBlock();
            if (BedDefenderModule.isInteractable(supportBlock) != interactable) continue;
            double dx = (double)support.getX() + 0.5 - eyes.xCoord;
            double dy = (double)support.getY() + 0.5 - eyes.yCoord;
            double dz = (double)support.getZ() + 0.5 - eyes.zCoord;
            if (dx * dx + dy * dy + dz * dz > (reach + 1.5) * (reach + 1.5)) continue;
            EnumFacing clickFace = face.getOpposite();
            double[] offsets = new double[]{0.2, 0.4, 0.5, 0.6, 0.8};
            float bestDiff = Float.MAX_VALUE;
            float bestYaw = Float.NaN;
            float bestPitch = Float.NaN;
            Vec3 bestHit = null;
            for (double u : offsets) {
                for (double v : offsets) {
                    Vec3 hitPos = this.getFacePoint(support, clickFace, u, v);
                    double hdx = hitPos.xCoord - eyes.xCoord;
                    double hdy = hitPos.yCoord - eyes.yCoord;
                    double hdz = hitPos.zCoord - eyes.zCoord;
                    if (hdx * hdx + hdy * hdy + hdz * hdz > reachSq) continue;
                    float[] rot = this.computeRotations(hdx, hdy, hdz);
                    MovingObjectPosition mop = this.rayTrace(rot[0], rot[1], reach);
                    if (mop == null || mop.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK || !mop.getBlockPos().equals(support) || mop.sideHit != clickFace) continue;
                    float diff = Math.abs(MathHelper.wrapAngleTo180_float(rot[0] - serverYaw)) + Math.abs(rot[1] - serverPitch);
                    if (diff >= bestDiff) continue;
                    bestDiff = diff;
                    bestYaw = rot[0];
                    bestPitch = rot[1];
                    bestHit = mop.hitVec;
                }
            }
            if (bestHit == null) continue;
            this.aimYaw = bestYaw;
            this.aimPitch = bestPitch;
            this.targetBlock = support;
            this.targetFacing = clickFace;
            return true;
        }
        return false;
    }

    private static boolean isInteractable(Block block) {
        return block instanceof BlockBed || block instanceof BlockContainer || block == Blocks.crafting_table || block instanceof BlockDoor || block instanceof BlockTrapDoor || block instanceof BlockFenceGate || block instanceof BlockLever || block instanceof BlockButton;
    }

    /** Holds sneak while we need it; afterwards hands the key back to the keyboard. */
    private void setSneak(boolean sneak) {
        KeyBinding key = mc.gameSettings.keyBindSneak;
        if (sneak) {
            key.setPressed(true);
            this.holdingSneak = true;
        } else if (this.holdingSneak) {
            key.setPressed(GameSettings.isKeyDown(key));
            this.holdingSneak = false;
        }
    }

    private Vec3 getFacePoint(BlockPos block, EnumFacing face, double u, double v) {
        double x = block.getX();
        double y = block.getY();
        double z = block.getZ();
        switch (face) {
            case DOWN: {
                return new Vec3(x + u, y, z + v);
            }
            case UP: {
                return new Vec3(x + u, y + 1.0, z + v);
            }
            case NORTH: {
                return new Vec3(x + u, y + v, z);
            }
            case SOUTH: {
                return new Vec3(x + u, y + v, z + 1.0);
            }
            case WEST: {
                return new Vec3(x, y + v, z + u);
            }
            case EAST: {
                return new Vec3(x + 1.0, y + v, z + u);
            }
        }
        return new Vec3(x + 0.5, y + 0.5, z + 0.5);
    }

    private float[] computeRotations(double dx, double dy, double dz) {
        double hd = Math.sqrt(dx * dx + dz * dz);
        float yaw = MathHelper.wrapAngleTo180_float((float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
        float pitch = (float)(-Math.toDegrees(Math.atan2(dy, hd)));
        return new float[]{yaw, pitch};
    }

    private MovingObjectPosition rayTrace(float yaw, float pitch, double distance) {
        float yr = (float)Math.toRadians(yaw);
        float pr = (float)Math.toRadians(pitch);
        double lx = -Math.sin(yr) * Math.cos(pr);
        double ly = -Math.sin(pr);
        double lz = Math.cos(yr) * Math.cos(pr);
        Vec3 start = mc.thePlayer.getPositionEyes(1.0f);
        Vec3 end = start.addVector(lx * distance, ly * distance, lz * distance);
        return mc.theWorld.rayTraceBlocks(start, end);
    }

    private boolean withinRotationTolerance(float useYaw, float usePitch, float targetYaw, float targetPitch) {
        float dy = Math.abs(MathHelper.wrapAngleTo180_float(useYaw - targetYaw));
        float dp = Math.abs(MathHelper.wrapAngleTo180_float(usePitch - targetPitch));
        return (double)dy <= (Double)this.rotTol.getValue() && (double)dp <= (Double)this.rotTol.getValue();
    }

    private static boolean isReplaceable(BlockPos pos) {
        return BedDefenderModule.isReplaceable(mc.theWorld.getBlockState(pos).getBlock());
    }

    private static boolean isReplaceable(Block b) {
        return b == Blocks.air || b == Blocks.water || b == Blocks.flowing_water || b == Blocks.lava || b == Blocks.flowing_lava || b == Blocks.fire;
    }

    private static EnumFacing leftOf(EnumFacing f) {
        switch (f) {
            case NORTH: {
                return EnumFacing.WEST;
            }
            case WEST: {
                return EnumFacing.SOUTH;
            }
            case SOUTH: {
                return EnumFacing.EAST;
            }
            case EAST: {
                return EnumFacing.NORTH;
            }
        }
        return EnumFacing.NORTH;
    }

    /** Occupied spots / all spots (anything solid counts, even if it isn't the preset's block). */
    private void updateProgress(List<Target> plan) {
        int filled = 0;
        for (Target t : plan) {
            if (BedDefenderModule.isReplaceable(this.toWorld(t.cell))) continue;
            ++filled;
        }
        this.progress = plan.isEmpty() ? 0.0f : (float)filled / (float)plan.size();
    }

    public static enum Preset {
        WOOL("Wool"),
        WOOLDOG("Wooldog"),
        WOODSTONE("Woodstone"),
        WSDOG("Wsdog"),
        CUSTOM("Custom");

        private final String name;

        private Preset(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum Direction {
        HEAD("Head"),
        FOOT("Foot");

        private final String name;

        private Direction(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    private static final class Material {
        final String name;
        final Predicate<Block> matches;

        Material(String name, Predicate<Block> matches) {
            this.name = name;
            this.matches = matches;
        }
    }

    private static final class Target {
        final BlockPos cell;
        final Material material;
        final int stage;

        Target(BlockPos cell, Material material, int stage) {
            this.cell = cell;
            this.material = material;
            this.stage = stage;
        }
    }
}
