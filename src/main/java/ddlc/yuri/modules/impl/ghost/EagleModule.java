package ddlc.yuri.modules.impl.ghost;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.AxisAlignedBB;

/**
 * Rebuilt from the 1.3.1 bytecode. Changed: with Sneak Check on, holding shift used to force sneak OFF
 * everywhere except over air, so shift never crouched normally. Eagle now only takes over the sneak key
 * while you are standing near an edge (Edge Distance); everywhere else the key behaves like vanilla.
 */
@ModuleInfo(label="Eagle", description="legit scaffold", category=ModuleCategory.GHOST)
public final class EagleModule
extends Module {
    private final NumberProperty delay = new NumberProperty("Delay", 50.0, 0.0, 200.0, 10.0);
    private final NumberProperty edgeDistance = new NumberProperty("Edge Distance", 0.3, 0.0, 1.0, 0.05);
    private final Property<Boolean> blockCheck = new Property<Boolean>("Block Check", true);
    private final Property<Boolean> dirCheck = new Property<Boolean>("Direction Check", false);
    private final Property<Boolean> sneakCheck = new Property<Boolean>("Sneak Check", true);
    private boolean wasOver = false;
    private long lastSneakTime = 0L;

    @Override
    public void onDisable() {
        if (mc.gameSettings != null) {
            mc.gameSettings.keyBindSneak.pressed = GameSettings.isKeyDown(mc.gameSettings.keyBindSneak);
        }
        this.wasOver = false;
        super.onDisable();
    }

    @EventHook
    public void onTick(ClientTickEvent event) {
        EntityPlayerSP player = mc.thePlayer;
        if (player == null || mc.theWorld == null) {
            return;
        }
        // leave the key alone in GUIs: isKeyDown reads the raw keyboard, so copying it here made shift-clicks
        // in containers actually sneak (vanilla never does), which server anticheats answer by closing the window
        if (mc.currentScreen != null) {
            this.wasOver = false;
            return;
        }
        KeyBinding sneak = mc.gameSettings.keyBindSneak;
        boolean held = GameSettings.isKeyDown(sneak);
        if (this.sneakCheck.getValue().booleanValue() && !held) {
            this.wasOver = false;
            return;
        }
        boolean holdingBlock = player.getHeldItem() != null && player.getHeldItem().getItem() instanceof ItemBlock;
        boolean active = (!this.blockCheck.getValue().booleanValue() || holdingBlock) && (!this.dirCheck.getValue().booleanValue() || player.moveForward < 0.0f);
        if (!active || !player.onGround && !this.wasOver || !this.nearEdge(player)) {
            // away from edges the key is just the sneak key
            sneak.pressed = held;
            this.wasOver = false;
            return;
        }
        if (this.overAir(player) && player.onGround) {
            sneak.pressed = true;
            this.wasOver = true;
        } else if (player.onGround) {
            if (this.wasOver) {
                this.lastSneakTime = System.currentTimeMillis();
            }
            long base = this.delay.getValue().longValue();
            long wait = (long)((double)base * (Math.random() * 0.1 + 0.95));
            if (System.currentTimeMillis() - this.lastSneakTime >= wait) {
                sneak.pressed = !this.sneakCheck.getValue().booleanValue() && held;
            }
            this.wasOver = false;
        }
    }

    /** Ground block under the player's centre (the point vanilla sneak-clamping is about to protect). */
    private boolean overAir(EntityPlayerSP player) {
        AxisAlignedBB box = player.getEntityBoundingBox();
        AxisAlignedBB column = new AxisAlignedBB(player.posX - 0.001, box.minY - 0.6, player.posZ - 0.001, player.posX + 0.001, box.minY, player.posZ + 0.001);
        return mc.theWorld.getCollidingBoundingBoxes(player, column).isEmpty();
    }

    /** Any gap under the player's feet within Edge Distance of the hitbox. */
    private boolean nearEdge(EntityPlayerSP player) {
        AxisAlignedBB box = player.getEntityBoundingBox();
        double reach = this.edgeDistance.getValue();
        double[] xs = new double[]{box.minX - reach, player.posX, box.maxX + reach};
        double[] zs = new double[]{box.minZ - reach, player.posZ, box.maxZ + reach};
        for (double x : xs) {
            for (double z : zs) {
                AxisAlignedBB column = new AxisAlignedBB(x - 0.001, box.minY - 0.6, z - 0.001, x + 0.001, box.minY, z + 0.001);
                if (mc.theWorld.getCollidingBoundingBoxes(player, column).isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }
}
