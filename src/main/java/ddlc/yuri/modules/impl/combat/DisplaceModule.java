/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.modules.impl.combat;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.MotionEvent;
import ddlc.yuri.api.events.impl.player.PlayerAttackEvent;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.events.impl.render.Render3DEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.managers.impl.BadPacketsManager;
import ddlc.yuri.managers.impl.RotationManager;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.modules.impl.combat.AuraModule;
import java.util.Random;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

@ModuleInfo(label="Displace", description="Offsets your hit angle to change the knockback direction of your target", category=ModuleCategory.COMBAT)
public final class DisplaceModule
extends Module {
    private static final int MAX_HOLD_TICKS = 3;
    private final ModeProperty<Mode> mode = new ModeProperty<Mode>("Mode", Mode.VOID);
    private final NumberProperty angle = new NumberProperty("Angle", 45.0, 5.0, 90.0, 1.0);
    private final NumberProperty range = new NumberProperty("Range", 3.0, 3.0, 6.0, 0.1);
    private final NumberProperty cooldown = new NumberProperty("Cooldown", 1.0, 0.0, 5.0, 0.1);
    private final NumberProperty maxHurtTime = new NumberProperty("Max Hurt Time", 3.0, 0.0, 10.0, 1.0);
    private final Property<Boolean> onlyKnockbackItems = new Property<Boolean>("Only Knockback Items", false);
    private final Property<Boolean> renderArrow = new Property<Boolean>("Render Arrow", true);
    private final Random random = new Random();
    private EntityLivingBase hitTarget = null;
    private boolean armed = false;
    private boolean finishing = false;
    private boolean overriding = false;
    private int waitTicks = 0;
    private float heldYaw = 0.0f;
    private float heldPitch = 0.0f;
    private long lastAt = 0L;
    private boolean arrow = false;
    private long arrowAt = 0L;
    private double arrowX;
    private double arrowY;
    private double arrowZ;
    private double dirX;
    private double dirZ;

    @EventHook
    public void onPreUpdate(PreUpdateEvent event) {
        if (DisplaceModule.mc.thePlayer == null || DisplaceModule.mc.theWorld == null) {
            this.reset();
            return;
        }
        AuraModule aura = Yuri.INSTANCE.getModuleManager().getModule(AuraModule.class);
        if (aura == null || !aura.isEnabled()) {
            this.reset();
            return;
        }
        if (this.armed) {
            if (this.hitTarget == null || this.hitTarget.isDead || (double)DisplaceModule.mc.thePlayer.getDistanceToEntity(this.hitTarget) > (Double)this.range.getValue() + 1.0) {
                this.reset();
                return;
            }
            if (this.waitTicks >= 3 || BadPacketsManager.bad()) {
                this.reset();
                return;
            }
            ++this.waitTicks;
            AuraModule.rotationOverride = true;
            RotationManager.setRotations(new float[]{this.heldYaw, this.heldPitch}, 10.0, RotationManager.MovementFix.NORMAL);
            return;
        }
        EntityLivingBase target = AuraModule.target;
        if (target == null || !this.canDisplace(target)) {
            return;
        }
        if (BadPacketsManager.bad()) {
            return;
        }
        float offset = this.pickOffset(target);
        if (Float.isNaN(offset)) {
            return;
        }
        float[] aim = this.aimRotations(target);
        this.heldYaw = aim[0] + offset;
        this.heldPitch = aim[1];
        this.hitTarget = target;
        this.lastAt = System.currentTimeMillis();
        this.waitTicks = 0;
        this.armed = true;
        this.overriding = true;
        AuraModule.rotationOverride = true;
        RotationManager.setRotations(new float[]{this.heldYaw, this.heldPitch}, 10.0, RotationManager.MovementFix.NORMAL);
    }

    @EventHook
    public void onAttack(PlayerAttackEvent event) {
        if (!this.armed || event.target == null || event.target != this.hitTarget) {
            return;
        }
        if (this.renderArrow.getValue().booleanValue()) {
            this.setArrow(event.target, this.heldYaw);
        }
        this.armed = false;
        this.finishing = true;
    }

    @EventHook
    public void onMotion(MotionEvent event) {
        if (event.isPre()) {
            return;
        }
        if (this.finishing) {
            this.finishing = false;
            this.hitTarget = null;
            this.release();
        }
    }

    @EventHook
    public void onRender3D(Render3DEvent event) {
        if (!this.arrow || !this.renderArrow.getValue().booleanValue() || DisplaceModule.mc.thePlayer == null) {
            return;
        }
        long l = System.currentTimeMillis() - this.arrowAt;
        if (l > 600L) {
            this.arrow = false;
            return;
        }
        double alpha = 1.0;
        double t = this.clamp01((double)l / 100.0);
        alpha *= 0.08 + 0.92 * (t * t * (3.0 - 2.0 * t));
        if (l > 500L) {
            double f = this.clamp01((double)(l - 500L) / 100.0);
            alpha *= 1.0 - 0.92 * (f * f * (3.0 - 2.0 * f));
        }
        double p = this.clamp01((double)l / 450.0);
        double inv = 1.0 - p;
        double eased = 1.0 - inv * inv * inv;
        double bob = Math.sin((double)l * 0.015) * 0.02 * (0.4 + 0.6 * alpha);
        double dist = 0.8 * eased;
        double x = this.arrowX - DisplaceModule.mc.getRenderManager().viewerPosX + this.dirX * dist;
        double y = this.arrowY - DisplaceModule.mc.getRenderManager().viewerPosY + bob;
        double z = this.arrowZ - DisplaceModule.mc.getRenderManager().viewerPosZ + this.dirZ * dist;
        double yaw = Math.toDegrees(Math.atan2(-this.dirZ, this.dirX));
        int fill = (int)(225.0 * alpha) << 24 | 0xFFFFFF;
        int outline = (int)(255.0 * alpha) << 24 | 0xF6F6F6;
        int shadow = (int)(140.0 * alpha) << 24 | 0x5081A;
        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
        GL11.glDisable(2929);
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate((float)yaw, 0.0f, 1.0f, 0.0f);
        GL11.glPushMatrix();
        GL11.glTranslated(0.0384, -0.0192, -0.02);
        this.color(shadow);
        this.drawShaft(1.01, 7);
        this.drawHead(1.01, 4);
        GL11.glPopMatrix();
        this.color(fill);
        this.drawShaft(1.0, 7);
        this.drawHead(1.0, 4);
        GL11.glEnable(2848);
        GL11.glLineWidth(2.0f);
        this.color(outline);
        this.drawShaft(1.0, 2);
        this.drawHead(1.0, 2);
        GL11.glDisable(2848);
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GL11.glEnable(2929);
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.popMatrix();
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        this.reset();
    }

    @Override
    public void onDisable() {
        this.reset();
        this.arrow = false;
        super.onDisable();
    }

    private void drawShaft(double s, int glMode) {
        GL11.glBegin(glMode);
        GL11.glVertex3d(-0.2784 * s, -0.0816 * s, 0.0);
        GL11.glVertex3d(0.0, -0.0288 * s, 0.0);
        GL11.glVertex3d(0.0, 0.0288 * s, 0.0);
        GL11.glVertex3d(-0.2784 * s, 0.0816 * s, 0.0);
        GL11.glEnd();
    }

    private void drawHead(double s, int glMode) {
        GL11.glBegin(glMode);
        GL11.glVertex3d(0.0, -0.144 * s, 0.0);
        GL11.glVertex3d(0.288 * s, 0.0, 0.0);
        GL11.glVertex3d(0.0, 0.144 * s, 0.0);
        GL11.glEnd();
    }

    private void color(int c) {
        GlStateManager.color((float)(c >> 16 & 0xFF) / 255.0f, (float)(c >> 8 & 0xFF) / 255.0f, (float)(c & 0xFF) / 255.0f, (float)(c >> 24 & 0xFF) / 255.0f);
    }

    private double clamp01(double v) {
        return v < 0.0 ? 0.0 : Math.min(v, 1.0);
    }

    private void setArrow(Entity entity, float yaw) {
        double rad = Math.toRadians(yaw);
        this.dirX = -Math.sin(rad);
        this.dirZ = Math.cos(rad);
        this.arrowX = entity.posX + this.dirX * 0.8;
        this.arrowY = entity.posY + 1.2;
        this.arrowZ = entity.posZ + this.dirZ * 0.8;
        this.arrowAt = System.currentTimeMillis();
        this.arrow = true;
    }

    private boolean canDisplace(EntityLivingBase target) {
        if (target.isDead) {
            return false;
        }
        if (!(target instanceof EntityPlayer)) {
            return false;
        }
        if ((double)DisplaceModule.mc.thePlayer.getDistanceToEntity(target) > (Double)this.range.getValue()) {
            return false;
        }
        if (target.hurtTime > ((Double)this.maxHurtTime.getValue()).intValue()) {
            return false;
        }
        int knockback = EnchantmentHelper.getKnockbackModifier(DisplaceModule.mc.thePlayer);
        if (!DisplaceModule.mc.thePlayer.isSprinting() && knockback == 0) {
            return false;
        }
        if (this.onlyKnockbackItems.getValue().booleanValue() && knockback == 0) {
            return false;
        }
        long wait = (long)((Double)this.cooldown.getValue() * 1000.0) - 20L;
        return System.currentTimeMillis() - this.lastAt >= wait;
    }

    private float pickOffset(EntityLivingBase target) {
        boolean left;
        float a = ((Double)this.angle.getValue()).floatValue();
        switch ((Mode)((Object)this.mode.getValue())) {
            case LEFT: {
                left = true;
                break;
            }
            case RIGHT: {
                left = false;
                break;
            }
            case RANDOM: {
                left = this.random.nextBoolean();
                break;
            }
            default: {
                int side = this.voidSide(target, a);
                if (side == -1) {
                    return Float.NaN;
                }
                left = side == 0;
            }
        }
        float jitter = this.random.nextFloat() * 10.0f - 5.0f;
        return (left ? -a : a) + jitter;
    }

    private int voidSide(EntityLivingBase target, float a) {
        float baseYaw = this.aimRotations(target)[0];
        for (int side = 0; side < 2; ++side) {
            float yaw = baseYaw + (side == 0 ? -a : a);
            double rad = Math.toRadians(yaw);
            double x = target.posX + -Math.sin(rad) * 2.0;
            double z = target.posZ + Math.cos(rad) * 2.0;
            int startY = MathHelper.floor_double(target.posY) - 1;
            boolean ground = false;
            for (int y = startY; y >= Math.max(0, startY - 8); --y) {
                if (DisplaceModule.mc.theWorld.getBlockState(new BlockPos(x, (double)y, z)).getBlock().getMaterial() == Material.air) continue;
                ground = true;
                break;
            }
            if (ground) continue;
            return side;
        }
        return -1;
    }

    private float[] aimRotations(EntityLivingBase target) {
        double x = target.posX - DisplaceModule.mc.thePlayer.posX;
        double y = target.posY + (double)target.getEyeHeight() - 0.2 - (DisplaceModule.mc.thePlayer.posY + (double)DisplaceModule.mc.thePlayer.getEyeHeight());
        double z = target.posZ - DisplaceModule.mc.thePlayer.posZ;
        double dist = MathHelper.sqrt_double(x * x + z * z);
        float yaw = (float)(Math.atan2(z, x) * 180.0 / Math.PI) - 90.0f;
        float pitch = (float)(-(Math.atan2(y, dist) * 180.0 / Math.PI));
        return new float[]{DisplaceModule.mc.thePlayer.rotationYaw + MathHelper.wrapAngleTo180_float(yaw - DisplaceModule.mc.thePlayer.rotationYaw), DisplaceModule.mc.thePlayer.rotationPitch + MathHelper.wrapAngleTo180_float(pitch - DisplaceModule.mc.thePlayer.rotationPitch)};
    }

    private void release() {
        if (this.overriding) {
            AuraModule.rotationOverride = false;
            this.overriding = false;
        }
    }

    private void reset() {
        this.armed = false;
        this.finishing = false;
        this.waitTicks = 0;
        this.hitTarget = null;
        this.release();
    }

    public static enum Mode {
        LEFT("Left"),
        RIGHT("Right"),
        RANDOM("Random"),
        VOID("Void");

        public final String name;

        private Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}

