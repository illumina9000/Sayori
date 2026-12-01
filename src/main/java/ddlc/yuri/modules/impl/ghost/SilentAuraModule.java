package ddlc.yuri.modules.impl.ghost;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.player.PlayerUtils;
import ddlc.yuri.utils.player.TargetUtils;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.input.Mouse;

/**
 * Killaura built only from "human" inputs: the view is turned with mouse-sized steps (like Aim
 * Assist) and attacks are real left clicks (like Auto Clicker), so nothing is sent that a player
 * couldn't produce with their own hands.
 */
@ModuleInfo(label="Silent Aura", description="Killaura made from mouse movement and clicks, as undetectable as Aim Assist and Auto Clicker", category=ModuleCategory.GHOST)
public final class SilentAuraModule
extends Module {
    private final NumberProperty minAps = new NumberProperty("Min Attacks/s", 6.0, 1.0, 20.0, 0.5);
    private final NumberProperty maxAps = new NumberProperty("Max Attacks/s", 13.0, 1.0, 20.0, 0.5);
    private final NumberProperty aimSpeed = new NumberProperty("Aim Speed", 7.0, 1.0, 10.0, 0.1);
    private final NumberProperty aimRange = new NumberProperty("Aim Range", 4.5, 3.0, 8.0, 0.1);
    private final NumberProperty extraSwing = new NumberProperty("Extra Swing Distance", 3.0, 0.0, 5.0, 0.1);
    private final NumberProperty fov = new NumberProperty("FOV", 180.0, 30.0, 360.0, 5.0);
    private final Property<Boolean> aimVertically = new Property<Boolean>("Aim Vertically", true);
    private final Property<Boolean> onlyWeapon = new Property<Boolean>("Swords Only", false);
    private final Property<Boolean> ignoreInvisibles = new Property<Boolean>("Ignore Invisibles", false);
    private final Property<Boolean> ignoreNaked = new Property<Boolean>("Ignore Naked", false);
    private final Property<Boolean> throughWalls = new Property<Boolean>("Through Walls", false);
    private final Property<Boolean> pauseOnBlocks = new Property<Boolean>("Pause While Mining", true);
    private EntityLivingBase target;
    private long lastFrame;
    private float yawAcc;
    private float pitchAcc;
    private long nextClick;
    private boolean missedLastClick;

    @EventHook
    public void onRender2D(Render2DEvent event) {
        long now = System.nanoTime();
        float dt = this.lastFrame == 0L ? 0.016f : Math.min(0.05f, (float)(now - this.lastFrame) / 1.0E9f);
        this.lastFrame = now;
        if (mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null || !this.canUse()) {
            this.target = null;
            return;
        }
        this.target = this.findTarget();
        if (this.target == null) {
            return;
        }
        EntityPlayerSP player = mc.thePlayer;
        Vec3 aim = this.aimPoint(this.target);
        double dx = aim.xCoord - player.posX;
        double dz = aim.zCoord - player.posZ;
        double dy = aim.yCoord - (player.posY + (double)player.getEyeHeight());
        float wantedYaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float wantedPitch = (float)(-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
        float yawDiff = MathHelper.wrapAngleTo180_float(wantedYaw - player.rotationYaw);
        float pitchDiff = this.aimVertically.getValue() != false ? wantedPitch - player.rotationPitch : 0.0f;
        MovingObjectPosition over = mc.objectMouseOver;
        boolean onTarget = over != null && over.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY && over.entityHit == this.target;
        if (onTarget && Math.abs(yawDiff) < 6.0f) {
            // already on them: only drift a little so the crosshair doesn't sit perfectly still
            yawDiff *= 0.15f;
            pitchDiff *= 0.15f;
        }
        float k = (float)((Double)this.aimSpeed.getValue() / 10.0 * 0.35);
        float fraction = (float)(1.0 - Math.pow(1.0f - Math.min(0.9f, k), dt * 60.0f));
        fraction *= 0.85f + ThreadLocalRandom.current().nextFloat() * 0.3f;
        float sens = mc.gameSettings.mouseSensitivity * 0.6f + 0.2f;
        float scale = sens * sens * sens * 8.0f;
        float degreesPerPixel = scale * 0.15f;
        this.yawAcc += yawDiff * fraction / degreesPerPixel;
        this.pitchAcc += -pitchDiff * fraction / degreesPerPixel;
        int pixelsX = (int)this.yawAcc;
        int pixelsY = (int)this.pitchAcc;
        this.yawAcc -= (float)pixelsX;
        this.pitchAcc -= (float)pixelsY;
        if (pixelsX != 0 || pixelsY != 0) {
            player.setAngles((float)pixelsX * scale, (float)pixelsY * scale);
        }
    }

    @EventHook
    public void onTick(ClientTickEvent event) {
        this.setSuffix(((Double)this.minAps.getValue()).intValue() + "-" + ((Double)this.maxAps.getValue()).intValue() + " APS");
        if (this.missedLastClick) {
            // a swing at air normally locks clicking for 10 ticks; a real player could still click
            mc.leftClickCounter = 0;
            this.missedLastClick = false;
        }
        if (mc.thePlayer == null || this.target == null || mc.currentScreen != null || !mc.inGameHasFocus) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < this.nextClick) {
            return;
        }
        MovingObjectPosition over = mc.objectMouseOver;
        boolean onTarget = over != null && over.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY && over.entityHit == this.target;
        double reach = 3.0 + (Double)this.extraSwing.getValue();
        if (!onTarget && (mc.thePlayer.getDistanceToEntity(this.target) > reach || TargetUtils.yawDistance(this.target) > 35.0f)) {
            return;
        }
        KeyBinding.onTick(mc.gameSettings.keyBindAttack.getKeyCode());
        this.missedLastClick = !onTarget;
        this.nextClick = now + (long)(1000.0 / this.nextAps());
    }

    private boolean canUse() {
        if (mc.thePlayer.isUsingItem()) {
            return false;
        }
        if (this.pauseOnBlocks.getValue().booleanValue() && Mouse.isButtonDown(0) && mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            return false;
        }
        return !this.onlyWeapon.getValue().booleanValue() || TargetUtils.holdingWeapon();
    }

    private EntityLivingBase findTarget() {
        double range = (Double)this.aimRange.getValue();
        float halfFov = ((Double)this.fov.getValue()).floatValue() / 2.0f;
        if (this.isValid(this.target, range, halfFov)) {
            return this.target;
        }
        EntityLivingBase best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || !this.isValid((EntityLivingBase)entity, range, halfFov)) continue;
            double score = (double)TargetUtils.yawDistance(entity) + (double)mc.thePlayer.getDistanceToEntity(entity) * 8.0;
            if (!(score < bestScore)) continue;
            bestScore = score;
            best = (EntityLivingBase)entity;
        }
        return best;
    }

    private boolean isValid(EntityLivingBase entity, double range, float halfFov) {
        if (entity == null || !TargetUtils.isEnemy(entity, this.ignoreInvisibles.getValue(), this.ignoreNaked.getValue()) || (double)mc.thePlayer.getDistanceToEntity(entity) > range) {
            return false;
        }
        if (TargetUtils.yawDistance(entity) > halfFov) {
            return false;
        }
        return this.throughWalls.getValue() != false || PlayerUtils.canSeeEntity(entity);
    }

    private Vec3 aimPoint(EntityLivingBase entity) {
        Vec3 eyes = mc.thePlayer.getPositionEyes(1.0f);
        AxisAlignedBB bb = entity.getEntityBoundingBox();
        double inset = 0.1;
        double x = MathHelper.clamp_double(eyes.xCoord, bb.minX + inset, bb.maxX - inset);
        double y = MathHelper.clamp_double(eyes.yCoord, bb.minY + 0.4, bb.maxY - 0.2);
        double z = MathHelper.clamp_double(eyes.zCoord, bb.minZ + inset, bb.maxZ - inset);
        return new Vec3(x, y, z);
    }

    private double nextAps() {
        double min = (Double)this.minAps.getValue();
        double max = Math.max(min, (Double)this.maxAps.getValue());
        double value = ThreadLocalRandom.current().nextGaussian() * ((max - min) / 4.0) + (min + max) / 2.0;
        return Math.max(1.0, Math.max(min, Math.min(max, value)));
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        this.target = null;
    }

    @Override
    public void onEnable() {
        this.target = null;
        this.lastFrame = 0L;
        this.yawAcc = 0.0f;
        this.pitchAcc = 0.0f;
    }
}
