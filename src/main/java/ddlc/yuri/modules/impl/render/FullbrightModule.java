package ddlc.yuri.modules.impl.render;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

@ModuleInfo(label="Fullbright", description="Lights up dark areas", category=ModuleCategory.RENDER)
public final class FullbrightModule
extends Module {
    private static final float BRIGHT_GAMMA = 100.0f;
    // night vision flickers below 200 ticks left, so it is topped up long before that
    private static final int EFFECT_TICKS = 1200;
    private final ModeProperty<Mode> mode = new ModeProperty<Mode>("Mode", Mode.GAMMA);
    private float originalGamma = 1.0f;
    private boolean gammaApplied;
    private boolean effectApplied;

    @Override
    public void onEnable() {
        this.apply();
    }

    @Override
    public void onDisable() {
        this.restoreGamma();
        this.removeEffect();
    }

    @EventHook
    public void onUpdate(PreUpdateEvent event) {
        this.apply();
    }

    private void apply() {
        Mode current = this.mode.getValue();
        this.setSuffix(current.toString());
        if (current == Mode.GAMMA) {
            this.removeEffect();
            if (!this.gammaApplied) {
                // a crash while enabled can leave 100 in options.txt; never restore past the vanilla max
                this.originalGamma = Math.min(mc.gameSettings.gammaSetting, 1.0f);
                this.gammaApplied = true;
            }
            mc.gameSettings.gammaSetting = BRIGHT_GAMMA;
            return;
        }
        this.restoreGamma();
        if (mc.thePlayer == null) {
            return;
        }
        PotionEffect effect = mc.thePlayer.getActivePotionEffect(Potion.nightVision);
        if (effect != null && !this.effectApplied) {
            // the server gave a real one; leave it alone
            return;
        }
        if (effect == null || effect.getDuration() < EFFECT_TICKS / 2) {
            mc.thePlayer.addPotionEffect(new PotionEffect(Potion.nightVision.id, EFFECT_TICKS, 0, false, false));
            this.effectApplied = true;
        }
    }

    private void restoreGamma() {
        if (!this.gammaApplied) {
            return;
        }
        mc.gameSettings.gammaSetting = this.originalGamma;
        this.gammaApplied = false;
    }

    private void removeEffect() {
        if (!this.effectApplied) {
            return;
        }
        if (mc.thePlayer != null) {
            mc.thePlayer.removePotionEffectClient(Potion.nightVision.id);
        }
        this.effectApplied = false;
    }

    public static enum Mode {
        GAMMA("Gamma"),
        NIGHT_VISION("Night Vision");

        private final String name;

        private Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}
