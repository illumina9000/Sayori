/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.utils.client;

import ddlc.yuri.utils.misc.IMinecraft;
import net.minecraft.util.ChatComponentText;

public class LoggingUtils {
    public static void sendChatMessage(String message) {
        if (IMinecraft.mc.thePlayer != null) {
            String msg = "\u00a7cSayori \u00a78\u00bb \u00a77" + message;
            IMinecraft.mc.thePlayer.addChatMessage(new ChatComponentText(msg));
        }
    }
}

