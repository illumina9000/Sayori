package ddlc.yuri.modules.impl.misc;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.modules.impl.render.ClickGUIModule;

@ModuleInfo(label="Panic", description="Disables all currently enabled modules", category=ModuleCategory.MISC)
public final class PanicModule
extends Module {
    private final Property<Boolean> keepVisuals = new Property<Boolean>("Keep Visuals", false);
    private final Property<Boolean> notify = new Property<Boolean>("Notify", true);

    @Override
    public void onEnable() {
        if (Yuri.INSTANCE.getModuleManager() == null || mc.thePlayer == null) {
            return;
        }
        int disabled = 0;
        for (Module module : Yuri.INSTANCE.getModuleManager().getModules()) {
            if (module == this || !module.isEnabled() || module instanceof ClickGUIModule || this.keepVisuals.getValue().booleanValue() && module.getCategory() == ModuleCategory.RENDER) continue;
            module.setEnabled(false);
            ++disabled;
        }
        if (this.notify.getValue().booleanValue()) {
            Yuri.INSTANCE.getNotificationHandler().pop(this.getLabel(), "Disabled " + disabled + (disabled == 1 ? " module" : " modules"));
        }
    }

    // Turning ourselves off from inside onEnable would leave the bus half-subscribed, so wait a tick.
    @EventHook
    public void onTick(ClientTickEvent event) {
        this.setEnabled(false);
    }
}
