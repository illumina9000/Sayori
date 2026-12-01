/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  lombok.Generated
 *  lombok.NonNull
 */
package ddlc.yuri.managers.impl;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.PlayerAttackEvent;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.modules.impl.misc.AntiBotModule;
import ddlc.yuri.utils.client.TimerUtils;
import ddlc.yuri.utils.misc.IMinecraft;
import ddlc.yuri.utils.player.FriendUtils;
import ddlc.yuri.modules.impl.combat.AuraModule;
import ddlc.yuri.utils.player.TargetUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Generated;
import lombok.NonNull;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;

public class TargetManager {
    private static final Pattern TEAM_COLOR_PATTERN = Pattern.compile("\u00a7(.).*\u00a7r");
    private static final List<Entity> mutableTargetList = new ArrayList<Entity>();
    private static EntityLivingBase target;
    private static List<Entity> targetList;
    private static final TimerUtils switchTimer;
    private static Mode mode;
    private static TargetPriority priority;
    private static List<Targets> targets;
    private static float seekRange;
    private static int switchTime;
    private int targetIndex;

    public TargetManager() {
        mode = Mode.SINGLE;
        priority = TargetPriority.DISTANCE;
        targets = Arrays.asList(Targets.PLAYERS, Targets.HOSTILES);
        seekRange = 6.0f;
        switchTime = 0;
    }

    public static void configure(List<Targets> targets) {
        TargetManager.targets = targets;
    }

    @EventHook
    public void onPreUpdate(PreUpdateEvent event) {
        targetList = this.getTargets();
        if (targetList.isEmpty()) {
            target = null;
            this.targetIndex = 0;
            return;
        }
        this.selectTarget();
    }

    @EventHook
    public void onPlayerAttack(PlayerAttackEvent event) {
        event.target = target;
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        target = null;
        this.targetIndex = 0;
    }

    private void selectTarget() {
        if (targetList.isEmpty()) {
            target = null;
            return;
        }
        if (mode == Mode.SWITCH) {
            int current;
            targetList.sort(Comparator.comparingInt(Entity::getEntityId));
            if (this.targetIndex >= targetList.size()) {
                this.targetIndex = 0;
            }
            if (target != null && (current = targetList.indexOf(target)) != -1) {
                this.targetIndex = current;
            }
            if (target == null || !targetList.contains(target)) {
                switchTimer.reset();
            } else if (targetList.size() > 1 && switchTimer.hasTimeElapsed(switchTime * 50)) {
                this.targetIndex = (this.targetIndex + 1) % targetList.size();
                switchTimer.reset();
            }
            target = (EntityLivingBase)targetList.get(this.targetIndex);
            return;
        }
        switch (priority) {
            case DISTANCE: {
                targetList.sort(Comparator.comparingDouble(e -> IMinecraft.mc.thePlayer.getDistanceToEntity((Entity)e)));
                break;
            }
            case HEALTH: {
                targetList.sort(Comparator.comparingDouble(e -> {
                    if (e instanceof EntityLivingBase) {
                        return ((EntityLivingBase)e).getHealth();
                    }
                    return 3.4028234663852886E38;
                }));
                break;
            }
            case ANGLE: {
                targetList.sort(Comparator.comparingDouble(e -> {
                    if (e instanceof EntityLivingBase) {
                        return this.getAngleTo((EntityLivingBase)e);
                    }
                    return Double.MAX_VALUE;
                }));
                break;
            }
            case HURT_TIME: {
                targetList.sort(Comparator.comparingInt(e -> {
                    if (e instanceof EntityLivingBase) {
                        return ((EntityLivingBase)e).hurtTime;
                    }
                    return Integer.MAX_VALUE;
                }));
            }
        }
        target = (EntityLivingBase)targetList.get(0);
    }

    private List<Entity> getTargets() {
        mutableTargetList.clear();
        if (IMinecraft.mc.theWorld == null || IMinecraft.mc.thePlayer == null) {
            target = null;
            return mutableTargetList;
        }
        List loaded = IMinecraft.mc.theWorld.loadedEntityList;
        int size = loaded.size();
        for (int i = 0; i < size; ++i) {
            Entity entity = (Entity)loaded.get(i);
            if (entity == IMinecraft.mc.thePlayer || entity.isDead || !(entity instanceof EntityLivingBase) || ((EntityLivingBase)entity).getHealth() <= 0.0f || IMinecraft.mc.thePlayer.getDistanceToEntity(entity) > seekRange || !this.isValidEntity(entity)) continue;
            mutableTargetList.add(entity);
        }
        return mutableTargetList;
    }

    // Players only. Friends / bots / teammates (IgnoreTeam) are handled by TargetUtils; the invisible /
    // naked options are Aura's settings, which also apply to modules following TargetManager's target.
    private boolean isValidEntity(Entity entity) {
        return TargetUtils.isEnemy(entity, AuraModule.ignoreInvisibles.getValue(), AuraModule.ignoreNaked.getValue());
    }

    public static boolean inTeam(@NonNull ICommandSender entity0, @NonNull ICommandSender entity1) {
        if (entity0 == null) {
            throw new NullPointerException("entity0 is marked non-null but is null");
        }
        if (entity1 == null) {
            throw new NullPointerException("entity1 is marked non-null but is null");
        }
        String s = "\u00a7" + TargetManager.teamColor(entity0);
        return entity0.getDisplayName().getFormattedText().contains(s) && entity1.getDisplayName().getFormattedText().contains(s);
    }

    @NonNull
    private static String teamColor(@NonNull ICommandSender player) {
        if (player == null) {
            throw new NullPointerException("player is marked non-null but is null");
        }
        Matcher matcher = TEAM_COLOR_PATTERN.matcher(player.getDisplayName().getFormattedText());
        return matcher.find() ? matcher.group(1) : "f";
    }

    private double getAngleTo(EntityLivingBase entity) {
        double dz = entity.posZ - IMinecraft.mc.thePlayer.posZ;
        double dx = entity.posX - IMinecraft.mc.thePlayer.posX;
        double targetYaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0;
        double delta = Math.abs((double)IMinecraft.mc.thePlayer.rotationYaw - targetYaw) % 360.0;
        return delta > 180.0 ? 360.0 - delta : delta;
    }

    @Generated
    public static EntityLivingBase getTarget() {
        return target;
    }

    @Generated
    public static void setTarget(EntityLivingBase target) {
        TargetManager.target = target;
    }

    @Generated
    public static List<Entity> getTargetList() {
        return targetList;
    }

    @Generated
    public static Mode getMode() {
        return mode;
    }

    @Generated
    public static void setMode(Mode mode) {
        TargetManager.mode = mode;
    }

    @Generated
    public static TargetPriority getPriority() {
        return priority;
    }

    @Generated
    public static void setPriority(TargetPriority priority) {
        TargetManager.priority = priority;
    }

    @Generated
    public static void setTargets(List<Targets> targets) {
        TargetManager.targets = targets;
    }

    @Generated
    public static float getSeekRange() {
        return seekRange;
    }

    @Generated
    public static void setSeekRange(float seekRange) {
        TargetManager.seekRange = seekRange;
    }

    @Generated
    public static int getSwitchTime() {
        return switchTime;
    }

    @Generated
    public static void setSwitchTime(int switchTime) {
        TargetManager.switchTime = switchTime;
    }

    static {
        targetList = mutableTargetList;
        switchTimer = new TimerUtils();
    }

    public static enum TargetPriority {
        DISTANCE("Distance"),
        HEALTH("Health"),
        ANGLE("Angle"),
        HURT_TIME("Hurt Time");

        public final String name;

        private TargetPriority(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum Targets {
        PLAYERS("Players"),
        TEAMMATES("Teammates"),
        INVISIBLES("Invisibles"),
        HOSTILES("Hostiles"),
        ANIMALS("Animals");

        public final String name;

        private Targets(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum Mode {
        SWITCH("Switch"),
        SINGLE("Single");

        public final String name;

        private Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}

