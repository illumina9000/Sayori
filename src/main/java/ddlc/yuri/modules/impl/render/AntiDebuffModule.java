package ddlc.yuri.modules.impl.render;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.player.PreUpdateEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.init.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

@ModuleInfo(label="Anti Debuff", description="Removes the visual effects of nausea, blindness and slowness", category=ModuleCategory.RENDER)
public final class AntiDebuffModule
extends Module {
    private final Property<Boolean> nausea = new Property<Boolean>("Remove Nausea", true);
    private final Property<Boolean> blindness = new Property<Boolean>("Remove Blindness", true);
    private final Property<Boolean> slowness = new Property<Boolean>("Remove Slowness", true);

    @EventHook
    public void onUpdate(PreUpdateEvent event) {
        StringBuilder suffix = new StringBuilder();
        if (this.nausea.getValue().booleanValue()) {
            // nausea is purely visual, so the effect itself can go
            if (mc.thePlayer.isPotionActive(Potion.confusion)) {
                mc.thePlayer.removePotionEffectClient(Potion.confusion.id);
            }
            mc.thePlayer.timeInPortal = 0.0f;
            mc.thePlayer.prevTimeInPortal = 0.0f;
            suffix.append("Nausea");
        }
        if (this.blindness.getValue().booleanValue()) {
            if (mc.thePlayer.isPotionActive(Potion.blindness)) {
                mc.thePlayer.removePotionEffectClient(Potion.blindness.id);
            }
            suffix.append(suffix.length() > 0 ? ", " : "").append("Blindness");
        }
        if (this.slowness.getValue().booleanValue()) {
            suffix.append(suffix.length() > 0 ? ", " : "").append("Slowness");
        }
        this.setSuffix(suffix.toString());
    }

    /**
     * Patched onto the end of AbstractClientPlayer.getFovModifier. Slowness has to stay applied for
     * movement, so instead the FOV is recomputed as if the slowness modifier weren't there.
     */
    public static float fov(AbstractClientPlayer player, float vanilla) {
        AntiDebuffModule module = Yuri.INSTANCE == null || Yuri.INSTANCE.getModuleManager() == null ? null : Yuri.INSTANCE.getModuleManager().getModule(AntiDebuffModule.class);
        if (module == null || !module.isEnabled() || !module.slowness.getValue().booleanValue() || player != mc.thePlayer || !player.isPotionActive(Potion.moveSlowdown)) {
            return vanilla;
        }
        PotionEffect slow = player.getActivePotionEffect(Potion.moveSlowdown);
        IAttributeInstance speed = player.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
        float walkSpeed = player.capabilities.getWalkSpeed();
        if (slow == null || speed == null || walkSpeed == 0.0f) {
            return vanilla;
        }
        double factor = 1.0 - 0.15 * (double)(slow.getAmplifier() + 1);
        double value = factor > 0.01 ? speed.getAttributeValue() / factor : speed.getBaseValue() * (player.isSprinting() ? 1.3 : 1.0);
        float f = player.capabilities.isFlying ? 1.1f : 1.0f;
        f = (float)((double)f * ((value / (double)walkSpeed + 1.0) / 2.0));
        if (Float.isNaN(f) || Float.isInfinite(f)) {
            return vanilla;
        }
        if (player.isUsingItem() && player.getItemInUse() != null && player.getItemInUse().getItem() == Items.bow) {
            float pull = (float)player.getItemInUseDuration() / 20.0f;
            pull = pull > 1.0f ? 1.0f : pull * pull;
            f *= 1.0f - pull * 0.15f;
        }
        return f;
    }
}
