package ddlc.yuri.modules.impl.ghost;

import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import org.lwjgl.input.Mouse;

@ModuleInfo(label="Right Clicker", description="Auto clicker for right click, while you hold the use button", category=ModuleCategory.GHOST)
public final class RightClickerModule
extends Module {
    private final NumberProperty minCPS = new NumberProperty("Min CPS", 7.0, 1.0, 25.0, 0.5);
    private final NumberProperty maxCPS = new NumberProperty("Max CPS", 13.0, 1.0, 25.0, 0.5);
    private final NumberProperty startDelay = new NumberProperty("Start Delay", 0.0, 0.0, 500.0, 10.0);
    private final Property<Boolean> blocksOnly = new Property<Boolean>("Blocks Only", false);
    private final Property<Boolean> ignoreUsable = new Property<Boolean>("Ignore Food & Bows", true);
    private long pressedAt = -1L;
    private long nextClick = 0L;

    @EventHook
    public void onTick(ClientTickEvent event) {
        this.setSuffix(((Double)this.minCPS.getValue()).intValue() + "-" + ((Double)this.maxCPS.getValue()).intValue() + " CPS");
        if (mc.thePlayer == null || mc.theWorld == null || mc.currentScreen != null || !mc.inGameHasFocus || !Mouse.isButtonDown(1)) {
            this.pressedAt = -1L;
            return;
        }
        ItemStack held = mc.thePlayer.getHeldItem();
        if (this.blocksOnly.getValue().booleanValue() && (held == null || !(held.getItem() instanceof ItemBlock))) {
            return;
        }
        if (this.ignoreUsable.getValue().booleanValue() && held != null && held.getItemUseAction() != EnumAction.NONE && held.getItemUseAction() != EnumAction.BLOCK) {
            return;
        }
        long now = System.currentTimeMillis();
        if (this.pressedAt < 0L) {
            this.pressedAt = now;
            this.nextClick = now + ((Double)this.startDelay.getValue()).longValue();
        }
        if (now < this.nextClick) {
            return;
        }
        KeyBinding.onTick(mc.gameSettings.keyBindUseItem.getKeyCode());
        this.nextClick = now + (long)(1000.0 / this.nextCps());
    }

    private double nextCps() {
        double min = (Double)this.minCPS.getValue();
        double max = Math.max(min, (Double)this.maxCPS.getValue());
        double mean = (min + max) / 2.0;
        double value = ThreadLocalRandom.current().nextGaussian() * ((max - min) / 4.0) + mean;
        return Math.max(1.0, Math.max(min, Math.min(max, value)));
    }

    @Override
    public void onEnable() {
        this.pressedAt = -1L;
    }
}
