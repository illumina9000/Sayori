package ddlc.yuri.modules.impl.combat;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.MultiModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.api.properties.impl.Representation;
import ddlc.yuri.managers.impl.RotationManager;
import ddlc.yuri.managers.impl.SlotManager;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.player.PlayerUtils;
import ddlc.yuri.utils.player.ProjectileSim;
import ddlc.yuri.utils.player.TargetUtils;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

@ModuleInfo(label="Throw Debuff", description="Throws debuff splash potions at the nearest enemy", category=ModuleCategory.COMBAT)
public final class ThrowDebuffModule
extends Module {
    private final ModeProperty<Mode> mode = new ModeProperty<Mode>("Mode", Mode.ONE_OF_EACH);
    private final MultiModeProperty<Debuff> debuffs = new MultiModeProperty<Debuff>("Potions", Debuff.HARMING, Debuff.WEAKNESS, Debuff.POISON, Debuff.SLOWNESS);
    private final NumberProperty range = new NumberProperty("Range", 7.0, 3.0, 12.0, 0.5);
    private final NumberProperty aimSpeed = new NumberProperty("Aim Speed", 8.0, 1.0, 10.0, 0.5);
    private final NumberProperty angleLimit = new NumberProperty("Angle Limit", 180.0, 30.0, 360.0, 5.0);
    private final Property<Boolean> ignoreInvisibles = new Property<Boolean>("Ignore Invisibles", false);
    private final Property<Boolean> ignoreNaked = new Property<Boolean>("Ignore Naked", false);
    private final NumberProperty delay = new NumberProperty("Delay", 250.0, 50.0, 2000.0, 10.0, Representation.MILLISECONDS);
    private final LinkedList<Debuff> queue = new LinkedList<Debuff>();
    private long nextThrow;
    private long enabledAt;
    private int aimTicks;
    private float[] solution;
    private int solutionSlot = -1;

    @EventHook
    public void onUpdate(PreUpdateEvent event) {
        List<Debuff> selected = this.selected();
        this.setSuffix(((Mode)((Object)this.mode.getValue())).toString());
        if (this.solution != null) {
            this.aim();
            return;
        }
        if (System.currentTimeMillis() < this.nextThrow) {
            return;
        }
        if (this.mode.getValue() == Mode.AUTOMATIC) {
            if (this.queue.isEmpty()) {
                this.queue.addAll(selected);
            }
        } else if (this.queue.isEmpty()) {
            this.setEnabled(false);
            return;
        }
        EntityPlayer target = this.findTarget();
        if (target == null) {
            if (this.mode.getValue() != Mode.AUTOMATIC && System.currentTimeMillis() - this.enabledAt > 3000L) {
                this.stop("No enemy in range");
            }
            return;
        }
        // skip potions we don't carry
        while (!this.queue.isEmpty() && this.findSlot(this.queue.peek()) < 0) {
            this.queue.poll();
        }
        if (this.queue.isEmpty()) {
            if (this.mode.getValue() != Mode.AUTOMATIC) {
                this.stop("No debuff potions in your hotbar");
            }
            return;
        }
        Vec3 feet = new Vec3(target.posX + (target.posX - target.prevPosX) * 6.0, target.posY, target.posZ + (target.posZ - target.prevPosZ) * 6.0);
        float[] rotation = ProjectileSim.solveThrow(feet, 0.5f, -20.0f, ProjectileSim.POTION, 2.0);
        if (rotation == null) {
            this.nextThrow = System.currentTimeMillis() + 150L;
            return;
        }
        this.solution = rotation;
        this.solutionSlot = this.findSlot(this.queue.peek());
        this.aimTicks = 0;
        this.aim();
    }

    private void aim() {
        AuraModule.rotationOverride = true;
        RotationManager.setRotations(this.solution[0], this.solution[1], (Double)this.aimSpeed.getValue(), RotationManager.MovementFix.NORMAL);
        if (RotationManager.lastServerRotations != null && Math.abs(MathHelper.wrapAngleTo180_float(RotationManager.lastServerRotations.x - this.solution[0])) < 3.0f && Math.abs(RotationManager.lastServerRotations.y - this.solution[1]) < 3.0f) {
            this.throwPotion();
            return;
        }
        if (++this.aimTicks > 15) {
            this.solution = null;
            AuraModule.rotationOverride = false;
        }
    }

    private void throwPotion() {
        int slot = this.solutionSlot;
        ItemStack stack = slot >= 0 ? mc.thePlayer.inventory.getStackInSlot(slot) : null;
        if (stack != null && stack.getItem() instanceof ItemPotion) {
            SlotManager.swap(slot, true);
            mc.playerController.syncCurrentPlayItem();
            mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld, stack);
            SlotManager.swapBack();
            mc.playerController.syncCurrentPlayItem();
        }
        this.queue.poll();
        if (this.mode.getValue() == Mode.SINGLE) {
            this.queue.clear();
        }
        this.solution = null;
        AuraModule.rotationOverride = false;
        this.nextThrow = System.currentTimeMillis() + ((Double)this.delay.getValue()).longValue();
    }

    private EntityPlayer findTarget() {
        EntityPlayer best = null;
        double bestDistance = (Double)this.range.getValue();
        float halfAngle = ((Double)this.angleLimit.getValue()).floatValue() / 2.0f;
        for (Entity entity : mc.theWorld.loadedEntityList) {
            double distance;
            if (!TargetUtils.isEnemy(entity, this.ignoreInvisibles.getValue(), this.ignoreNaked.getValue()) || (distance = (double)mc.thePlayer.getDistanceToEntity(entity)) > bestDistance || TargetUtils.yawDistance(entity) > halfAngle || !PlayerUtils.canSeeEntity(entity)) continue;
            best = (EntityPlayer)entity;
            bestDistance = distance;
        }
        return best;
    }

    private int findSlot(Debuff debuff) {
        for (int i = 0; i < 9; ++i) {
            ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
            if (stack == null || !(stack.getItem() instanceof ItemPotion) || !ItemPotion.isSplash(stack.getMetadata())) continue;
            List<PotionEffect> effects = ((ItemPotion)stack.getItem()).getEffects(stack);
            if (effects == null) continue;
            for (PotionEffect effect : effects) {
                if (effect.getPotionID() != debuff.potion.id) continue;
                return i;
            }
        }
        return -1;
    }

    private List<Debuff> selected() {
        ArrayList<Debuff> list = new ArrayList<Debuff>();
        for (Debuff debuff : Debuff.values()) {
            if (!this.debuffs.isSelected(debuff)) continue;
            list.add(debuff);
        }
        return list;
    }

    private void stop(String reason) {
        Yuri.INSTANCE.getNotificationHandler().pop(this.getLabel(), reason);
        this.setEnabled(false);
    }

    @Override
    public void onEnable() {
        this.queue.clear();
        this.queue.addAll(this.selected());
        this.solution = null;
        this.nextThrow = 0L;
        this.enabledAt = System.currentTimeMillis();
    }

    @Override
    public void onDisable() {
        if (this.solution != null) {
            AuraModule.rotationOverride = false;
        }
        this.solution = null;
        this.queue.clear();
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        this.solution = null;
    }

    public static enum Mode {
        ONE_OF_EACH("One of each"),
        SINGLE("Single"),
        AUTOMATIC("Automatic");

        private final String name;

        private Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum Debuff {
        HARMING("Harming", Potion.harm),
        WEAKNESS("Weakness", Potion.weakness),
        POISON("Poison", Potion.poison),
        SLOWNESS("Slowness", Potion.moveSlowdown);

        private final String name;
        final Potion potion;

        private Debuff(String name, Potion potion) {
            this.name = name;
            this.potion = potion;
        }

        public String toString() {
            return this.name;
        }
    }
}
