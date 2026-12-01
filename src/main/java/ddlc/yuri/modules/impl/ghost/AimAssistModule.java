/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.modules.impl.ghost;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Random;
import ddlc.yuri.utils.player.RayCastUtils;
import ddlc.yuri.utils.player.TargetUtils;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.util.vector.Vector2f;

@ModuleInfo(label="Aim Assist", description="Smoothly aims at the closest valid target", category=ModuleCategory.GHOST)
public final class AimAssistModule
extends Module {
    private static final float SNAP_ENTER = 5.0f;
    private static final float SNAP_EXIT = 7.0f;
    private static final long MIN_ADAPTIVE_NANOS = 8333333L;
    private static final long SIMPLE_STEP_NANOS = 1000000L;
    private static final int MAX_SIMPLE_STEPS = 30;
    private final ModeProperty<AimMode> mode = new ModeProperty<AimMode>("Mode", AimMode.SIMPLE);
    private final Property<Boolean> ignoreInvisibles = new Property<Boolean>("Ignore Invisibles", false);
    private final Property<Boolean> ignoreNaked = new Property<Boolean>("Ignore Naked", false);
    private final Property<Boolean> requireMouseDown = new Property<Boolean>("Require Mouse Down", true);
    private final Property<Boolean> aimVertically = new Property<Boolean>("Aim Vertically", false);
    private final Property<Boolean> strafeIncrease = new Property<Boolean>("Strafe Increase", false);
    private final Property<Boolean> checkBlockBreak = new Property<Boolean>("Check Block Break", false);
    private final Property<Boolean> onlyWeapon = new Property<Boolean>("Swords Only", false);
    private final NumberProperty verticalSpeed = new NumberProperty("Vertical Speed", 5.0, 1.0, 10.0, 0.1, this.aimVertically::getValue);
    private final NumberProperty horizontalSpeed = new NumberProperty("Horizontal Speed", 5.0, 1.0, 10.0, 0.1);
    private final Property<Boolean> reduceOnTarget = new Property<Boolean>("Reduce On Target", false);
    private final NumberProperty reduceFactor = new NumberProperty("Reduce Factor", 0.5, 0.0, 1.0, 0.01, this.reduceOnTarget::getValue);
    private final NumberProperty maxAngle = new NumberProperty("Max Angle", 180.0, 1.0, 360.0, 1.0);
    private final NumberProperty distance = new NumberProperty("Distance", 5.0, 1.0, 8.0, 0.1);
    private final ModeProperty<TargetMode> targetMode = new ModeProperty<TargetMode>("Target Mode", TargetMode.YAW);
    private final ModeProperty<TargetArea> targetArea = new ModeProperty<TargetArea>("Target Area", TargetArea.CENTER);
    private final Random random = new Random();
    private final Random sharedRandom = new Random();
    private EntityLivingBase target;
    private boolean reduceThisTick;
    private AimMode lastMode = null;
    private int blockBreakCooldown = 0;
    private int retargetCounter = 0;
    private long lastSimpleNanos = 0L;
    private int randomOffsetX;
    private int randomOffsetY;
    private int driftX;
    private int driftY;
    private int swapTickCounter;
    private int sampleCounter;
    private float hMouseAcc;
    private float vMouseAcc;
    private float hVel;
    private float vVel;
    private float hVelBuf;
    private float vVelBuf;
    private float yawBoost;
    private float pitchBoost;
    private double driftTimer;
    private double prevTargetX = Double.NaN;
    private double prevTargetZ = Double.NaN;
    private double targetX;
    private double targetY;
    private double targetZ;
    private double lastAngleDiff;
    private boolean prevOnLeft;
    private boolean prevAbove;
    private float pitchVelocity;
    private float lastYawDiff;
    private float pendingPitch;
    private float pendingYaw;
    private float airFactor;
    private float lastPlayerPitch;
    private float pitchBias;
    private float overshoot;
    private float driftPos;
    private float driftVelocity;
    private float aimStrength;
    private float yawVelocity;
    private float yawBias;
    private float lastTargetPitch;
    private float driftTarget;
    private float driftNoise;
    private float lastYawSign;
    private float lastPitchSign;
    private float yawFlickTicks;
    private float pitchFlickTicks;
    private float yawAccel;
    private float pitchAccel;
    private float lastTargetYaw;
    private float lastPlayerYaw;
    private float lastPitchDiff;
    private float adVerticalVelocity;
    private double predictedX;
    private double predictedY;
    private double predictedZ;
    private double leadX;
    private double leadY;
    private double leadZ;
    private double aimX;
    private double aimY;
    private double aimZ;
    private double lastGroundEyeY;
    private double lastEyeY;
    private long lastFrameNanos;
    private long driftNextNanos;
    private long noiseStartNanos;
    private boolean aimPointInitialized;
    private boolean predictionInitialized;
    private boolean yawSnapped;
    private boolean pitchSnapped;
    private boolean initialized;

    @EventHook
    public void onTick(ClientTickEvent e) {
        if (this.reduceOnTarget.getValue().booleanValue() && mc.thePlayer != null) {
            MovingObjectPosition hit = RayCastUtils.rayCast(new Vector2f(mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch), (Double)this.distance.getValue());
            this.reduceThisTick = hit != null && this.target != null && hit.entityHit == this.target;
        }
    }

    private float getHSpeed() {
        float speed = ((Double)this.horizontalSpeed.getValue()).floatValue();
        return this.reduceOnTarget.getValue().booleanValue() && this.reduceThisTick ? speed * (1.0f - ((Double)this.reduceFactor.getValue()).floatValue()) : speed;
    }

    private float getVSpeed() {
        float speed = ((Double)this.verticalSpeed.getValue()).floatValue();
        return this.reduceOnTarget.getValue().booleanValue() && this.reduceThisTick ? speed * (1.0f - ((Double)this.reduceFactor.getValue()).floatValue()) : speed;
    }

    @Override
    public void onEnable() {
        this.fullReset();
        super.onEnable();
    }

    @Override
    public void onDisable() {
        this.fullReset();
        super.onDisable();
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        this.fullReset();
    }

    private void fullReset() {
        this.target = null;
        this.resetSimple();
        this.resetAdaptive();
        this.lastMode = null;
        this.lastSimpleNanos = 0L;
        this.retargetCounter = 0;
    }

    @EventHook
    public void onRender2D(Render2DEvent event) {
        float[] delta;
        if (AimAssistModule.mc.thePlayer == null || AimAssistModule.mc.theWorld == null || AimAssistModule.mc.currentScreen != null) {
            return;
        }
        int steps = 1;
        if (this.mode.getValue() == AimMode.SIMPLE) {
            long now = System.nanoTime();
            if (this.lastSimpleNanos == 0L) {
                this.lastSimpleNanos = now;
            } else {
                long elapsed = now - this.lastSimpleNanos;
                steps = (int)Math.max(1L, Math.min(30L, elapsed / 1000000L));
                this.lastSimpleNanos = elapsed > 30000000L ? now : (this.lastSimpleNanos += (long)steps * 1000000L);
            }
        } else {
            this.lastSimpleNanos = 0L;
        }
        for (int i = 0; i < steps; ++i) {
            this.tick();
            if (this.target == null) break;
        }
        if (this.target == null) {
            return;
        }
        float[] fArray = delta = this.mode.getValue() == AimMode.SIMPLE ? this.drainSimple() : this.drainAdaptive();
        if (delta[0] != 0.0f || delta[1] != 0.0f) {
            AimAssistModule.mc.thePlayer.setAngles(delta[0], delta[1]);
        }
    }

    private float[] drainSimple() {
        this.hMouseAcc += (float)this.driftX;
        this.vMouseAcc += (float)this.driftY;
        int hs = (int)this.hMouseAcc;
        int vs = (int)this.vMouseAcc;
        this.hMouseAcc -= (float)hs;
        this.vMouseAcc -= (float)vs;
        this.driftX = 0;
        this.driftY = 0;
        float scale = this.sensitivityScale();
        return new float[]{(float)hs * scale, (float)vs * scale};
    }

    private float[] drainAdaptive() {
        EntityLivingBase t = this.target;
        boolean yawSnapEnabled = this.getHSpeed() > 20.0f;
        boolean pitchSnapEnabled = this.aimVertically.getValue() != false && this.getVSpeed() > 20.0f;
        boolean snapYaw = yawSnapEnabled && this.yawSnapped;
        boolean snapPitch = pitchSnapEnabled && this.pitchSnapped;
        int yawSteps = snapYaw ? Math.round(this.pendingYaw) : (int)this.pendingYaw;
        int pitchSteps = snapPitch ? Math.round(this.pendingPitch) : (int)this.pendingPitch;
        float remainingYaw = snapYaw ? 0.0f : this.pendingYaw - (float)yawSteps;
        float remainingPitch = snapPitch ? 0.0f : this.pendingPitch - (float)pitchSteps;
        float scale = this.sensitivityScale();
        float dx = (float)yawSteps * scale;
        float dy = -((float)pitchSteps) * scale;
        if ((snapYaw || snapPitch) && t != null) {
            EntityPlayerSP player = AimAssistModule.mc.thePlayer;
            double[] p = this.resolveAimPoint(player, t, false);
            double ddx = p[0] - player.posX;
            double ddz = p[2] - player.posZ;
            double ddy = p[1] - (player.posY + (double)player.getEyeHeight());
            double flat = Math.sqrt(ddx * ddx + ddz * ddz);
            float ty = (float)(Math.toDegrees(Math.atan2(ddz, ddx)) - 90.0);
            float tp = (float)(-Math.toDegrees(Math.atan2(ddy, Math.max(flat, 1.0E-4))));
            if (snapYaw) {
                dx = MathHelper.wrapAngleTo180_float(ty - player.rotationYaw) / 0.15f;
            }
            if (snapPitch) {
                dy = -MathHelper.wrapAngleTo180_float(tp - player.rotationPitch) / 0.15f;
            }
        }
        this.pendingYaw = remainingYaw;
        this.pendingPitch = remainingPitch;
        return new float[]{dx, dy};
    }

    private void tick() {
        boolean need;
        AimMode m = (AimMode)((Object)this.mode.getValue());
        if (m != this.lastMode) {
            this.lastMode = m;
            this.clearState();
        }
        if (!this.canAim()) {
            this.clearState();
            return;
        }
        EntityLivingBase cur = this.target;
        if (cur != null && (cur.isDead || cur.getHealth() <= 0.0f)) {
            this.clearState();
            cur = null;
        }
        boolean mouse = this.requireMouseDown.getValue();
        boolean down = AimAssistModule.mc.gameSettings.keyBindAttack.isKeyDown();
        if (mouse && !down) {
            this.clearState();
            return;
        }
        if (cur != null && (double)AimAssistModule.mc.thePlayer.getDistanceToEntity(cur) > (Double)this.distance.getValue()) {
            this.clearState();
            cur = null;
        }
        need = mouse ? down && cur == null : ++this.retargetCounter > 700 || cur == null || !this.isValidTarget(cur);
        if (need) {
            EntityLivingBase candidate = this.findBestTarget();
            if (cur == null || !cur.equals(candidate)) {
                this.resetCurrentMode();
            }
            this.target = candidate;
            cur = candidate;
            this.retargetCounter = 0;
        }
        if (cur == null || AimAssistModule.mc.currentScreen != null) {
            this.clearState();
            return;
        }
        if (m == AimMode.SIMPLE) {
            this.updateVelocityBuffers();
            this.applySimple(cur);
        } else {
            this.updateAdaptive(cur);
        }
    }

    private void clearState() {
        this.target = null;
        this.resetCurrentMode();
    }

    private void resetCurrentMode() {
        if (this.mode.getValue() == AimMode.SIMPLE) {
            this.resetSimple();
        } else {
            this.resetAdaptive();
        }
    }

    private boolean canAim() {
        if (AimAssistModule.mc.thePlayer == null || AimAssistModule.mc.playerController == null) {
            return false;
        }
        if (this.checkBlockBreak.getValue().booleanValue()) {
            MovingObjectPosition over = AimAssistModule.mc.objectMouseOver;
            if (over != null && over.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
                this.blockBreakCooldown = 250;
                return false;
            }
            if (this.blockBreakCooldown > 0) {
                --this.blockBreakCooldown;
            }
            if (this.blockBreakCooldown > 0) {
                return false;
            }
        }
        return this.passesItemFilter();
    }

    private boolean passesItemFilter() {
        return !this.onlyWeapon.getValue().booleanValue() || TargetUtils.holdingWeapon();
    }

    private boolean isValidTarget(EntityLivingBase e) {
        EntityPlayerSP p = AimAssistModule.mc.thePlayer;
        // players only; friends, bots and teammates (IgnoreTeam) are filtered by TargetUtils
        if (!TargetUtils.isEnemy(e, this.ignoreInvisibles.getValue(), this.ignoreNaked.getValue())) {
            return false;
        }
        if (p.getDistanceToEntity(e) >= ((Double)this.distance.getValue()).floatValue()) {
            return false;
        }
        if (this.yawAngleTo(e) > ((Double)this.maxAngle.getValue()).floatValue() / 2.0f) {
            return false;
        }
        return e != p.ridingEntity;
    }

    private EntityLivingBase findBestTarget() {
        ArrayList<EntityLivingBase> list = new ArrayList<EntityLivingBase>();
        for (Entity o : new ArrayList<Entity>(AimAssistModule.mc.theWorld.loadedEntityList)) {
            if (!(o instanceof EntityLivingBase) || !this.isValidTarget((EntityLivingBase)o)) continue;
            list.add((EntityLivingBase)o);
        }
        if (list.isEmpty()) {
            return null;
        }
        list.sort(Comparator.comparingDouble(this::sortKey));
        return (EntityLivingBase)list.get(0);
    }

    private double sortKey(EntityLivingBase e) {
        double dist = AimAssistModule.mc.thePlayer.getDistanceToEntity(e);
        switch ((TargetMode)((Object)this.targetMode.getValue())) {
            case YAW: {
                return this.yawAngleTo(e);
            }
            case DISTANCE: {
                return dist;
            }
            case THREAT: {
                return e instanceof EntityPlayer ? (double)(-e.getTotalArmorValue()) : 1000.0 + dist;
            }
            case ARMOR: {
                return e instanceof EntityPlayer ? (double)e.getTotalArmorValue() : 1000.0 + dist;
            }
        }
        return e.getHealth();
    }

    private float sensitivityScale() {
        float s = AimAssistModule.mc.gameSettings.mouseSensitivity * 0.6f + 0.2f;
        return s * s * s * 8.0f;
    }

    private float yawTo(double fromX, double fromZ, double toX, double toZ) {
        return (float)(Math.atan2(toZ - fromZ, toX - fromX) * 180.0 / Math.PI) - 90.0f;
    }

    private float yawAngleTo(EntityLivingBase e) {
        EntityPlayerSP p = AimAssistModule.mc.thePlayer;
        return Math.abs(MathHelper.wrapAngleTo180_float(this.yawTo(p.posX, p.posZ, e.posX, e.posZ) - p.rotationYaw));
    }

    private int verticalDiff(EntityPlayerSP p, double x, double y, double z) {
        double dx = x - p.posX;
        double dz = z - p.posZ;
        double dy = y - (p.posY + (double)p.getEyeHeight());
        double flat = Math.sqrt(dx * dx + dz * dz);
        float pitch = (float)(-Math.toDegrees(Math.atan2(dy, Math.max(flat, 1.0E-4))));
        return (int)(pitch - p.rotationPitch);
    }

    private double[] closestPoint(EntityPlayerSP p, EntityLivingBase t) {
        Vec3 eyes = p.getPositionEyes(1.0f);
        AxisAlignedBB bb = t.getEntityBoundingBox();
        return new double[]{MathHelper.clamp_double(eyes.xCoord, bb.minX, bb.maxX), MathHelper.clamp_double(eyes.yCoord, bb.minY, bb.maxY), MathHelper.clamp_double(eyes.zCoord, bb.minZ, bb.maxZ)};
    }

    private double randomRange(double lo, double hi) {
        return lo + this.sharedRandom.nextDouble() * (hi - lo);
    }

    private void resetSimple() {
        this.hMouseAcc = 0.0f;
        this.vMouseAcc = 0.0f;
        this.randomOffsetX = 0;
        this.randomOffsetY = 0;
        this.driftX = 0;
        this.driftY = 0;
        this.prevTargetX = Double.NaN;
        this.prevTargetZ = Double.NaN;
    }

    private void updateVelocityBuffers() {
        ++this.swapTickCounter;
        if (this.swapTickCounter > 10) {
            this.vVelBuf = this.vVel;
            this.hVel = this.hVelBuf;
            this.hVelBuf = 0.0f;
            this.vVel = 0.0f;
            this.swapTickCounter = 0;
        }
    }

    private void updateDrift() {
        this.driftTimer += 1.0;
        if (this.driftTimer >= (double)(250 + this.random.nextInt(50))) {
            this.driftTimer = -100 + this.random.nextInt(50);
            this.randomOffsetX = -1 + this.random.nextInt(3);
            this.randomOffsetY = -1 + this.random.nextInt(3);
        }
        int hStep = this.randomOffsetX;
        int vStep = this.randomOffsetY;
        if (this.random.nextInt(10) < 2) {
            hStep = 0;
        }
        if (this.random.nextInt(10) < 2) {
            vStep = 0;
        }
        if (this.driftTimer < 0.0) {
            hStep = 0;
            vStep = 0;
        }
        if (this.random.nextInt(20) == 1) {
            this.driftX += hStep;
            this.driftY += vStep;
        }
        if (this.hMouseAcc > 0.0f && this.driftX < 0 || this.hMouseAcc < 0.0f && this.driftX > 0) {
            this.driftX = 0;
        }
    }

    private void queueHorizontal(EntityLivingBase t, float adjustment) {
        if (adjustment != 0.0f) {
            adjustment *= 5.0f;
            float speed = this.getHSpeed();
            float angleDifference = this.yawAngleTo(t);
            if (angleDifference <= 10.0f) {
                this.pitchBoost = speed;
            }
            if (this.pitchBoost > 0.0f) {
                speed -= this.pitchBoost / 3.0f;
                this.pitchBoost -= angleDifference / 200.0f;
            }
            this.hMouseAcc += speed * adjustment;
        } else {
            this.hMouseAcc = 0.0f;
        }
    }

    private void queueVertical(float adjustment, float angleDifference) {
        if (adjustment != 0.0f) {
            adjustment *= 5.0f;
            float speed = this.getVSpeed();
            float abs = Math.abs(angleDifference);
            if (abs <= 10.0f) {
                this.yawBoost = speed;
            }
            if (this.yawBoost > 0.0f) {
                speed -= this.yawBoost / 3.0f;
                this.yawBoost -= abs / 200.0f;
            }
            this.vMouseAcc += speed * adjustment;
        } else {
            this.vMouseAcc = 0.0f;
        }
    }

    private void applySimple(EntityLivingBase t) {
        boolean strafingAway;
        EntityPlayerSP player = AimAssistModule.mc.thePlayer;
        this.updateDrift();
        this.targetX = t.posX;
        this.targetY = t.posY + (double)t.height * 0.65;
        this.targetZ = t.posZ;
        if (this.targetArea.getValue() == TargetArea.CLOSEST) {
            double[] closest = this.closestPoint(player, t);
            double mx = t.posX - t.lastTickPosX;
            double mz = t.posZ - t.lastTickPosZ;
            double px = closest[0] - mx;
            double pz = closest[2] - mz;
            float partial = AimAssistModule.mc.timer.renderPartialTicks;
            this.targetX = px + (closest[0] - px) * (double)partial;
            this.targetZ = pz + (closest[2] - pz) * (double)partial;
        }
        double motionX = Double.isNaN(this.prevTargetX) ? 0.0 : this.targetX - this.prevTargetX;
        double motionZ = Double.isNaN(this.prevTargetZ) ? 0.0 : this.targetZ - this.prevTargetZ;
        this.prevTargetX = this.targetX;
        this.prevTargetZ = this.targetZ;
        float viewYaw = player.rotationYaw;
        double predX = this.targetX + motionX * 1.7;
        double predZ = this.targetZ + motionZ * 1.7;
        float yawDiff = MathHelper.wrapAngleTo180_float(this.yawTo(player.posX, player.posZ, predX, predZ) - viewYaw);
        double hDiff = Math.abs(yawDiff);
        boolean onLeft = yawDiff < 0.0f;
        int vDiff = this.verticalDiff(player, this.targetX, this.targetY, this.targetZ);
        boolean above = vDiff < 0;
        int vDead = Math.abs(vDiff) - 10;
        float hForce = 1.0f;
        float vForce = 1.0f;
        hForce = (float)((double)hForce + this.randomRange(0.0, 2.0));
        hForce = (float)((double)hForce + hDiff / 50.0);
        vForce = (float)((double)vForce + this.randomRange(0.0, 2.0));
        vForce += (float)Math.abs(vDead) / 50.0f;
        if (Math.abs(hDiff - this.lastAngleDiff) > 6.0) {
            hForce = (float)((double)hForce + hDiff / 35.0);
        }
        double proximity = Math.max(0.0, (double)((9.0f - player.getDistanceToEntity(t)) / 2.5f - 2.0f));
        hForce = (float)((double)hForce + proximity);
        float strafe = player.movementInput.moveStrafe;
        strafingAway = onLeft ? strafe < 0.0f : strafe > 0.0f;
        if (this.strafeIncrease.getValue().booleanValue() && strafingAway) {
            hForce = (float)((double)hForce * 1.6);
        }
        if (player.getDistanceToEntity(t) < 0.5f) {
            hForce /= 5.0f;
        }
        float hAccel = hForce / 90.0f * (onLeft ? -1.0f : 1.0f);
        float vAccel = vForce / 90.0f * (above ? 1.0f : -1.0f);
        if (hDiff < 5.0) {
            boolean strafingToward;
            hAccel = 0.0f;
            this.hVel *= 0.7f;
            strafingToward = onLeft ? strafe > 0.0f : strafe < 0.0f;
            if (strafingToward) {
                this.hVel *= 0.5f;
            }
        }
        if (onLeft != this.prevOnLeft) {
            this.hVel = -this.hVel;
            this.hVelBuf = -this.hVelBuf;
            this.hMouseAcc = 0.0f;
        }
        if (above != this.prevAbove) {
            this.vVelBuf = -this.vVelBuf;
            this.vVel = -this.vVel;
            this.vMouseAcc = 0.0f;
        }
        if (vDead < 5) {
            vAccel = 0.0f;
            this.vVelBuf *= 0.7f;
        }
        this.hVelBuf += hAccel;
        this.vVel += vAccel;
        float smoothedH = this.hVel;
        float smoothedV = this.vVelBuf;
        if (Math.abs(smoothedH) > 10.0f) {
            this.hVelBuf = 0.0f;
            this.hVel = 0.0f;
            return;
        }
        float hAdjust = smoothedH * 0.15f;
        if (hDiff <= 9.0) {
            hAdjust = (float)((double)hAdjust / (10.0 - hDiff));
        }
        if (Float.isNaN(hAdjust)) {
            this.hVelBuf = 0.0f;
            this.hVel = 0.0f;
            return;
        }
        this.queueHorizontal(t, hAdjust);
        if (this.aimVertically.getValue().booleanValue()) {
            float vAdjust = (float)((double)smoothedV * 0.15);
            if (Float.isNaN(vAdjust)) {
                this.vVel = 0.0f;
                this.vVelBuf = 0.0f;
                return;
            }
            this.queueVertical(vAdjust, vDiff);
        }
        this.prevAbove = above;
        this.prevOnLeft = onLeft;
        ++this.sampleCounter;
        if (this.sampleCounter > 10) {
            this.lastAngleDiff = hDiff;
            this.sampleCounter = 0;
        }
    }

    private void resetAdaptive() {
        this.pendingYaw = 0.0f;
        this.pendingPitch = 0.0f;
        this.yawSnapped = false;
        this.pitchSnapped = false;
        this.yawBias = 0.0f;
        this.pitchBias = 0.0f;
        this.yawVelocity = 0.0f;
        this.pitchVelocity = 0.0f;
        this.lastYawDiff = 0.0f;
        this.lastPitchDiff = 0.0f;
        this.lastTargetYaw = 0.0f;
        this.lastTargetPitch = 0.0f;
        this.yawAccel = 0.0f;
        this.pitchAccel = 0.0f;
        this.lastPlayerYaw = 0.0f;
        this.lastPlayerPitch = 0.0f;
        this.initialized = false;
        this.lastFrameNanos = 0L;
        this.aimPointInitialized = false;
        this.aimX = 0.0;
        this.aimY = 0.0;
        this.aimZ = 0.0;
        this.leadX = 0.0;
        this.leadY = 0.0;
        this.leadZ = 0.0;
        this.aimStrength = 0.0f;
        this.yawFlickTicks = 0.0f;
        this.pitchFlickTicks = 0.0f;
        this.lastYawSign = 0.0f;
        this.lastPitchSign = 0.0f;
        this.overshoot = 0.0f;
        this.lastEyeY = 0.0;
        this.lastGroundEyeY = 0.0;
        this.adVerticalVelocity = 0.0f;
        this.airFactor = 0.0f;
        this.predictionInitialized = false;
        this.predictedX = 0.0;
        this.predictedY = 0.0;
        this.predictedZ = 0.0;
        this.noiseStartNanos = System.nanoTime();
        this.driftPos = 0.0f;
        this.driftVelocity = 0.0f;
        this.driftTarget = 0.0f;
        this.driftNoise = 0.0f;
        this.driftNextNanos = 0L;
    }

    private double[] resolveAimPoint(EntityPlayerSP player, EntityLivingBase t, boolean smooth) {
        double eyeY = player.posY + (double)player.getEyeHeight();
        AxisAlignedBB bb = t.getEntityBoundingBox();
        double minY = bb.minY;
        double maxY = bb.maxY;
        double height = maxY - minY;
        double centerY = minY + height * 0.65;
        double airborne = Math.min(0.85, (double)this.airFactor);
        double eyeOffset = 0.1 + airborne;
        double eyeAligned = Math.max(minY + 0.01, Math.min(maxY - 0.01, eyeY - eyeOffset));
        double centerBlend = Math.max(0.0, Math.min(1.0, airborne / 0.55));
        double ty = eyeAligned + (centerY - eyeAligned) * centerBlend;
        ty = Math.max(minY + 0.01, Math.min(maxY - 0.01, ty));
        if (this.targetArea.getValue() == TargetArea.CLOSEST) {
            double[] closest = this.closestPoint(player, t);
            double cy = Math.max(minY + 0.01, Math.min(maxY - 0.01, closest[1] - eyeOffset));
            cy += (centerY - cy) * centerBlend;
            cy = Math.max(minY + 0.01, Math.min(maxY - 0.01, cy));
            double rx = closest[0];
            double ry = cy;
            double rz = closest[2];
            if (smooth) {
                if (this.predictionInitialized) {
                    rx = this.predictedX + (rx - this.predictedX) * 0.35;
                    ry = this.predictedY + (ry - this.predictedY) * 0.35;
                    rz = this.predictedZ + (rz - this.predictedZ) * 0.35;
                }
                this.predictedX = rx;
                this.predictedY = ry;
                this.predictedZ = rz;
                this.predictionInitialized = true;
            }
            return new double[]{rx, ry, rz};
        }
        return new double[]{t.posX, ty, t.posZ};
    }

    private static float smoothStep(float edge0, float edge1, float value) {
        float n = Math.max(0.0f, Math.min(1.0f, (value - edge0) / (edge1 - edge0)));
        return n * n * (3.0f - 2.0f * n);
    }

    private static float lerp(float factor, float start, float end) {
        return start + factor * (end - start);
    }

    private static boolean shouldSnap(boolean enabled, boolean snapped, float angleDifference) {
        if (!enabled) {
            return false;
        }
        return snapped ? angleDifference <= 7.0f : angleDifference <= 5.0f;
    }

    private float computePitchDrift(float playerPitch, float deltaTime, long nowNanos) {
        float strength = 0.65f + 0.35f * this.aimStrength;
        if (this.driftNextNanos == 0L || nowNanos >= this.driftNextNanos) {
            float amplitude = AimAssistModule.lerp(strength, 0.05f, 0.15f);
            float correction = playerPitch > 22.0f ? -0.18f : (playerPitch < -22.0f ? 0.18f : 0.0f);
            this.driftTarget = (this.random.nextFloat() * 2.0f - 1.0f) * amplitude + correction;
            this.driftTarget = Math.max(-0.5f, Math.min(0.5f, this.driftTarget));
            long intervalMillis = 300L + (long)this.random.nextInt(420);
            this.driftNextNanos = nowNanos + intervalMillis * 1000000L;
        }
        float spring = AimAssistModule.lerp(strength, 2.0f, 5.0f);
        float damping = (float)Math.pow(0.04f, deltaTime);
        this.driftVelocity += (this.driftTarget - this.driftPos) * spring * deltaTime;
        this.driftVelocity *= damping;
        this.driftPos += this.driftVelocity * deltaTime;
        float limit = AimAssistModule.lerp(strength, 0.45f, 0.8f);
        if (this.driftPos > limit) {
            this.driftPos = limit;
            this.driftVelocity = Math.min(0.0f, this.driftVelocity);
        } else if (this.driftPos < -limit) {
            this.driftPos = -limit;
            this.driftVelocity = Math.max(0.0f, this.driftVelocity);
        }
        this.driftNoise += (this.random.nextFloat() * 2.0f - 1.0f - this.driftNoise) * Math.max(0.02f, Math.min(0.18f, deltaTime * 5.0f));
        float elapsed = (float)(nowNanos - this.noiseStartNanos) / 1.0E9f;
        float noise = (float)(Math.sin((double)elapsed * 8.7 + 0.4) * (double)0.35f + Math.sin((double)elapsed * 13.1 + 2.2) * (double)0.22f + Math.sin((double)elapsed * 19.6 + 1.1) * (double)0.12f + (double)(this.driftNoise * 0.3f));
        float restoring = -this.driftPos * AimAssistModule.lerp(strength, 1.4f, 3.0f);
        float output = this.driftVelocity * 0.25f + restoring + noise * AimAssistModule.lerp(strength, 0.35f, 0.9f);
        float pitchLimitScale = 1.0f - 0.85f * AimAssistModule.smoothStep(72.0f, 88.0f, Math.abs(playerPitch));
        float outputLimit = AimAssistModule.lerp(strength, 0.25f, 0.55f) * pitchLimitScale;
        return Math.max(-outputLimit, Math.min(outputLimit, output));
    }

    private void updateAdaptive(EntityLivingBase t) {
        double maxLag;
        float deltaTime;
        long nowNanos = System.nanoTime();
        if (this.initialized && this.lastFrameNanos != 0L && nowNanos - this.lastFrameNanos < 8333333L) {
            return;
        }
        boolean yawSnapEnabled = this.getHSpeed() > 20.0f;
        boolean pitchSnapEnabled = this.aimVertically.getValue() != false && this.getVSpeed() > 20.0f;
        boolean snapYaw = yawSnapEnabled && this.yawSnapped;
        boolean snapPitch = pitchSnapEnabled && this.pitchSnapped;
        boolean closest = this.targetArea.getValue() == TargetArea.CLOSEST;
        EntityPlayerSP player = AimAssistModule.mc.thePlayer;
        if (!this.initialized || this.lastFrameNanos == 0L) {
            deltaTime = 0.016666668f;
        } else {
            deltaTime = (float)(nowNanos - this.lastFrameNanos) / 1.0E9f;
            deltaTime = Math.max(0.008333334f, Math.min(0.12f, deltaTime));
        }
        this.lastFrameNanos = nowNanos;
        double[] resolved = this.resolveAimPoint(player, t, true);
        double resolvedX = resolved[0];
        double resolvedY = resolved[1];
        double resolvedZ = resolved[2];
        double targetMotionX = t.posX - t.lastTickPosX;
        double targetMotionY = t.posY - t.lastTickPosY;
        double targetMotionZ = t.posZ - t.lastTickPosZ;
        double relMotionX = targetMotionX - player.motionX;
        double relMotionY = targetMotionY - player.motionY;
        double relMotionZ = targetMotionZ - player.motionZ;
        double targetLeadX = targetMotionX + relMotionX * 0.08;
        double targetLeadY = targetMotionY + relMotionY * 0.1;
        double targetLeadZ = targetMotionZ + relMotionZ * 0.08;
        if (!this.aimPointInitialized) {
            this.aimX = resolvedX;
            this.aimY = resolvedY;
            this.aimZ = resolvedZ;
            this.leadX = targetLeadX;
            this.leadY = targetLeadY;
            this.leadZ = targetLeadZ;
            this.aimPointInitialized = true;
        }
        double targetHSpeed = Math.sqrt(targetMotionX * targetMotionX + targetMotionZ * targetMotionZ);
        double relHSpeed = Math.sqrt(relMotionX * relMotionX + relMotionZ * relMotionZ);
        double targetDistance = player.getDistanceToEntity(t);
        double baseSmoothing = closest ? 0.3 : 0.28;
        double aimSmoothing = Math.max(0.08, Math.min(0.75, baseSmoothing + Math.min(0.35, relHSpeed * 0.5)));
        double leadMotionScale = targetHSpeed + relHSpeed * 0.25;
        double leadSmoothing = Math.max(0.12, Math.min(0.68, 0.18 + Math.min(0.42, leadMotionScale * 0.72)));
        double frameScale = Math.max(0.45, Math.min(2.4, (double)deltaTime * 60.0));
        double aimBlend = 1.0 - Math.pow(1.0 - aimSmoothing, frameScale);
        double leadBlend = 1.0 - Math.pow(1.0 - leadSmoothing, frameScale);
        this.aimX += (resolvedX - this.aimX) * aimBlend;
        this.aimY += (resolvedY - this.aimY) * aimBlend;
        this.aimZ += (resolvedZ - this.aimZ) * aimBlend;
        this.leadX += (targetLeadX - this.leadX) * leadBlend;
        this.leadY += (targetLeadY - this.leadY) * leadBlend;
        this.leadZ += (targetLeadZ - this.leadZ) * leadBlend;
        double lagX = resolvedX - this.aimX;
        double lagZ = resolvedZ - this.aimZ;
        double hLag = Math.sqrt(lagX * lagX + lagZ * lagZ);
        if (hLag > (maxLag = 0.3 + targetHSpeed * 1.3 + relHSpeed * 0.4)) {
            this.aimX = resolvedX;
            this.aimY = resolvedY;
            this.aimZ = resolvedZ;
            this.leadX = targetLeadX;
            this.leadY = targetLeadY;
            this.leadZ = targetLeadZ;
        }
        double leadAmount = 0.35 + targetDistance * 0.045 + targetHSpeed * 0.95 + Math.min(0.18, relHSpeed * 0.12);
        leadAmount = Math.max(0.1, Math.min(1.05, leadAmount));
        double distanceLeadScale = Math.max(0.0, Math.min(1.0, (targetDistance - 0.8) / 2.5));
        leadAmount *= 0.3 + 0.7 * distanceLeadScale;
        leadAmount = Math.max(0.05, leadAmount);
        double playerX = player.posX;
        double playerZ = player.posZ;
        double playerEyeY = player.posY + (double)player.getEyeHeight();
        float measuredVV = 0.0f;
        if (this.initialized && this.lastEyeY != 0.0) {
            measuredVV = (float)((playerEyeY - this.lastEyeY) / (double)deltaTime);
        }
        this.adVerticalVelocity += (measuredVV - this.adVerticalVelocity) * 0.65f;
        this.lastEyeY = playerEyeY;
        if (player.onGround) {
            this.lastGroundEyeY = playerEyeY;
            this.airFactor *= 0.35f;
        } else {
            if (this.lastGroundEyeY == 0.0) {
                this.lastGroundEyeY = playerEyeY;
            }
            double airborneHeight = Math.max(0.0, playerEyeY - this.lastGroundEyeY);
            float velocityAir = (float)Math.min(0.7, Math.max(0.0, (double)this.adVerticalVelocity) * 0.34);
            float heightAir = (float)Math.min(0.82, airborneHeight * 0.58);
            this.airFactor = Math.max(this.airFactor * 0.92f, Math.max(velocityAir, heightAir));
        }
        double adjustedAimX = this.aimX;
        double adjustedAimZ = this.aimZ;
        double verticalAimDelta = this.aimY - playerEyeY;
        double verticalOffsetScale = Math.max(0.0, Math.min(1.0, Math.abs(verticalAimDelta) / 0.7));
        double verticalLeadAmount = Math.min(leadAmount, 0.7 + targetDistance * 0.04);
        double verticalLeadScale = 0.28 + 0.52 * verticalOffsetScale;
        double verticalLead = this.leadY * verticalLeadAmount * verticalLeadScale;
        double verticalLeadLimit = 0.16 + targetDistance * 0.055;
        verticalLead = Math.max(-verticalLeadLimit, Math.min(verticalLeadLimit, verticalLead));
        double adjustedAimY = this.aimY + verticalLead;
        if (snapYaw) {
            adjustedAimX = resolvedX;
            adjustedAimZ = resolvedZ;
        }
        if (snapPitch) {
            adjustedAimY = resolvedY;
        }
        double aimDeltaX = adjustedAimX - playerX;
        double aimDeltaZ = adjustedAimZ - playerZ;
        double aimDeltaY = adjustedAimY - playerEyeY;
        double hAimDistance = Math.sqrt(aimDeltaX * aimDeltaX + aimDeltaZ * aimDeltaZ);
        float targetYaw = (float)(Math.toDegrees(Math.atan2(aimDeltaZ, aimDeltaX)) - 90.0);
        float targetPitch = (float)(-Math.toDegrees(Math.atan2(aimDeltaY, Math.max(hAimDistance, 1.0E-4))));
        float viewYaw = player.rotationYaw;
        if (this.initialized) {
            float yawTargetChange = Math.abs(MathHelper.wrapAngleTo180_float(targetYaw - this.lastTargetYaw));
            float pitchTargetChange = Math.abs(MathHelper.wrapAngleTo180_float(targetPitch - this.lastTargetPitch));
            float abruptThreshold = closest ? 20.0f : 12.0f;
            float maxTargetChange = Math.max(yawTargetChange, pitchTargetChange);
            float abruptFactor = Math.max(0.0f, Math.min(1.0f, (maxTargetChange - abruptThreshold) / 50.0f));
            this.overshoot = Math.max(this.overshoot, abruptFactor);
            if (abruptFactor > 0.3f) {
                this.aimStrength *= 0.3f;
                this.aimX = resolvedX;
                this.aimY = resolvedY;
                this.aimZ = resolvedZ;
            }
            float yawRateScale = 1.0f + Math.min(2.0f, yawTargetChange / 60.0f);
            float pitchRateScale = 1.0f + Math.min(2.0f, pitchTargetChange / 60.0f);
            float maxYawRate = (120.0f + (float)(relHSpeed * 700.0)) * yawRateScale;
            float maxPitchRate = (95.0f + (float)(Math.abs(this.leadY) * 550.0)) * pitchRateScale;
            float viewYawDifference = Math.abs(MathHelper.wrapAngleTo180_float(targetYaw - viewYaw));
            float wideTurn = AimAssistModule.smoothStep(10.0f, 35.0f, viewYawDifference);
            maxYawRate *= 1.0f + wideTurn * 1.5f;
            maxYawRate = Math.max(90.0f, Math.min(1080.0f, maxYawRate));
            maxPitchRate = Math.max(70.0f, Math.min(500.0f, maxPitchRate));
            float yawStep = MathHelper.wrapAngleTo180_float(targetYaw - this.lastTargetYaw);
            float pitchStep = MathHelper.wrapAngleTo180_float(targetPitch - this.lastTargetPitch);
            if (!snapYaw) {
                yawStep = Math.max(-maxYawRate * deltaTime, Math.min(maxYawRate * deltaTime, yawStep));
            }
            if (!snapPitch) {
                pitchStep = Math.max(-maxPitchRate * deltaTime, Math.min(maxPitchRate * deltaTime, pitchStep));
            }
            targetYaw = this.lastTargetYaw + yawStep;
            targetPitch = this.lastTargetPitch + pitchStep;
        }
        float overshootDecay = (float)Math.pow(0.02, deltaTime);
        this.overshoot *= overshootDecay;
        if (this.overshoot < 0.01f) {
            this.overshoot = 0.0f;
        }
        float overshootMultiplier = 1.0f + 3.0f * this.overshoot;
        float playerYaw = viewYaw;
        float playerPitch = player.rotationPitch;
        float yawError = MathHelper.wrapAngleTo180_float(targetYaw - playerYaw);
        float pitchError = MathHelper.wrapAngleTo180_float(targetPitch - playerPitch);
        if (!this.aimVertically.getValue().booleanValue()) {
            pitchError = 0.0f;
        }
        float absYawError = Math.abs(yawError);
        float absPitchError = Math.abs(pitchError);
        float combinedError = (float)Math.sqrt(absYawError * absYawError + absPitchError * absPitchError);
        this.yawSnapped = AimAssistModule.shouldSnap(yawSnapEnabled, this.yawSnapped, absYawError);
        this.pitchSnapped = AimAssistModule.shouldSnap(pitchSnapEnabled, this.pitchSnapped, absPitchError);
        snapYaw = yawSnapEnabled && this.yawSnapped;
        snapPitch = pitchSnapEnabled && this.pitchSnapped;
        float desiredStrength = 1.0f - AimAssistModule.smoothStep(1.5f, 8.0f, combinedError);
        if (this.initialized) {
            float closingSpeed = -(absYawError - Math.abs(this.lastYawDiff)) / deltaTime;
            float closingAdjustment = Math.max(-0.3f, Math.min(0.3f, closingSpeed / 20.0f));
            desiredStrength += closingAdjustment;
            desiredStrength = Math.max(0.0f, Math.min(1.0f, desiredStrength));
        }
        float strengthBlend = desiredStrength > this.aimStrength ? Math.max(0.01f, Math.min(0.25f, deltaTime * 3.0f)) : Math.max(0.05f, Math.min(0.8f, deltaTime * 20.0f));
        this.aimStrength += (desiredStrength - this.aimStrength) * strengthBlend;
        float currentStrength = this.aimStrength;
        float smoothedTargetYawRate = 0.0f;
        float smoothedTargetPitchRate = 0.0f;
        float playerYawRate = 0.0f;
        float playerPitchRate = 0.0f;
        if (this.initialized) {
            float targetYawRate = MathHelper.wrapAngleTo180_float(targetYaw - this.lastTargetYaw) / deltaTime;
            float targetPitchRate = MathHelper.wrapAngleTo180_float(targetPitch - this.lastTargetPitch) / deltaTime;
            playerYawRate = MathHelper.wrapAngleTo180_float(playerYaw - this.lastPlayerYaw) / deltaTime;
            playerPitchRate = MathHelper.wrapAngleTo180_float(playerPitch - this.lastPlayerPitch) / deltaTime;
            float accelBlend = Math.max(0.05f, Math.min(0.45f, deltaTime * 12.0f));
            this.yawAccel += (targetYawRate - this.yawAccel) * accelBlend;
            this.pitchAccel += (targetPitchRate - this.pitchAccel) * accelBlend;
            smoothedTargetYawRate = this.yawAccel;
            smoothedTargetPitchRate = this.pitchAccel;
        }
        float hSpeed = this.getHSpeed() * 0.75f;
        float vSpeed = this.getVSpeed() * 0.75f;
        float hSpeedFactor = Math.max(0.0f, Math.min(1.0f, (hSpeed - 10.0f) / 90.0f));
        float vSpeedFactor = Math.max(0.0f, Math.min(1.0f, (vSpeed - 10.0f) / 90.0f));
        if (Math.signum(yawError) != Math.signum(this.lastYawDiff) && Math.abs(yawError) > 0.1f && Math.abs(this.lastYawDiff) > 0.1f) {
            this.yawBias *= 0.3f;
        }
        if (Math.signum(pitchError) != Math.signum(this.lastPitchDiff) && Math.abs(pitchError) > 0.1f && Math.abs(this.lastPitchDiff) > 0.1f) {
            this.pitchBias *= 0.3f;
        }
        float squaredStrength = currentStrength * currentStrength;
        this.yawBias += yawError * deltaTime * squaredStrength * (1.0f - hSpeedFactor);
        this.pitchBias += pitchError * deltaTime * squaredStrength * (1.0f - vSpeedFactor);
        float biasRetention = 1.0f - (1.0f - currentStrength) * Math.max(0.0f, Math.min(0.5f, deltaTime * 5.0f));
        this.yawBias *= biasRetention;
        this.pitchBias *= biasRetention;
        float yawBiasLimit = 15.0f * (1.0f - hSpeedFactor * 0.9f);
        float pitchBiasLimit = 10.0f * (1.0f - vSpeedFactor * 0.9f);
        this.yawBias = Math.max(-yawBiasLimit, Math.min(yawBiasLimit, this.yawBias));
        this.pitchBias = Math.max(-pitchBiasLimit, Math.min(pitchBiasLimit, this.pitchBias));
        float yawErrorVelocity = this.initialized ? (yawError - this.lastYawDiff) / deltaTime : 0.0f;
        float pitchErrorVelocity = this.initialized ? (pitchError - this.lastPitchDiff) / deltaTime : 0.0f;
        float velocityBlend = 0.15f;
        this.yawVelocity = this.yawVelocity * (1.0f - velocityBlend) + yawErrorVelocity * velocityBlend;
        this.pitchVelocity = this.pitchVelocity * (1.0f - velocityBlend) + pitchErrorVelocity * velocityBlend;
        float flickThreshold = closest ? 1.5f : 0.5f;
        float yawSign = Math.signum(yawError);
        this.yawFlickTicks = yawSign != this.lastYawSign && Math.abs(yawError) > flickThreshold ? Math.min(this.yawFlickTicks + 1.0f, 8.0f) : Math.max(0.0f, this.yawFlickTicks - deltaTime * 3.0f);
        this.lastYawSign = yawSign;
        float pitchSign = Math.signum(pitchError);
        this.pitchFlickTicks = pitchSign != this.lastPitchSign && Math.abs(pitchError) > flickThreshold ? Math.min(this.pitchFlickTicks + 1.0f, 8.0f) : Math.max(0.0f, this.pitchFlickTicks - deltaTime * 3.0f);
        this.lastPitchSign = pitchSign;
        float yawFlickFactor = Math.max(0.0f, Math.min(1.0f, this.yawFlickTicks / 5.0f));
        float pitchFlickFactor = Math.max(0.0f, Math.min(1.0f, this.pitchFlickTicks / 5.0f));
        float limitedH = Math.min(hSpeed, 10.0f);
        float limitedV = Math.min(vSpeed, 10.0f);
        float hGainInput = (limitedH - 1.0f) / 9.0f;
        float vGainInput = (limitedV - 1.0f) / 9.0f;
        hGainInput *= hGainInput;
        vGainInput *= vGainInput;
        float hGainScale = 0.15f + 0.85f * Math.max(0.0f, Math.min(1.0f, hGainInput));
        float vGainScale = 0.15f + 0.85f * Math.max(0.0f, Math.min(1.0f, vGainInput));
        float yawErrorGain = AimAssistModule.lerp(currentStrength, 8.0f, 2.5f + limitedH * 0.15f) * hGainScale;
        float pitchErrorGain = AimAssistModule.lerp(currentStrength, 7.0f, 2.2f + limitedV * 0.13f) * vGainScale;
        float yawBiasGain = AimAssistModule.lerp(currentStrength, 0.15f, 0.8f + limitedH * 0.04f) * hGainScale;
        float pitchBiasGain = AimAssistModule.lerp(currentStrength, 0.12f, 0.65f + limitedV * 0.035f) * vGainScale;
        float yawVelocityGain = AimAssistModule.lerp(currentStrength, 0.08f, 0.25f) * hGainScale;
        float pitchVelocityGain = AimAssistModule.lerp(currentStrength, 0.06f, 0.2f) * vGainScale;
        float targetYawRateGain = (0.85f + limitedH * 0.015f) * hGainScale;
        float targetPitchRateGain = (0.82f + limitedV * 0.013f) * vGainScale;
        float playerYawCompensation = AimAssistModule.lerp(currentStrength, 0.1f, 0.3f);
        float playerPitchCompensation = AimAssistModule.lerp(currentStrength, 0.08f, 0.25f);
        pitchErrorGain *= 1.0f - 0.6f * pitchFlickFactor;
        pitchVelocityGain *= 1.0f + 2.0f * pitchFlickFactor;
        float yawRate = (yawErrorGain *= 1.0f - 0.6f * yawFlickFactor) * yawError + yawBiasGain * this.yawBias + (yawVelocityGain *= 1.0f + 2.0f * yawFlickFactor) * this.yawVelocity + targetYawRateGain * smoothedTargetYawRate - playerYawCompensation * playerYawRate;
        float pitchRate = 0.0f;
        if (this.aimVertically.getValue().booleanValue()) {
            pitchRate = pitchErrorGain * pitchError + pitchBiasGain * this.pitchBias + pitchVelocityGain * this.pitchVelocity + targetPitchRateGain * smoothedTargetPitchRate - playerPitchCompensation * playerPitchRate;
        } else {
            this.pitchBias = 0.0f;
            this.pitchVelocity = 0.0f;
        }
        if (!snapPitch) {
            pitchRate += this.computePitchDrift(playerPitch, deltaTime, nowNanos);
        }
        float strafeMultiplier = 1.0f;
        float strafeInput = player.movementInput.moveStrafe;
        if (this.strafeIncrease.getValue().booleanValue() && Math.abs(strafeInput) > 0.01f) {
            boolean strafingAway;
            boolean targetToRight = yawError > 0.0f;
            boolean bl = strafingAway = targetToRight && strafeInput < 0.0f || !targetToRight && strafeInput > 0.0f;
            if (strafingAway) {
                strafeMultiplier = 1.15f;
            }
        }
        yawRate *= strafeMultiplier;
        float wideYawScale = AimAssistModule.smoothStep(8.0f, 40.0f, absYawError);
        float wideTurnMultiplier = 1.0f + wideYawScale * 2.5f;
        float yawBaseLimit = (22.0f + limitedH * 15.0f) * hGainScale * overshootMultiplier * wideTurnMultiplier;
        float pitchBaseLimit = (18.0f + limitedV * 13.0f) * vGainScale * overshootMultiplier;
        float yawMotionLimit = (Math.abs(smoothedTargetYawRate) * 0.4f + 18.0f) * (0.35f + hGainScale * 0.65f) * wideTurnMultiplier;
        float pitchMotionLimit = (Math.abs(smoothedTargetPitchRate) * 0.38f + 14.0f) * (0.35f + vGainScale * 0.65f);
        float maxYawOutput = Math.min(400.0f * overshootMultiplier * wideTurnMultiplier, Math.max(yawBaseLimit, yawMotionLimit));
        float maxPitchOutput = Math.min(300.0f * overshootMultiplier, Math.max(pitchBaseLimit, pitchMotionLimit));
        yawRate = Math.max(-maxYawOutput, Math.min(maxYawOutput, yawRate));
        pitchRate = Math.max(-maxPitchOutput, Math.min(maxPitchOutput, pitchRate));
        float distanceScale = AimAssistModule.smoothStep(0.5f, 3.0f, (float)targetDistance);
        float wideTurnBase = AimAssistModule.lerp(wideYawScale, 0.15f, 0.65f);
        float yawDistanceMultiplier = AimAssistModule.lerp(currentStrength, wideTurnBase + (1.0f - wideTurnBase) * distanceScale, 0.4f + 0.6f * distanceScale);
        float pitchDistanceMultiplier = AimAssistModule.lerp(currentStrength, 0.2f + 0.8f * distanceScale, 0.45f + 0.55f * distanceScale);
        yawRate *= yawDistanceMultiplier;
        pitchRate *= pitchDistanceMultiplier;
        float noiseT = (float)(nowNanos - this.noiseStartNanos) / 1.0E9f;
        float hfYaw = (float)(Math.sin((double)noiseT * 62.83) * 0.4 + Math.sin((double)noiseT * 47.12) * 0.25 + Math.sin((double)noiseT * 78.54) * 0.15);
        float hfPitch = (float)(Math.sin((double)noiseT * 56.55 + 1.3) * 0.35 + Math.sin((double)noiseT * 43.98 + 0.7) * 0.2 + Math.sin((double)noiseT * 72.26 + 2.1) * 0.12);
        float mfYaw = (float)(Math.sin((double)noiseT * 12.57) * 0.8 + Math.sin((double)noiseT * 7.85) * 0.5);
        float mfPitch = (float)(Math.sin((double)noiseT * 10.47 + 0.9) * 0.6 + Math.sin((double)noiseT * 5.65 + 1.8) * 0.4);
        float lfYaw = (float)(Math.sin((double)noiseT * 1.26) * 0.3);
        float lfPitch = (float)(Math.sin((double)noiseT * 0.94 + 0.5) * 0.2);
        float noiseStrength = 0.15f + 0.85f * currentStrength;
        float speedNoiseScale = 0.5f + 0.5f * (1.0f - hGainInput);
        float yawNoise = (hfYaw + mfYaw + lfYaw) * noiseStrength * speedNoiseScale * 1.5f;
        float pitchNoise = (hfPitch + mfPitch + lfPitch) * noiseStrength * speedNoiseScale;
        if (!snapYaw) {
            yawRate += yawNoise;
        }
        if (this.aimVertically.getValue().booleanValue() && !snapPitch) {
            pitchRate += pitchNoise;
        }
        float yawFrameDelta = yawRate * deltaTime;
        float pitchFrameDelta = pitchRate * deltaTime;
        float mouseAngleUnit = this.sensitivityScale() * 0.15f;
        if (mouseAngleUnit > 1.0E-5f) {
            float pitchBlend;
            float yawUnits = yawFrameDelta / mouseAngleUnit;
            float pitchUnits = pitchFrameDelta / mouseAngleUnit;
            float f = pitchBlend = this.aimVertically.getValue() != false ? vSpeedFactor : 0.0f;
            if (snapYaw) {
                this.pendingYaw = 0.0f;
            }
            if (snapPitch) {
                this.pendingPitch = 0.0f;
            }
            if (!snapYaw) {
                if (hSpeedFactor > 0.0f) {
                    float targetYawUnits = yawError / mouseAngleUnit;
                    float yawCorrection = targetYawUnits - this.pendingYaw;
                    float maxYawCorrection = hSpeed * 2.0f;
                    yawCorrection = Math.max(-maxYawCorrection, Math.min(maxYawCorrection, yawCorrection));
                    this.pendingYaw += yawUnits * (1.0f - hSpeedFactor) + yawCorrection * hSpeedFactor;
                } else {
                    this.pendingYaw += yawUnits;
                }
            }
            if (!snapPitch) {
                if (pitchBlend > 0.0f) {
                    float targetPitchUnits = this.aimVertically.getValue() != false ? pitchError / mouseAngleUnit : 0.0f;
                    float pitchCorrection = targetPitchUnits - this.pendingPitch;
                    float maxPitchCorrection = vSpeed * 2.0f;
                    pitchCorrection = Math.max(-maxPitchCorrection, Math.min(maxPitchCorrection, pitchCorrection));
                    this.pendingPitch += pitchUnits * (1.0f - pitchBlend) + pitchCorrection * pitchBlend;
                } else {
                    this.pendingPitch += pitchUnits;
                }
            }
        }
        if (!this.initialized) {
            this.initialized = true;
        }
        this.lastYawDiff = yawError;
        this.lastPitchDiff = pitchError;
        this.lastTargetYaw = targetYaw;
        this.lastTargetPitch = targetPitch;
        this.lastPlayerYaw = playerYaw;
        this.lastPlayerPitch = playerPitch;
    }

    public static enum TargetArea {
        CENTER("Center"),
        CLOSEST("Closest");

        public final String name;

        private TargetArea(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum TargetMode {
        YAW("Yaw"),
        DISTANCE("Distance"),
        ARMOR("Armor"),
        THREAT("Threat"),
        HEALTH("Health");

        public final String name;

        private TargetMode(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum AimMode {
        SIMPLE("Simple"),
        ADAPTIVE("Adaptive");

        public final String name;

        private AimMode(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}

