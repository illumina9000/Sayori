/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.modules.impl.combat.velocity.impl;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.events.impl.client.PacketReceivedEvent;
import ddlc.yuri.api.events.impl.client.PacketSendEvent;
import ddlc.yuri.api.events.impl.player.StrafeEvent;
import ddlc.yuri.managers.impl.BadPacketsManager;
import ddlc.yuri.managers.impl.RotationManager;
import ddlc.yuri.managers.impl.TargetManager;
import ddlc.yuri.modules.impl.combat.AuraModule;
import ddlc.yuri.modules.impl.combat.VelocityModule;
import ddlc.yuri.modules.impl.combat.velocity.VelocityMode;
import ddlc.yuri.modules.impl.ghost.ClutchModule;
import ddlc.yuri.modules.impl.misc.AntiBotModule;
import ddlc.yuri.modules.impl.player.BreakerModule;
import ddlc.yuri.modules.impl.player.ScaffoldModule;
import ddlc.yuri.utils.player.FriendUtils;
import ddlc.yuri.utils.player.PlayerUtils;
import ddlc.yuri.utils.player.RotationUtils;
import ddlc.yuri.utils.player.packet.PacketUtils;
import ddlc.yuri.utils.player.TargetUtils;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C0APacketAnimation;
import net.minecraft.network.play.server.S12PacketEntityVelocity;

public class LegitVelocity
implements VelocityMode {
    private static final double CLOSE_RANGE = 3.0;
    private static final double ROTATION_SPEED = 18.0;
    private static final int USE_ITEM_DELAY = 1;
    private final VelocityModule parent;
    private int reduceTicksCounter = -1;
    private int lastAttackTick = -1;
    private boolean shouldJump;
    private boolean isCancellingAction;
    private Entity pendingAttack;
    private int useItemTicks;

    public LegitVelocity(VelocityModule parent) {
        this.parent = parent;
    }

    @Override
    public void onTick(ClientTickEvent event) {
        if (LegitVelocity.mc.thePlayer == null || LegitVelocity.mc.theWorld == null) {
            return;
        }
        int n = this.useItemTicks = LegitVelocity.mc.thePlayer.isUsingItem() ? 0 : this.useItemTicks + 1;
        if (this.pendingAttack != null && this.useItemTicks >= 1) {
            Entity target = this.pendingAttack;
            this.pendingAttack = null;
            if (LegitVelocity.mc.currentScreen == null && this.isValidTarget(target) && LegitVelocity.mc.thePlayer.getDistanceToEntity(target) <= 3.0f) {
                this.rotateTo(target);
                this.attackEntity(target);
            }
            return;
        }
        if (LegitVelocity.mc.currentScreen == null && this.reduceTicksCounter >= 0 && (double)this.reduceTicksCounter < (Double)this.parent.reduceTicks.getValue()) {
            ++this.reduceTicksCounter;
            this.airPush();
        }
    }

    private void rotateTo(Entity target) {
        RotationManager.setRotations(RotationUtils.calculate(target), 18.0, RotationManager.MovementFix.NORMAL);
    }

    private void airPush() {
        if (this.lastAttackTick == LegitVelocity.mc.thePlayer.ticksExisted) {
            return;
        }
        EntityLivingBase furthest = this.findFurthestLiving(3.0);
        if (furthest != null) {
            this.rotateTo(furthest);
            this.tryAttack(furthest);
            return;
        }
        EntityLivingBase closest = this.findClosestLiving(3.0);
        if (!(closest instanceof EntityPlayer)) {
            return;
        }
        this.rotateTo(closest);
        this.tryAttack(closest);
    }

    private void tryAttack(Entity target) {
        if (LegitVelocity.mc.thePlayer.isUsingItem()) {
            this.pendingAttack = target;
            return;
        }
        this.attackEntity(target);
    }

    private void attackEntity(Entity target) {
        AuraModule aura = Yuri.INSTANCE.getModuleManager().getModule(AuraModule.class);
        if (aura.isEnabled() && AuraModule.target != null && BadPacketsManager.bad(false, true, true, true, false)) {
            return;
        }
        if (LegitVelocity.mc.thePlayer == null || LegitVelocity.mc.playerController == null || Yuri.INSTANCE.getModuleManager().getModule(ScaffoldModule.class).isEnabled() || Yuri.INSTANCE.getModuleManager().getModule(BreakerModule.class).isEnabled() && Yuri.INSTANCE.getModuleManager().getModule(BreakerModule.class).bedPos != null || Yuri.INSTANCE.getModuleManager().getModule(ClutchModule.class).isClutching()) {
            return;
        }
        this.isCancellingAction = true;
        PacketUtils.sendPacket(new C0APacketAnimation());
        LegitVelocity.mc.playerController.attackEntity(LegitVelocity.mc.thePlayer, target);
        this.isCancellingAction = false;
    }

    private EntityLivingBase findFurthestLiving(double range) {
        EntityLivingBase furthest = null;
        double furthestDistance = 0.0;
        for (Entity entity : LegitVelocity.mc.theWorld.loadedEntityList) {
            double distance;
            if (!this.isValidTarget(entity) || (distance = (double)LegitVelocity.mc.thePlayer.getDistanceToEntity(entity)) > range || furthest != null && !(distance > furthestDistance)) continue;
            furthest = (EntityLivingBase)entity;
            furthestDistance = distance;
        }
        return furthest;
    }

    private EntityLivingBase findClosestLiving(double range) {
        EntityLivingBase closest = null;
        double closestDistance = range;
        for (Entity entity : LegitVelocity.mc.theWorld.loadedEntityList) {
            double distance;
            if (!this.isValidTarget(entity) || !((distance = (double)LegitVelocity.mc.thePlayer.getDistanceToEntity(entity)) < closestDistance)) continue;
            closest = (EntityLivingBase)entity;
            closestDistance = distance;
        }
        return closest;
    }

    private boolean isValidTarget(Entity entity) {
        // players only; friends, bots and teammates (IgnoreTeam) are filtered by TargetUtils
        return TargetUtils.isEnemy(entity) && PlayerUtils.canSeeEntity(entity);
    }

    @Override
    public void onPacket(PacketReceivedEvent event) {
        if (LegitVelocity.mc.thePlayer == null) {
            return;
        }
        if (!(event.getPacket() instanceof S12PacketEntityVelocity)) {
            return;
        }
        S12PacketEntityVelocity packet = (S12PacketEntityVelocity)event.getPacket();
        if (packet.getEntityID() != LegitVelocity.mc.thePlayer.getEntityId()) {
            return;
        }
        if (packet.getMotionY() <= 0) {
            return;
        }
        if ((Double)this.parent.reduceTicks.getValue() != 0.0) {
            this.reduceTicksCounter = 0;
        }
        if (LegitVelocity.mc.thePlayer.onGround && LegitVelocity.mc.thePlayer.isSprinting()) {
            this.shouldJump = true;
        }
    }

    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (LegitVelocity.mc.thePlayer == null) {
            return;
        }
        if (event.getPacket() instanceof C02PacketUseEntity && ((C02PacketUseEntity)event.getPacket()).getAction() == C02PacketUseEntity.Action.ATTACK) {
            this.lastAttackTick = LegitVelocity.mc.thePlayer.ticksExisted;
        }
        if (this.isCancellingAction && event.getPacket() instanceof C07PacketPlayerDigging) {
            event.setCancelled(true);
        }
    }

    @Override
    public void onStrafe(StrafeEvent event) {
        if (this.shouldJump) {
            this.shouldJump = false;
            if (LegitVelocity.mc.thePlayer.onGround && LegitVelocity.mc.thePlayer.isSprinting() && !LegitVelocity.mc.gameSettings.keyBindJump.isKeyDown()) {
                LegitVelocity.mc.thePlayer.jump();
            }
        }
    }

    @Override
    public void reset() {
        this.reduceTicksCounter = -1;
        this.lastAttackTick = -1;
        this.shouldJump = false;
        this.isCancellingAction = false;
        this.pendingAttack = null;
        this.useItemTicks = 0;
    }
}

