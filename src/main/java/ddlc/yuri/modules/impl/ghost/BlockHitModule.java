/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.modules.impl.ghost;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.MotionEvent;
import ddlc.yuri.api.events.impl.player.PlayerAttackEvent;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.managers.impl.BadPacketsManager;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.client.TimerUtils;
import ddlc.yuri.utils.player.InventoryUtils;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.input.Keyboard;

@ModuleInfo(label="Block Hit", description="Blocks your sword while hitting", category=ModuleCategory.GHOST)
public final class BlockHitModule
extends Module {
    private final NumberProperty range = new NumberProperty("Range", 3.0, 1.0, 6.0, 0.05);
    private final NumberProperty chance = new NumberProperty("Block Chance", 100.0, 0.0, 100.0, 1.0);
    private final NumberProperty delay = new NumberProperty("Block Delay", 30.0, 1.0, 300.0, 1.0);
    private final NumberProperty combo = new NumberProperty("Combo Delay", 30.0, 1.0, 300.0, 1.0);
    private final TimerUtils actionTimer = new TimerUtils();
    private final TimerUtils waitTimer = new TimerUtils();
    private boolean block;
    private boolean tryStartCombo;

    @EventHook
    public void onMotion(MotionEvent event) {
        this.setSuffix(String.format("%s%%", ((Double)this.chance.getValue()).intValue()));
        if (!event.isPre() || !BlockHitModule.mc.inGameHasFocus) {
            return;
        }
        if (this.tryStartCombo && this.waitTimer.hasTimeElapsed(ThreadLocalRandom.current().nextDouble((Double)this.combo.getValue(), (Double)this.combo.getValue() + 0.01)) && !BadPacketsManager.bad()) {
            this.tryStartCombo = false;
            this.startCombo();
        }
        if (this.block && this.actionTimer.hasTimeElapsed(ThreadLocalRandom.current().nextDouble((Double)this.delay.getValue(), (Double)this.delay.getValue() + 0.01)) && !BadPacketsManager.bad()) {
            this.finishCombo();
        }
    }

    @EventHook(value=3)
    public void onAttack(PlayerAttackEvent event) {
        if (this.block) {
            return;
        }
        EntityLivingBase target = event.target;
        if (!(target instanceof net.minecraft.entity.player.EntityPlayer)) {
            return;
        }
        if (BlockHitModule.mc.thePlayer == null || target == null || !(Math.random() <= (Double)this.chance.getValue() / 100.0) || !InventoryUtils.isHoldingSword() || (double)BlockHitModule.mc.thePlayer.getDistanceToEntity(target) > (Double)this.range.getValue()) {
            return;
        }
        this.tryStartCombo();
    }

    @Override
    public void onDisable() {
        this.finishCombo();
        this.tryStartCombo = false;
        super.onDisable();
    }

    private void finishCombo() {
        this.block = false;
        BlockHitModule.mc.gameSettings.keyBindUseItem.setPressed(false);
    }

    private void startCombo() {
        if (BlockHitModule.mc.thePlayer == null) {
            return;
        }
        if (!Keyboard.isKeyDown(BlockHitModule.mc.gameSettings.keyBindForward.getKeyCode())) {
            return;
        }
        this.block = true;
        BlockHitModule.mc.gameSettings.keyBindUseItem.setPressed(true);
        this.actionTimer.reset();
    }

    private void tryStartCombo() {
        this.tryStartCombo = true;
        this.waitTimer.reset();
    }
}

