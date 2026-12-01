package ddlc.yuri.modules.impl.render;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.client.ClientTickEvent;
import ddlc.yuri.api.events.impl.client.KeyPressEvent;
import ddlc.yuri.api.events.impl.client.ModuleEvent;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.api.properties.impl.Representation;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.client.KeyUtil;
import ddlc.yuri.utils.misc.NotificationHandler;
import ddlc.yuri.utils.render.notifications.Notification;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.util.EnumChatFormatting;

/**
 * Client notifications through the same NotificationHandler popups BedWars Utils uses.
 * Toggles are collected for a tick and then shown, so anything that flips many modules at once
 * (Panic, loading a config) becomes one summary instead of a wall of popups.
 */
@ModuleInfo(label="Notify", category=ModuleCategory.RENDER, description="Notifications for hotkey toggles, config switches, keybind changes and more", enabledByDefault=true)
public class NotifyModule
extends Module {
    private static final int SUMMARY_THRESHOLD = 3;
    // >0 while a config/visuals profile is being applied (may be on the github-config-download thread)
    private static final AtomicInteger BULK = new AtomicInteger();
    private final Property<Boolean> hotkeys = new Property<Boolean>("Notify Hotkeys", true);
    private final Property<Boolean> guiToggles = new Property<Boolean>("Notify GUI Toggles", false);
    private final Property<Boolean> autoToggles = new Property<Boolean>("Notify Auto Toggles", true);
    private final Property<Boolean> config = new Property<Boolean>("Notify Config", true);
    private final Property<Boolean> visuals = new Property<Boolean>("Notify Visuals", true);
    private final Property<Boolean> binds = new Property<Boolean>("Notify Binds", true);
    private final Property<Boolean> sound = new Property<Boolean>("Config Sound", true, this.config::getValue);
    private final NumberProperty duration = new NumberProperty("Duration", 2000.0, 500.0, 6000.0, 250.0, Representation.MILLISECONDS);
    private final List<Toggle> pending = new ArrayList<Toggle>();
    private final Map<Module, Integer> knownKeys = new HashMap<Module, Integer>();
    private final Map<String, Notification> shown = new HashMap<String, Notification>();
    private int pressedKey;

    @Override
    public void onEnable() {
        synchronized (this.pending) {
            this.pending.clear();
        }
        this.pressedKey = 0;
        this.rememberKeys();
    }

    // runs before ModuleManager's handler (lower value = earlier), so the toggles it causes can be traced back to this key
    @EventHook(value=0)
    public void onKeyPress(KeyPressEvent event) {
        this.pressedKey = event.getKey();
    }

    @EventHook
    public void onModule(ModuleEvent event) {
        Module module = event.getModule();
        if (BULK.get() > 0 || module == this || module instanceof ClickGUIModule || NotifyModule.mc.thePlayer == null) {
            return;
        }
        Source source = this.pressedKey != 0 && module.getKey() != 0 && KeyUtil.sameKey(module.getKey(), this.pressedKey) ? Source.HOTKEY : (NotifyModule.mc.currentScreen != null ? Source.GUI : Source.AUTO);
        synchronized (this.pending) {
            this.pending.add(new Toggle(module, module.isEnabled(), source));
        }
    }

    @EventHook
    public void onTick(ClientTickEvent event) {
        this.flushToggles();
        this.pressedKey = 0;
        this.checkBinds();
    }

    private void flushToggles() {
        List<Toggle> toggles;
        synchronized (this.pending) {
            if (this.pending.isEmpty()) {
                return;
            }
            toggles = new ArrayList<Toggle>(this.pending);
            this.pending.clear();
        }
        for (Source source : Source.values()) {
            if (!this.wants(source)) continue;
            List<Toggle> group = new ArrayList<Toggle>();
            for (Toggle toggle : toggles) {
                if (toggle.source != source) continue;
                group.add(toggle);
            }
            if (group.size() > SUMMARY_THRESHOLD) {
                int enabled = 0;
                for (Toggle toggle : group) {
                    if (!toggle.enabled) continue;
                    ++enabled;
                }
                this.show("toggles:" + source, "Modules", NotifyModule.counts(enabled, group.size() - enabled) + EnumChatFormatting.GRAY + " " + source.detail);
                continue;
            }
            for (Toggle toggle : group) {
                String state = toggle.enabled ? EnumChatFormatting.GREEN + "Enabled" : EnumChatFormatting.RED + "Disabled";
                String detail = source == Source.HOTKEY ? " [" + KeyUtil.getKeyName(toggle.module.getKey()) + "]" : " " + source.detail;
                this.show(toggle.module.getLabel(), toggle.module.getLabel(), state + EnumChatFormatting.GRAY + detail);
            }
        }
    }

    private boolean wants(Source source) {
        switch (source) {
            case HOTKEY: {
                return this.hotkeys.getValue();
            }
            case GUI: {
                return this.guiToggles.getValue();
            }
        }
        return this.autoToggles.getValue();
    }

    // binds have no change event, so compare against last tick; many changes at once = a binds file/.bind clear
    private void checkBinds() {
        if (NotifyModule.mc.thePlayer == null || BULK.get() > 0) {
            this.rememberKeys();
            return;
        }
        List<Module> changed = new ArrayList<Module>();
        for (Module module : Yuri.INSTANCE.getModuleManager().getModules()) {
            Integer previous = this.knownKeys.get(module);
            if (previous == null || previous != module.getKey()) {
                changed.add(module);
            }
        }
        this.rememberKeys();
        if (changed.isEmpty() || !this.binds.getValue().booleanValue()) {
            return;
        }
        if (changed.size() > SUMMARY_THRESHOLD) {
            this.show("binds", "Keybinds", EnumChatFormatting.WHITE.toString() + changed.size() + EnumChatFormatting.GRAY + " binds changed");
            return;
        }
        for (Module module : changed) {
            String text = module.getKey() == 0 ? EnumChatFormatting.GRAY + "Keybind cleared" : EnumChatFormatting.GRAY + "Bound to " + EnumChatFormatting.WHITE + KeyUtil.getKeyName(module.getKey());
            this.show(module.getLabel(), module.getLabel(), text);
        }
    }

    private void rememberKeys() {
        if (Yuri.INSTANCE.getModuleManager() == null) {
            return;
        }
        for (Module module : Yuri.INSTANCE.getModuleManager().getModules()) {
            this.knownKeys.put(module, module.getKey());
        }
    }

    // one popup per key: a newer one (e.g. toggled back off) slides the previous one out
    private void show(String key, String title, String message) {
        NotificationHandler handler = Yuri.INSTANCE.getNotificationHandler();
        Notification previous = this.shown.get(key);
        if (previous != null && handler.getNotifications().contains(previous)) {
            previous.setExiting(true);
        }
        Notification notification = new Notification(title, message, ((Double)this.duration.getValue()).intValue());
        handler.add(notification);
        this.shown.put(key, notification);
    }

    private static String counts(int enabled, int disabled) {
        StringBuilder text = new StringBuilder();
        if (enabled > 0) {
            text.append(EnumChatFormatting.GREEN).append(enabled).append(" enabled");
        }
        if (disabled > 0) {
            text.append(enabled > 0 ? EnumChatFormatting.GRAY + ", " : "").append(EnumChatFormatting.RED).append(disabled).append(" disabled");
        }
        return text.toString();
    }

    /** Wrap anything that applies a whole profile so its module toggles are not reported one by one. */
    public static void beginBulk() {
        BULK.incrementAndGet();
    }

    public static void endBulk() {
        BULK.decrementAndGet();
    }

    /**
     * Called by ConfigManager after a profile was loaded/saved/deleted.
     * @param visualsProfile true for Yuri/visuals profiles, false for gameplay configs
     */
    public static void onProfile(boolean visualsProfile, String action, String name) {
        if (Yuri.INSTANCE.getModuleManager() == null || NotifyModule.mc.thePlayer == null) {
            return;
        }
        NotifyModule notify = Yuri.INSTANCE.getModuleManager().getModule(NotifyModule.class);
        if (notify == null || !notify.isEnabled() || !(visualsProfile ? notify.visuals : notify.config).getValue().booleanValue()) {
            return;
        }
        // the github download thread lands here too; popups and sounds belong on the client thread
        NotifyModule.mc.addScheduledTask(() -> {
            notify.show(visualsProfile ? "visuals" : "config", visualsProfile ? "Visuals" : "Config", EnumChatFormatting.GRAY + action + " " + EnumChatFormatting.WHITE + name);
            if (notify.sound.getValue().booleanValue() && NotifyModule.mc.thePlayer != null) {
                NotifyModule.mc.thePlayer.playSound("note.pling", 1.0f, 1.0f);
            }
        });
    }

    private static enum Source {
        HOTKEY("via hotkey"),
        GUI("via GUI"),
        AUTO("automatically");

        final String detail;

        private Source(String detail) {
            this.detail = detail;
        }
    }

    private static final class Toggle {
        final Module module;
        final boolean enabled;
        final Source source;

        Toggle(Module module, boolean enabled, Source source) {
            this.module = module;
            this.enabled = enabled;
            this.source = source;
        }
    }
}
