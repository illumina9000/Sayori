/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.modules.impl.combat;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.HitSlowDownEvent;
import ddlc.yuri.api.events.impl.player.MotionEvent;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.MultiModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.managers.impl.BadPacketsManager;
import ddlc.yuri.managers.impl.RotationLearnerManager;
import ddlc.yuri.managers.impl.RotationManager;
import ddlc.yuri.managers.impl.SlotManager;
import ddlc.yuri.managers.impl.TargetManager;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.modules.impl.ghost.ClutchModule;
import ddlc.yuri.modules.impl.player.BreakerModule;
import ddlc.yuri.modules.impl.player.ScaffoldModule;
import ddlc.yuri.utils.client.MathUtils;
import ddlc.yuri.utils.client.TimerUtils;
import ddlc.yuri.utils.player.InventoryUtils;
import ddlc.yuri.utils.player.PlayerUtils;
import ddlc.yuri.utils.player.TargetUtils;
import ddlc.yuri.utils.player.RayCastUtils;
import ddlc.yuri.utils.player.RotationUtils;
import ddlc.yuri.utils.player.packet.PacketUtils;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.List;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import org.lwjgl.util.vector.Vector2f;

@ModuleInfo(label="Aura", description="Automatically attacks entities around you", category=ModuleCategory.COMBAT)
public class AuraModule
extends Module {
    public static final Property<Boolean> ignoreInvisibles = new Property<Boolean>("Ignore Invisibles", false);
    public static final Property<Boolean> ignoreNaked = new Property<Boolean>("Ignore Naked", false);
    public static final Property<Boolean> onlyWeapon = new Property<Boolean>("Swords Only", false);
    private static final ModeProperty<TargetManager.Mode> mode = new ModeProperty<TargetManager.Mode>("Mode", TargetManager.Mode.SINGLE);
    private static final ModeProperty<TargetManager.TargetPriority> targetPriority = new ModeProperty<TargetManager.TargetPriority>("Target Priority", TargetManager.TargetPriority.DISTANCE);
    public static NumberProperty switchSpeed = new NumberProperty("Switch Speed", 0.0, 0.0, 10.0, 1.0, () -> mode.getValue() == TargetManager.Mode.SWITCH);
    public static NumberProperty seekRange = new NumberProperty("Seek Range", 6.0, 3.0, 6.0, 0.1);
    public static final Property<Boolean> useOnlyMouse = new Property<Boolean>("Simulate Mouse Clicks", true);
    public static NumberProperty attackRange = new NumberProperty("Attack Range", 3.0, 3.0, 6.0, 0.1, () -> useOnlyMouse.getValue() == false);
    public static NumberProperty swingRange = new NumberProperty("Swing Range", 6.0, 3.0, 6.0, 0.1);
    public static NumberProperty blockRange = new NumberProperty("Block Range", 6.0, 3.0, 6.0, 0.1);
    private static final NumberProperty min = new NumberProperty("Min CPS", 9.0, 1.0, 20.0, 0.1);
    private static final NumberProperty max = new NumberProperty("Max CPS", 13.0, 1.0, 20.0, 0.1);
    public static ModeProperty<AutoBlock> ab = new ModeProperty<AutoBlock>("Auto Block", AutoBlock.FAKE);
    public static Property<Boolean> onlyBlockIfHurt = new Property<Boolean>("Only Block If Hurt", false);
    private final NumberProperty blockOnHurtTicks = new NumberProperty("Block On Hurt Ticks", 4.0, 0.0, 10.0, 1.0, onlyBlockIfHurt::getValue);
    public static final Property<Boolean> throughWalls = new Property<Boolean>("Through Walls", false);
    public static ModeProperty<Rotations> rotations = new ModeProperty<Rotations>("Rotations", Rotations.NORMAL);
    private final NumberProperty minRotSpeed = new NumberProperty("Min Rotation Speed", 3.0, 0.1, 10.0, 0.1f);
    private final NumberProperty maxRotSpeed = new NumberProperty("Max Rotation Speed", 7.0, 0.1, 10.0, 0.1f);
    private final NumberProperty bodyEase = new NumberProperty("Body Ease", 0.2, 0.01, 1.0, 0.01, () -> rotations.getValue() == Rotations.ML);
    private final NumberProperty mlEase = new NumberProperty("ML Ease", 0.2, 0.01, 1.0, 0.01, () -> rotations.getValue() == Rotations.ML);
    public static final Property<Boolean> rayCast = new Property<Boolean>("Ray Cast", true);
    public static final ModeProperty<MoveFix> fix = new ModeProperty<MoveFix>("Move Fix", MoveFix.SILENT);
    public static final Property<Boolean> sprint = new Property<Boolean>("Keep Sprint", false);
    public static final Property<Boolean> hypixelSprint = new Property<Boolean>("Hypixel Keep Sprint", false, sprint::getValue);
    public static final Property<Boolean> autoDisable = new Property<Boolean>("Auto Disable", true);
    public static EntityLivingBase target;
    public static boolean autoBlocking;
    public static boolean canAttack;
    public static boolean rotationOverride;
    private static final TimerUtils attackTimer;
    private int blockTicks = 0;
    private static long delay;
    private static long lastAttackStamp;
    public int hitTicks;
    private EntityLivingBase lastTarget;
    private Vec3 smoothedBodyPoint;
    private static final TimerUtils blockTimer;
    private boolean hypixelBlocking = false;
    private int hypixelTick = 0;

    @EventHook
    public void onPreUpdate(PreUpdateEvent event) {
        this.setSuffix(((TargetManager.Mode)((Object)mode.getValue())).toString());
        if (AuraModule.mc.thePlayer == null || AuraModule.mc.theWorld == null || Yuri.INSTANCE.getModuleManager().getModule(ScaffoldModule.class).isEnabled() || Yuri.INSTANCE.getModuleManager().getModule(BreakerModule.class).isEnabled() && Yuri.INSTANCE.getModuleManager().getModule(BreakerModule.class).bedPos != null || Yuri.INSTANCE.getModuleManager().getModule(ClutchModule.class).isClutching() || onlyWeapon.getValue() != false && !TargetUtils.holdingWeapon()) {
            if (target != null || autoBlocking) {
                this.resetCombatState();
            }
            return;
        }
        if (TargetManager.getMode() != mode.getValue()) {
            TargetManager.setMode((TargetManager.Mode)((Object)mode.getValue()));
        }
        if (TargetManager.getPriority() != targetPriority.getValue()) {
            TargetManager.setPriority((TargetManager.TargetPriority)((Object)targetPriority.getValue()));
        }
        target = TargetManager.getTarget();
        if (TargetManager.getSwitchTime() != ((Double)switchSpeed.getValue()).intValue()) {
            TargetManager.setSwitchTime(((Double)switchSpeed.getValue()).intValue());
        }
        if (target != null && !throughWalls.getValue().booleanValue() && !PlayerUtils.canSeeEntity(target)) {
            target = null;
        }
        if (target == null) {
            this.unblock();
            canAttack = true;
            return;
        }
        this.calculateRotations();
        if (ab.getValue() != AutoBlock.NONE && ab.getValue() != AutoBlock.NCP && (double)AuraModule.mc.thePlayer.getDistanceToEntity(target) <= (Double)blockRange.getValue() && InventoryUtils.isHoldingSword()) {
            this.autoblock();
        }
        if (ab.getValue() == AutoBlock.LEGIT && AuraModule.mc.gameSettings.keyBindAttack.isPressed()) {
            AuraModule.mc.gameSettings.keyBindAttack.setPressed(false);
        }
        this.attack();
    }

    @EventHook
    public void onMotion(MotionEvent event) {
        ItemStack held;
        if (event.isPre()) {
            ++this.hitTicks;
            return;
        }
        if (ab.getValue() == AutoBlock.HYPIXEL && this.hypixelBlocking && AuraModule.mc.thePlayer != null && !AuraModule.mc.thePlayer.isBlocking() && (held = AuraModule.mc.thePlayer.getHeldItem()) != null) {
            AuraModule.mc.thePlayer.setItemInUse(held, held.getMaxItemUseDuration());
        }
        if (target == null) {
            return;
        }
        if (ab.getValue() == AutoBlock.NCP && !autoBlocking && InventoryUtils.isHoldingSword() && (double)AuraModule.mc.thePlayer.getDistanceToEntity(target) <= (Double)blockRange.getValue()) {
            PacketUtils.sendPacket(new C08PacketPlayerBlockPlacement(AuraModule.mc.thePlayer.getHeldItem()));
            autoBlocking = true;
        }
    }

    @EventHook
    public void onHitSlowDown(HitSlowDownEvent e) {
        if (sprint.getValue().booleanValue() && !hypixelSprint.getValue().booleanValue()) {
            e.setSprint(true);
            e.setSlowDown(1.0);
        }
        if (hypixelSprint.getValue().booleanValue() && sprint.getValue().booleanValue() && !AuraModule.mc.thePlayer.isCollidedHorizontally && AuraModule.mc.thePlayer.isSprinting() && AuraModule.mc.thePlayer.moveForward > 0.0f && AuraModule.mc.thePlayer.hurtTime <= 4) {
            e.setSprint(true);
        }
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent e) {
        this.resetCombatState();
        if (autoDisable.getValue().booleanValue()) {
            this.toggle();
        }
    }

    private void calculateRotations() {
        if (AuraModule.mc.thePlayer == null || target == null || rotations.getValue() == Rotations.NONE) {
            return;
        }
        if (rotationOverride) {
            return;
        }
        if (target != this.lastTarget) {
            this.smoothedBodyPoint = null;
            RotationLearnerManager.resetSmoothing();
            this.lastTarget = target;
        }
        float rotSpeed = (float)MathUtils.getRandom((Double)this.minRotSpeed.getValue(), (Double)this.maxRotSpeed.getValue());
        Vector2f rotation = RotationUtils.calculate(target, false, (Double)seekRange.getValue());
        if (rotations.getValue() == Rotations.ML && RotationLearnerManager.hasModelLoaded()) {
            rotation = RotationLearnerManager.humanize(RotationUtils.getWholeBodyRotation(target, this.smoothedBodyPoint, (Double)this.bodyEase.getValue()), 1.0f, ((Double)this.mlEase.getValue()).floatValue());
        }
        RotationManager.setRotations(rotation, (double)rotSpeed, fix.getValue() != MoveFix.NONE ? (fix.getValue() == MoveFix.SILENT ? RotationManager.MovementFix.NORMAL : RotationManager.MovementFix.TRADITIONAL) : RotationManager.MovementFix.OFF);
    }

    private void releaseBlock() {
        this.hypixelBlocking = false;
        if (AuraModule.mc.thePlayer == null) {
            return;
        }
        PacketUtils.sendPacket(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.DOWN));
        AuraModule.mc.thePlayer.stopUsingItem();
    }

    private void sendBlock() {
        if (AuraModule.mc.thePlayer == null) {
            return;
        }
        ItemStack held = AuraModule.mc.thePlayer.getHeldItem();
        if (held == null) {
            return;
        }
        PacketUtils.sendPacket(new C08PacketPlayerBlockPlacement(held));
        AuraModule.mc.thePlayer.setItemInUse(held, held.getMaxItemUseDuration());
        this.hypixelBlocking = true;
    }

    private void autoblock() {
        if (AuraModule.mc.thePlayer == null || AuraModule.mc.playerController == null) {
            return;
        }
        if (target == null || (double)AuraModule.mc.thePlayer.getDistanceToEntity(target) > (Double)blockRange.getValue() || !InventoryUtils.isHoldingSword()) {
            if (autoBlocking) {
                this.unblock();
            }
            blockTimer.reset();
            return;
        }
        if (onlyBlockIfHurt.getValue().booleanValue() && AuraModule.mc.thePlayer.hurtTime < ((Double)this.blockOnHurtTicks.getValue()).intValue()) {
            if (autoBlocking) {
                this.unblock();
            }
            return;
        }
        switch ((AutoBlock)((Object)ab.getValue())) {
            case FAKE: {
                autoBlocking = true;
                break;
            }
            case LEGIT: {
                AuraModule.mc.gameSettings.keyBindUseItem.setPressed(AuraModule.mc.thePlayer.hurtTime <= 10 && AuraModule.mc.thePlayer.hurtTime >= 6 && AuraModule.mc.thePlayer.getDistanceToEntity(target) <= 3.0f);
                autoBlocking = true;
                ++this.blockTicks;
                if (AuraModule.mc.gameSettings.keyBindUseItem.isPressed() || AuraModule.mc.thePlayer.isUsingItem()) {
                    this.blockTicks = 0;
                }
                canAttack = !BadPacketsManager.bad(false, false, false, true, false) && this.blockTicks >= 1;
                break;
            }
            case VANILLA: {
                PacketUtils.sendPacket(new C08PacketPlayerBlockPlacement(AuraModule.mc.thePlayer.getHeldItem()));
                autoBlocking = true;
                break;
            }
            case HYPIXEL: {
                boolean bl = canAttack = !BadPacketsManager.bad(false, false, false, true, false);
                if ((double)AuraModule.mc.thePlayer.getDistanceToEntity(target) <= 3.0) {
                    long remaining;
                    if (this.hypixelBlocking) {
                        this.releaseBlock();
                    }
                    if ((remaining = delay - (System.currentTimeMillis() - lastAttackStamp)) <= 50L) {
                        this.hypixelTick = 1;
                    } else if (this.hypixelTick == 1) {
                        this.sendBlock();
                        this.hypixelTick = 0;
                    }
                } else {
                    if (this.hypixelBlocking) {
                        this.releaseBlock();
                    }
                    if (this.hypixelTick > 0) {
                        this.hypixelTick = 0;
                    }
                    if (!canAttack) {
                        canAttack = !BadPacketsManager.bad(true, false, false, true, false);
                    }
                }
                autoBlocking = true;
                break;
            }
            case NCP: {
                canAttack = true;
                if (!autoBlocking) break;
                PacketUtils.sendPacket(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.DOWN));
                autoBlocking = false;
            }
        }
    }

    private void unblock() {
        if (!autoBlocking) {
            canAttack = true;
            return;
        }
        blockTimer.reset();
        this.blockTicks = -1;
        if (ab.getValue() == AutoBlock.FAKE) {
            autoBlocking = false;
            canAttack = true;
            return;
        }
        if (ab.getValue() == AutoBlock.LEGIT) {
            AuraModule.mc.gameSettings.keyBindUseItem.setPressed(false);
            autoBlocking = false;
            canAttack = true;
            return;
        }
        if (ab.getValue() == AutoBlock.HYPIXEL) {
            if (this.hypixelBlocking) {
                this.releaseBlock();
            }
            this.hypixelTick = 0;
            autoBlocking = false;
            canAttack = true;
            return;
        }
        if (InventoryUtils.isHoldingSword() && ab.getValue() != AutoBlock.LEGIT) {
            PacketUtils.sendPacket(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.DOWN));
        }
        autoBlocking = false;
        canAttack = true;
    }

    private void attack() {
        if (AuraModule.mc.thePlayer == null || AuraModule.mc.playerController == null || target == null || !canAttack) {
            return;
        }
        if (!AuraModule.hitTimerDone()) {
            return;
        }
        double dist = AuraModule.mc.thePlayer.getDistanceToEntity(target);
        if (dist <= (Double)attackRange.getValue() && !useOnlyMouse.getValue().booleanValue()) {
            if (rayCast.getValue().booleanValue() && (RayCastUtils.rayCast(RotationManager.rotations, ((Double)blockRange.getValue()).floatValue()) == null || RayCastUtils.rayCast((Vector2f)RotationManager.rotations, (double)((double)((Double)AuraModule.blockRange.getValue()).floatValue())).entityHit == null || RayCastUtils.rayCast((Vector2f)RotationManager.rotations, (double)((double)((Double)AuraModule.blockRange.getValue()).floatValue())).entityHit != target)) {
                return;
            }
            AuraModule.mc.thePlayer.swingItem();
            AuraModule.mc.playerController.attackEntity(AuraModule.mc.thePlayer, target);
            this.hitTicks = 0;
        } else if (dist <= (Double)swingRange.getValue()) {
            mc.clickMouse();
            this.hitTicks = 0;
        }
    }

    private static boolean hitTimerDone() {
        boolean returnVal = false;
        if (attackTimer.hasTimeElapsed(delay, false)) {
            returnVal = true;
            attackTimer.reset();
            lastAttackStamp = System.currentTimeMillis();
            delay = ab.getValue() == AutoBlock.LEGIT ? 200L : (ab.getValue() == AutoBlock.HYPIXEL ? 125L : (long)(1000.0 / AuraModule.getCPS()));
        }
        return returnVal;
    }

    private void resetCombatState() {
        if (autoBlocking) {
            this.unblock();
        } else {
            canAttack = true;
        }
        if (ab.getValue() == AutoBlock.HYPIXEL) {
            boolean wasBlocking = this.hypixelBlocking;
            this.hypixelBlocking = false;
            this.hypixelTick = 0;
            if (AuraModule.mc.thePlayer == null) {
                return;
            }
            if (wasBlocking || AuraModule.mc.thePlayer.isUsingItem() || AuraModule.mc.thePlayer.isBlocking()) {
                PacketUtils.sendPacket(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, EnumFacing.DOWN));
                AuraModule.mc.thePlayer.stopUsingItem();
            }
        }
        autoBlocking = false;
        this.hypixelTick = 0;
        if (SlotManager.isActive()) {
            SlotManager.swapBack();
        }
        target = null;
        this.lastTarget = null;
        this.smoothedBodyPoint = null;
        RotationLearnerManager.resetSmoothing();
        delay = 0L;
        blockTimer.reset();
        this.blockTicks = -1;
        attackTimer.reset();
    }

    @Override
    public void onEnable() {
        delay = (long)(1000.0 / AuraModule.getCPS());
        lastAttackStamp = 0L;
        canAttack = true;
        autoBlocking = false;
        this.hypixelBlocking = false;
        this.hypixelTick = 0;
        this.blockTicks = -1;
        attackTimer.reset();
        if (rotations.getValue() == Rotations.ML && !RotationLearnerManager.hasModelLoaded()) {
            Yuri.INSTANCE.getNotificationHandler().pop(this.getLabel(), "Use .rot load <name> to load a rotation model!");
        }
        super.onEnable();
    }

    private static double getCPS() {
        double minVal = (Double)min.getValue();
        double maxVal = (Double)max.getValue();
        if (maxVal <= 0.0) {
            maxVal = 1.0;
        }
        if (minVal < 0.0) {
            minVal = 0.0;
        }
        if (minVal > maxVal) {
            double t = minVal;
            minVal = maxVal;
            maxVal = t;
        }
        double cps = MathHelper.clamp_double(minVal + (maxVal - minVal) * new SecureRandom().nextDouble(), minVal, maxVal);
        return Math.max(1.0, cps);
    }

    @Override
    public void onDisable() {
        this.resetCombatState();
        super.onDisable();
    }

    static {
        autoBlocking = false;
        canAttack = true;
        rotationOverride = false;
        attackTimer = new TimerUtils();
        delay = 0L;
        lastAttackStamp = 0L;
        blockTimer = new TimerUtils();
    }

    public static enum AutoBlock {
        FAKE("Fake"),
        VANILLA("Vanilla"),
        NCP("NCP"),
        LEGIT("Legit"),
        HYPIXEL("Hypixel"),
        NONE("None");

        public final String name;

        private AutoBlock(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum Rotations {
        NORMAL("Normal"),
        ML("ML"),
        NONE("None");

        public final String name;

        private Rotations(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum MoveFix {
        NONE("None"),
        STRICT("Strict"),
        SILENT("Silent");

        public final String name;

        private MoveFix(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}

