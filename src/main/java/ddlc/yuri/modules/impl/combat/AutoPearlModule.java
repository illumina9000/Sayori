package ddlc.yuri.modules.impl.combat;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.managers.impl.RotationManager;
import ddlc.yuri.managers.impl.SlotManager;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.player.ProjectileSim;
import ddlc.yuri.utils.player.TargetUtils;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

@ModuleInfo(label="Auto Pearl", description="Aims and throws a pearl at an enemies pearl trajectory", category=ModuleCategory.COMBAT)
public final class AutoPearlModule
extends Module {
    private final ModeProperty<Activation> activation = new ModeProperty<Activation>("Activation", Activation.ON_BIND);
    private final NumberProperty aimSpeed = new NumberProperty("Aim Speed", 7.5, 1.0, 10.0, 0.5);
    private final NumberProperty angleLimit = new NumberProperty("Angle Limit", 240.0, 30.0, 360.0, 5.0);
    private final NumberProperty minHealth = new NumberProperty("Min Health", 5.0, 0.0, 20.0, 0.5);
    private final NumberProperty maxDistance = new NumberProperty("Max Distance", 45.0, 5.0, 80.0, 1.0);
    private final NumberProperty memory = new NumberProperty("Remember Pearl For", 3.0, 0.5, 10.0, 0.5);
    private final Set<Integer> seenPearls = new HashSet<Integer>();
    private Vec3 targetLanding;
    private long landingSeenAt;
    private float[] solution;
    private int aimTicks;
    private long ownThrowAt;
    private int nextSolveTick;

    @EventHook
    public void onUpdate(PreUpdateEvent event) {
        this.setSuffix(((Activation)((Object)this.activation.getValue())).toString());
        this.trackEnemyPearls();
        if (this.solution != null) {
            this.aim();
            return;
        }
        if (this.targetLanding != null && System.currentTimeMillis() - this.landingSeenAt > (long)((Double)this.memory.getValue() * 1000.0)) {
            this.targetLanding = null;
        }
        if (this.targetLanding == null) {
            // ON_BIND is a one-shot: give up after a few seconds with nothing to follow
            if (this.activation.getValue() == Activation.ON_BIND && mc.thePlayer.ticksExisted % 20 == 0 && ++this.aimTicks > 3) {
                this.finish("No enemy pearl to follow");
            }
            return;
        }
        if ((double)mc.thePlayer.getHealth() < (Double)this.minHealth.getValue() || this.findPearlSlot() < 0) {
            if (this.findPearlSlot() < 0) {
                this.finish("No pearls in your hotbar");
            }
            return;
        }
        if (mc.thePlayer.ticksExisted < this.nextSolveTick) {
            return;
        }
        float[] rotation = ProjectileSim.solveThrow(this.targetLanding, 1.5f, 0.0f, ProjectileSim.THROWABLE, 3.0);
        if (rotation == null) {
            // solving is a few thousand ray traces; don't retry every tick
            this.nextSolveTick = mc.thePlayer.ticksExisted + 5;
            return;
        }
        float yawOff = Math.abs(MathHelper.wrapAngleTo180_float(rotation[0] - mc.thePlayer.rotationYaw));
        if (yawOff > ((Double)this.angleLimit.getValue()).floatValue() / 2.0f) {
            return;
        }
        this.solution = rotation;
        this.aimTicks = 0;
        this.aim();
    }

    private void aim() {
        AuraModule.rotationOverride = true;
        RotationManager.setRotations(this.solution[0], this.solution[1], (Double)this.aimSpeed.getValue(), RotationManager.MovementFix.NORMAL);
        ++this.aimTicks;
        if (RotationManager.lastServerRotations != null && Math.abs(MathHelper.wrapAngleTo180_float(RotationManager.lastServerRotations.x - this.solution[0])) < 2.0f && Math.abs(RotationManager.lastServerRotations.y - this.solution[1]) < 2.0f) {
            this.throwPearl();
            return;
        }
        if (this.aimTicks > 20) {
            this.solution = null;
            AuraModule.rotationOverride = false;
        }
    }

    private void throwPearl() {
        int slot = this.findPearlSlot();
        if (slot >= 0) {
            SlotManager.swap(slot, true);
            mc.playerController.syncCurrentPlayItem();
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(slot);
            mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld, stack);
            this.ownThrowAt = System.currentTimeMillis();
            SlotManager.swapBack();
            mc.playerController.syncCurrentPlayItem();
        }
        this.targetLanding = null;
        this.solution = null;
        AuraModule.rotationOverride = false;
        if (this.activation.getValue() == Activation.ON_BIND) {
            this.setEnabled(false);
        }
    }

    private void trackEnemyPearls() {
        this.trackEnemyPearls(false);
    }

    private void trackEnemyPearls(boolean includeInFlight) {
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityEnderPearl) || !this.seenPearls.add(entity.getEntityId())) continue;
            if (entity.ticksExisted > 3) {
                // already flying when we first saw it: the thrower can't be guessed any more
                if (!includeInFlight || System.currentTimeMillis() - this.ownThrowAt < 3000L) continue;
            } else {
                EntityPlayer thrower = this.guessThrower(entity);
                if (thrower == null || !TargetUtils.isEnemy(thrower)) continue;
            }
            ProjectileSim.Result result = ProjectileSim.simulate(entity, 300, false);
            if (result == null || result.landing == null || result.landing.distanceTo(mc.thePlayer.getPositionVector()) > (Double)this.maxDistance.getValue()) continue;
            this.targetLanding = result.landing;
            this.landingSeenAt = System.currentTimeMillis();
        }
        if (this.seenPearls.size() > 256) {
            this.seenPearls.clear();
        }
    }

    // Pearls carry no thrower on the client, so pick the player whose eyes it spawned next to.
    private EntityPlayer guessThrower(Entity pearl) {
        EntityPlayer best = null;
        double bestDistance = 9.0;
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            double dx = player.posX - pearl.prevPosX;
            double dy = player.posY + (double)player.getEyeHeight() - pearl.prevPosY;
            double dz = player.posZ - pearl.prevPosZ;
            double distance = dx * dx + dy * dy + dz * dz;
            if (!(distance < bestDistance)) continue;
            bestDistance = distance;
            best = player;
        }
        return best;
    }

    private int findPearlSlot() {
        for (int i = 0; i < 9; ++i) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack == null || !(stack.getItem() instanceof ItemEnderPearl)) continue;
            return i;
        }
        return -1;
    }

    private void finish(String reason) {
        Yuri.INSTANCE.getNotificationHandler().pop(this.getLabel(), reason);
        this.setEnabled(false);
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        this.seenPearls.clear();
        this.targetLanding = null;
        this.solution = null;
    }

    @Override
    public void onEnable() {
        this.aimTicks = 0;
        this.solution = null;
        if (mc.theWorld == null) {
            return;
        }
        // pressing the bind right after an enemy pearls: follow a pearl that is already in the air
        this.targetLanding = null;
        this.seenPearls.clear();
        this.trackEnemyPearls(true);
    }

    @Override
    public void onDisable() {
        if (this.solution != null) {
            AuraModule.rotationOverride = false;
        }
        this.solution = null;
    }

    public static enum Activation {
        ON_BIND("On Bind"),
        AUTOMATIC("Automatic");

        private final String name;

        private Activation(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}
