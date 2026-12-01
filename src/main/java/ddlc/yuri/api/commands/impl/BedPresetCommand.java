package ddlc.yuri.api.commands.impl;

import ddlc.yuri.api.commands.Command;
import ddlc.yuri.modules.impl.player.BedDefenderModule;
import ddlc.yuri.utils.client.LoggingUtils;
import ddlc.yuri.utils.misc.IMinecraft;
import java.io.IOException;
import java.util.List;

/** .bedpreset save|use|list|info|delete — custom Bed Defender layouts captured from a bed you built by hand. */
public class BedPresetCommand
extends Command
implements IMinecraft {
    private static final String USAGE = "Usage: .bedpreset <save|use|list|info|delete> [name]";

    public BedPresetCommand() {
        super("bedpreset", "Custom Bed Defender presets: " + USAGE.substring(7), "bp");
    }

    @Override
    public void execute(String[] args) {
        if (args.length == 0) {
            LoggingUtils.sendChatMessage(USAGE);
            return;
        }
        String sub = args[0].toLowerCase();
        if (sub.equals("list")) {
            List<String> names = BedDefenderModule.listPresets();
            LoggingUtils.sendChatMessage(names.isEmpty() ? "No bed presets saved. Build a defense, stand near the bed and use .bedpreset save <name>." : "Bed presets: " + String.join(", ", names));
            return;
        }
        if (args.length < 2 || !BedDefenderModule.isValidPresetName(args[1])) {
            LoggingUtils.sendChatMessage(args.length < 2 ? USAGE : "Preset names are letters, digits, _ and - (max 32).");
            return;
        }
        String name = args[1];
        switch (sub) {
            case "save": {
                if (mc.theWorld == null) {
                    return;
                }
                try {
                    int saved = BedDefenderModule.savePreset(name);
                    LoggingUtils.sendChatMessage(saved < 0 ? "No bed within 8 blocks." : saved == 0 ? "Nothing around that bed to save." : "Saved bed preset '" + name + "' (" + BedDefenderModule.describePreset(name) + ").");
                }
                catch (IOException e) {
                    LoggingUtils.sendChatMessage("Could not save preset: " + e.getMessage());
                }
                break;
            }
            case "use": {
                String summary = BedDefenderModule.describePreset(name);
                if (summary == null) {
                    LoggingUtils.sendChatMessage("Bed preset '" + name + "' not found.");
                    return;
                }
                BedDefenderModule.getInstance().usePreset(name);
                LoggingUtils.sendChatMessage("Bed Defender now builds '" + name + "' (" + summary + ").");
                break;
            }
            case "info": {
                String summary = BedDefenderModule.describePreset(name);
                LoggingUtils.sendChatMessage(summary == null ? "Bed preset '" + name + "' not found." : name + ": " + summary);
                break;
            }
            case "delete": {
                LoggingUtils.sendChatMessage(BedDefenderModule.deletePreset(name) ? "Deleted bed preset '" + name + "'." : "Bed preset '" + name + "' not found.");
                break;
            }
            default: {
                LoggingUtils.sendChatMessage(USAGE);
            }
        }
    }
}
