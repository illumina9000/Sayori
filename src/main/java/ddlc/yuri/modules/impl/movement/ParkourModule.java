package ddlc.yuri.modules.impl.movement;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.MoveEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import net.minecraft.util.AxisAlignedBB;

@ModuleInfo(label="Parkour", description="Jumps at the very edge of a block for the longest possible jump", category=ModuleCategory.MOVEMENT)
public final class ParkourModule
extends Module {
    private final Property<Boolean> onlySprinting = new Property<Boolean>("Only While Sprinting", false);

    @EventHook
    public void onMove(MoveEvent event) {
        if (mc.thePlayer == null || !mc.thePlayer.onGround || event.isSneak() || event.isJump()) {
            return;
        }
        if (event.getForward() == 0.0f && event.getStrafe() == 0.0f) {
            return;
        }
        if (this.onlySprinting.getValue().booleanValue() && !mc.thePlayer.isSprinting()) {
            return;
        }
        // nothing under any part of our hitbox anymore: this is the last tick we can still jump
        AxisAlignedBB below = mc.thePlayer.getEntityBoundingBox().offset(0.0, -0.5, 0.0).expand(-0.001, 0.0, -0.001);
        if (mc.theWorld.getCollidingBoundingBoxes(mc.thePlayer, below).isEmpty()) {
            event.setJump(true);
        }
    }
}
