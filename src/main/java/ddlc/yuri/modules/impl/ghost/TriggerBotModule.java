/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.modules.impl.ghost;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.events.impl.world.WorldJoinEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import java.util.concurrent.ThreadLocalRandom;
import ddlc.yuri.utils.player.TargetUtils;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.util.MovingObjectPosition;

@ModuleInfo(label="Trigger Bot", description="Automatically attacks when you look at an entity", category=ModuleCategory.GHOST)
public final class TriggerBotModule
extends Module {
    private final NumberProperty minCPS = new NumberProperty("Min CPS", 8.0, 1.0, 25.0, 0.5);
    private final NumberProperty maxCPS = new NumberProperty("Max CPS", 14.0, 1.0, 25.0, 0.5);
    private final Property<Boolean> onlyWeapon = new Property<Boolean>("Swords Only", false);
    private final Property<Boolean> ignoreInvisibles = new Property<Boolean>("Ignore Invisibles", false);
    private final Property<Boolean> ignoreNaked = new Property<Boolean>("Ignore Naked", false);
    private long lastClick = 0L;

    @EventHook
    public void onTick(ClientTickEvent event) {
        int cps;
        this.setSuffix(((Double)this.maxCPS.getValue()).intValue() + " CPS");
        if (TriggerBotModule.mc.currentScreen != null || !TriggerBotModule.mc.inGameHasFocus) {
            return;
        }
        if (TriggerBotModule.mc.thePlayer == null || TriggerBotModule.mc.theWorld == null) {
            return;
        }
        if (TriggerBotModule.mc.objectMouseOver == null || TriggerBotModule.mc.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.ENTITY) {
            return;
        }
        // players only; friends, bots and teammates (IgnoreTeam) are skipped too
        if (!TargetUtils.isEnemy(TriggerBotModule.mc.objectMouseOver.entityHit, this.ignoreInvisibles.getValue(), this.ignoreNaked.getValue())) {
            return;
        }
        if (this.onlyWeapon.getValue().booleanValue() && !TargetUtils.holdingWeapon()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastClick >= 1000L / (long)(cps = this.getHumanizedCPS())) {
            KeyBinding.onTick(TriggerBotModule.mc.gameSettings.keyBindAttack.getKeyCode());
            this.lastClick = now;
        }
    }

    @EventHook
    public void onWorldJoin(WorldJoinEvent event) {
        this.lastClick = 0L;
    }

    @Override
    public void onEnable() {
        this.lastClick = 0L;
        super.onEnable();
    }

    private int getHumanizedCPS() {
        int max;
        int min = ((Double)this.minCPS.getValue()).intValue();
        if (min >= (max = ((Double)this.maxCPS.getValue()).intValue())) {
            return max;
        }
        double mean = (double)(min + max) / 2.0;
        double deviation = (double)(max - min) / 4.0;
        double val = ThreadLocalRandom.current().nextGaussian() * deviation + mean;
        val = Math.max((double)min, Math.min((double)max, val));
        return (int)Math.round(val += ThreadLocalRandom.current().nextDouble(-0.4, 0.4));
    }
}

