package ddlc.yuri.modules.impl.player;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.events.impl.render.Render3DEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.api.properties.impl.Representation;
import ddlc.yuri.managers.impl.LagManager;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.player.TargetUtils;
import ddlc.yuri.managers.impl.ColorManager;
import ddlc.yuri.utils.render.WorldRenderHelper;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;

@ModuleInfo(label="Fake Lag", description="Delays your outgoing packets, simulating lag", category=ModuleCategory.PLAYER)
public final class FakeLagModule
extends Module {
    private final ModeProperty<Mode> mode = new ModeProperty<Mode>("Mode", Mode.LATENCY);
    private final NumberProperty delay = new NumberProperty("Delay", 140.0, 20.0, 1000.0, 10.0, Representation.MILLISECONDS);
    private final NumberProperty range = new NumberProperty("Range", 8.0, 3.0, 20.0, 0.5, () -> this.mode.getValue() == Mode.COMBAT);
    private final Property<Boolean> stopOnHurt = new Property<Boolean>("Stop When Hurt", true);
    private final Property<Boolean> renderServerPos = new Property<Boolean>("Render Server Position", true);

    @EventHook
    public void onUpdate(PreUpdateEvent event) {
        this.setSuffix(((Mode)((Object)this.mode.getValue())).toString() + ", " + ((Double)this.delay.getValue()).intValue());
        if (mc.currentScreen != null || this.stopOnHurt.getValue() != false && mc.thePlayer.hurtTime > 0) {
            return;
        }
        if (this.mode.getValue() == Mode.COMBAT && !this.enemyNearby()) {
            return;
        }
        // regular + outgoing action/movement packets; LagManager releases each after `delay` ms
        LagManager.spoof(((Double)this.delay.getValue()).intValue(), true, false, false, false, true, true);
    }

    private boolean enemyNearby() {
        double range = (Double)this.range.getValue();
        for (Entity entity : mc.theWorld.loadedEntityList) {
            if (!TargetUtils.isEnemy(entity) || !((double)mc.thePlayer.getDistanceToEntity(entity) <= range)) continue;
            return true;
        }
        return false;
    }

    @EventHook
    public void onRender3D(Render3DEvent event) {
        if (!this.renderServerPos.getValue().booleanValue() || !LagManager.enabled || !LagManager.hasServerPosition || mc.gameSettings.thirdPersonView == 0) {
            return;
        }
        double x = LagManager.serverX - WorldRenderHelper.viewerX();
        double y = LagManager.serverY - WorldRenderHelper.viewerY();
        double z = LagManager.serverZ - WorldRenderHelper.viewerZ();
        AxisAlignedBB box = new AxisAlignedBB(x - 0.3, y, z - 0.3, x + 0.3, y + 1.8, z + 0.3);
        WorldRenderHelper.begin3D(false, 1.5f);
        WorldRenderHelper.filledBox(box, ColorManager.getColor(), 50);
        WorldRenderHelper.outlineBox(box, ColorManager.getColor(), 200);
        WorldRenderHelper.end3D();
    }

    @Override
    public void onDisable() {
        LagManager.disable();
        LagManager.dispatch();
    }

    public static enum Mode {
        LATENCY("Latency"),
        COMBAT("Combat");

        private final String name;

        private Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}
