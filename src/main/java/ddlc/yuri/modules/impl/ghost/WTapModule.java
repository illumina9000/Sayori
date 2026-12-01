package ddlc.yuri.modules.impl.ghost;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.MoveEvent;
import ddlc.yuri.api.events.impl.player.PlayerAttackEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.api.properties.impl.Representation;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import java.util.concurrent.ThreadLocalRandom;

@ModuleInfo(label="W Tap", description="Briefly lets go of W after a hit so every hit deals sprint knockback", category=ModuleCategory.GHOST)
public final class WTapModule
extends Module {
    private final ModeProperty<Mode> mode = new ModeProperty<Mode>("Mode", Mode.W_TAP);
    private final NumberProperty chance = new NumberProperty("Chance", 92.0, 0.0, 100.0, 1.0, Representation.PERCENTAGE);
    private final NumberProperty releaseDelay = new NumberProperty("Release Delay", 50.0, 0.0, 300.0, 5.0, Representation.MILLISECONDS);
    private final NumberProperty repressDelay = new NumberProperty("Re-press Delay", 200.0, 20.0, 500.0, 5.0, Representation.MILLISECONDS);
    private final Property<Boolean> selectHits = new Property<Boolean>("Select Hits", true);
    private long releaseAt = -1L;
    private long repressAt = -1L;

    @EventHook
    public void onAttack(PlayerAttackEvent event) {
        this.setSuffix(((Mode)((Object)this.mode.getValue())).toString());
        if (!(event.target instanceof net.minecraft.entity.player.EntityPlayer) || mc.thePlayer == null || !mc.thePlayer.isSprinting() || !mc.gameSettings.keyBindForward.isKeyDown()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < this.repressAt) {
            return;
        }
        // only reset on hits that will actually land knockback
        if (this.selectHits.getValue().booleanValue() && event.target.hurtTime > 1) {
            return;
        }
        if (ThreadLocalRandom.current().nextDouble(100.0) >= (Double)this.chance.getValue()) {
            return;
        }
        this.releaseAt = now + ((Double)this.releaseDelay.getValue()).longValue();
        this.repressAt = this.releaseAt + ((Double)this.repressDelay.getValue()).longValue();
    }

    @EventHook
    public void onMove(MoveEvent event) {
        long now = System.currentTimeMillis();
        if (this.releaseAt < 0L || now < this.releaseAt) {
            return;
        }
        if (now >= this.repressAt) {
            this.releaseAt = -1L;
            return;
        }
        switch ((Mode)((Object)this.mode.getValue())) {
            case W_TAP: {
                if (!(event.getForward() > 0.0f)) break;
                event.setForward(0.0f);
                break;
            }
            case S_TAP: {
                event.setForward(-1.0f);
                break;
            }
            case SPRINT_RESET: {
                mc.thePlayer.setSprinting(false);
            }
        }
    }

    @Override
    public void onDisable() {
        this.releaseAt = -1L;
        this.repressAt = -1L;
    }

    public static enum Mode {
        W_TAP("W Tap"),
        S_TAP("S Tap"),
        SPRINT_RESET("Sprint Reset");

        private final String name;

        private Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}
