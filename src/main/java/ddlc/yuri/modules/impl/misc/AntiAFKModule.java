package ddlc.yuri.modules.impl.misc;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.events.impl.player.MoveEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.properties.impl.MultiModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Mouse;

@ModuleInfo(label="Anti AFK", description="Prevents you from going AFK by moving a little when you stop playing", category=ModuleCategory.MISC)
public final class AntiAFKModule
extends Module {
    private final NumberProperty minStartDelay = new NumberProperty("Min Start Delay", 30.0, 1.0, 300.0, 1.0);
    private final NumberProperty maxStartDelay = new NumberProperty("Max Start Delay", 40.0, 1.0, 300.0, 1.0);
    private final NumberProperty frequency = new NumberProperty("Frequency", 30.0, 5.0, 200.0, 1.0);
    private final MultiModeProperty<Action> actions = new MultiModeProperty<Action>("Actions", Action.ROTATION, Action.JUMP, Action.SWING);
    private final NumberProperty maxYawChange = new NumberProperty("Max Yaw Change", 10.0, 1.0, 180.0, 1.0, () -> this.actions.isSelected(Action.ROTATION));
    private long lastInput;
    private long idleAfter;
    private int ticksUntilAction;
    private float expectedYaw;
    private float expectedPitch;
    private int jumpTicks;
    private int moveTicks;
    private int moveDirection = 1;
    private int sneakTicks;

    @EventHook
    public void onTick(ClientTickEvent event) {
        this.setSuffix(((Double)this.minStartDelay.getValue()).intValue() + "-" + ((Double)this.maxStartDelay.getValue()).intValue() + "s");
        if (mc.thePlayer == null || mc.theWorld == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (this.userActive()) {
            this.markActive(now);
            return;
        }
        this.expectedYaw = mc.thePlayer.rotationYaw;
        this.expectedPitch = mc.thePlayer.rotationPitch;
        if (now - this.lastInput < this.idleAfter || mc.currentScreen != null) {
            return;
        }
        if (--this.ticksUntilAction > 0) {
            return;
        }
        this.ticksUntilAction = ((Double)this.frequency.getValue()).intValue() + ThreadLocalRandom.current().nextInt(-3, 4);
        this.perform();
    }

    private boolean userActive() {
        if (mc.gameSettings.keyBindForward.isKeyDown() && this.moveTicks == 0 || mc.gameSettings.keyBindBack.isKeyDown() && this.moveTicks == 0 || mc.gameSettings.keyBindLeft.isKeyDown() || mc.gameSettings.keyBindRight.isKeyDown()) {
            return true;
        }
        if (mc.gameSettings.keyBindAttack.isKeyDown() || mc.gameSettings.keyBindUseItem.isKeyDown() || Mouse.isButtonDown(0) || Mouse.isButtonDown(1)) {
            return true;
        }
        // the camera moved and it wasn't us
        return Math.abs(mc.thePlayer.rotationYaw - this.expectedYaw) > 0.01f || Math.abs(mc.thePlayer.rotationPitch - this.expectedPitch) > 0.01f;
    }

    private void markActive(long now) {
        this.lastInput = now;
        this.expectedYaw = mc.thePlayer.rotationYaw;
        this.expectedPitch = mc.thePlayer.rotationPitch;
        double min = (Double)this.minStartDelay.getValue();
        double max = Math.max(min, (Double)this.maxStartDelay.getValue());
        this.idleAfter = (long)((min + ThreadLocalRandom.current().nextDouble() * (max - min)) * 1000.0);
        this.ticksUntilAction = 0;
    }

    private void perform() {
        ArrayList<Action> enabled = new ArrayList<Action>();
        for (Action action : Action.values()) {
            if (!this.actions.isSelected(action)) continue;
            enabled.add(action);
        }
        if (enabled.isEmpty()) {
            return;
        }
        switch ((Action)((Object)enabled.get(ThreadLocalRandom.current().nextInt(enabled.size())))) {
            case ROTATION: {
                float max = ((Double)this.maxYawChange.getValue()).floatValue();
                mc.thePlayer.rotationYaw += (ThreadLocalRandom.current().nextFloat() * 2.0f - 1.0f) * max;
                mc.thePlayer.rotationPitch = Math.max(-30.0f, Math.min(30.0f, mc.thePlayer.rotationPitch + (ThreadLocalRandom.current().nextFloat() * 2.0f - 1.0f) * max / 3.0f));
                this.expectedYaw = mc.thePlayer.rotationYaw;
                this.expectedPitch = mc.thePlayer.rotationPitch;
                break;
            }
            case JUMP: {
                this.jumpTicks = 1;
                break;
            }
            case SWING: {
                mc.thePlayer.swingItem();
                break;
            }
            case MOVE: {
                // step forward then back on the next move so you don't wander off
                this.moveTicks = 4;
                this.moveDirection = -this.moveDirection;
                break;
            }
            case SNEAK: {
                this.sneakTicks = 6;
            }
        }
    }

    @EventHook
    public void onMove(MoveEvent event) {
        if (this.jumpTicks > 0) {
            --this.jumpTicks;
            event.setJump(true);
        }
        if (this.moveTicks > 0) {
            --this.moveTicks;
            event.setForward((float)this.moveDirection);
        }
        if (this.sneakTicks > 0) {
            --this.sneakTicks;
            event.setSneak(true);
        }
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        if (mc.thePlayer != null) {
            this.markActive(System.currentTimeMillis());
        }
    }

    @Override
    public void onEnable() {
        if (mc.thePlayer != null) {
            this.markActive(System.currentTimeMillis());
        }
    }

    public static enum Action {
        ROTATION("Rotation"),
        JUMP("Jump"),
        SWING("Swing"),
        MOVE("Move"),
        SNEAK("Sneak");

        private final String name;

        private Action(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}
