/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.modules.impl.render;

import ddlc.yuri.utils.render.glass.LiquidGlass;
import ddlc.yuri.utils.render.glass.Shape;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.events.impl.render.Shader2DEvent;
import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.managers.impl.ColorManager;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.client.ClientInfoUtils;
import ddlc.yuri.utils.misc.IMinecraft;
import ddlc.yuri.utils.render.FontUtils;
import ddlc.yuri.utils.render.RenderUtils;
import ddlc.yuri.utils.render.RoundedUtils;
import java.awt.Color;
import java.text.SimpleDateFormat;
import java.util.Date;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ResourceLocation;

@ModuleInfo(label="Watermark", category=ModuleCategory.RENDER, description="Renders the client watermark on your screen")
public class WatermarkModule
extends Module
implements IMinecraft {
    public static final ModeProperty<Type> type = new ModeProperty<Type>("Type", Type.YURI);
    public static final Property<String> name = new Property<String>("Client Name", "Sayori");
    public static final Property<Boolean> protocol = new Property<Boolean>("Protocol", true, () -> type.getValue() == Type.CLASSIC);
    public static final Property<Boolean> time = new Property<Boolean>("Time", true, () -> type.getValue() == Type.CLASSIC);
    public static final Property<Boolean> fps = new Property<Boolean>("FPS", true, () -> type.getValue() == Type.CLASSIC);
    public static final Property<Boolean> ping = new Property<Boolean>("Ping", true, () -> type.getValue() == Type.CLASSIC);
    public static final Property<Boolean> tps = new Property<Boolean>("TPS", true, () -> type.getValue() == Type.CLASSIC);
    private static final Color BG_COLOR = new Color(0, 0, 0, 130);
    private static final Color YURISENSE_LINE_COLOR = new Color(59, 57, 57);
    private static final Color YURISENSE_BODY_COLOR = new Color(23, 23, 23);
    private static final int YURISENSE_LINE_RGB = YURISENSE_LINE_COLOR.getRGB();
    private static final int YURISENSE_LINE_DARKER_RGB = YURISENSE_LINE_COLOR.darker().getRGB();
    private static final int YURISENSE_BODY_RGB = YURISENSE_BODY_COLOR.getRGB();

    @EventHook(value=4)
    public void onRender2D(Render2DEvent event) {
        this.renderWatermark();
    }

    @EventHook(value=4)
    public void onShader2D(Shader2DEvent event) {
        if (ClickGUIModule.liquidGlass() && type.getValue() == Type.YURI) {
            return;
        }
        if (event.getShaderType() == Shader2DEvent.ShaderType.BLUR && (type.getValue() != Type.YURI || type.getValue() != Type.YURISENSE)) {
            return;
        }
        this.renderWatermark();
    }

    private void renderWatermark() {
        // old profiles saved the previous default client name
        if ("Yuri".equals(name.getValue())) {
            name.setValue("Sayori");
        }
        ScaledResolution sr = new ScaledResolution(mc);
        int main = ColorManager.getColor().getRGB();
        int white = -1;
        switch ((Type)((Object)type.getValue())) {
            case CLASSIC: {
                StringBuilder infoBuilder = new StringBuilder();
                if (protocol.getValue().booleanValue()) {
                    infoBuilder.append(" \u00a77[\u00a7r").append(ClientInfoUtils.getServerProtocol()).append("\u00a77]\u00a7f");
                }
                if (time.getValue().booleanValue()) {
                    infoBuilder.append(" \u00a77[\u00a7r").append(this.getTime()).append("\u00a77]\u00a7f");
                }
                if (fps.getValue().booleanValue()) {
                    infoBuilder.append(" \u00a77[\u00a7r").append(Minecraft.getDebugFPS()).append(" FPS\u00a77]\u00a7f");
                }
                if (ping.getValue().booleanValue()) {
                    infoBuilder.append(" \u00a77[\u00a7r").append(ClientInfoUtils.getPing()).append("ms\u00a77]\u00a7f");
                }
                if (tps.getValue().booleanValue()) {
                    infoBuilder.append(" \u00a77[\u00a7r").append("20").append("\u00a77]\u00a7f");
                }
                String prefix = "\u00a7l" + name.getValue().charAt(0);
                String rest = new ChatComponentText(name.getValue().substring(1) + infoBuilder.toString()).getFormattedText();
                WatermarkModule.mc.fontRendererObj.drawStringWithShadow(prefix, 2.0f, 2.0f, main);
                float preWidth = WatermarkModule.mc.fontRendererObj.getStringWidth(prefix + "\u00a7r" + name.getValue().charAt(1)) - WatermarkModule.mc.fontRendererObj.getStringWidth(prefix) - WatermarkModule.mc.fontRendererObj.getStringWidth(name.getValue().substring(1, 2));
                WatermarkModule.mc.fontRendererObj.drawStringWithShadow(rest, (float)(2 + WatermarkModule.mc.fontRendererObj.getStringWidth(prefix)) + preWidth, 2.0f, white);
                break;
            }
            case SIMPLE: {
                String a = "\u00a7l" + name.getValue().charAt(0);
                String b = new ChatComponentText(name.getValue().substring(1)).getFormattedText();
                FontUtils.getFont("sf", 18).drawStringWithShadow(a, 2.0f, 2.0f, main);
                float prefixWidth = FontUtils.getFont("sf", 18).getStringWidth(a + "\u00a7r" + name.getValue().charAt(1)) - FontUtils.getFont("sf", 18).getStringWidth(a) - FontUtils.getFont("sf", 18).getStringWidth(name.getValue().substring(1, 2));
                FontUtils.getFont("sf", 18).drawStringWithShadow(b, (float)(2 + FontUtils.getFont("sf", 18).getStringWidth(a)) + prefixWidth, 2.0f, white);
                FontUtils.getFont("sf", 14).drawStringWithShadow("Beta".toLowerCase(), (float)(FontUtils.getFont("sf", 14).getStringWidth("Beta".toLowerCase()) + FontUtils.getFont("sf", 18).getStringWidth(a)) + prefixWidth - 1.0f, (float)FontUtils.getFont("sf", 18).getHeight() - 2.5f, white);
                break;
            }
            case LOGO: {
                RenderUtils.drawImage(new ResourceLocation("yuri/gui/logo.png"), -32.0f, -6.0f, 128.0f, 128.0f);
                break;
            }
            case NATSUKI: {
                RenderUtils.drawImage(new ResourceLocation("yuri/gui/natsuki_logo.png"), -30.0f, -24.0f, 128.0f, 128.0f);
                break;
            }
            case LESBIAN: {
                RoundedUtils.drawRoundedImage(new ResourceLocation("yuri/gui/lesbians.jpg"), 4.0f, 4.0f, 128.0f, 128.0f, 6.0f);
                break;
            }
            case YURI: {
                CustomFontRenderer textFont = FontUtils.getFont("sf", 18);
                CustomFontRenderer icons = FontUtils.getFont("hud-icons", 18);
                String mp = mc.isSingleplayer() ? "Singleplayer" : (mc.getCurrentServerData() != null ? WatermarkModule.mc.getCurrentServerData().serverIP : "unknown");
                String initial = String.valueOf(name.getValue().charAt(0));
                String nameText = new ChatComponentText(name.getValue().substring(1)).getFormattedText();
                String fpsText = String.valueOf(Minecraft.getDebugFPS()) + " FPS";
                String timeText = this.getTime();
                String iconServer = FontUtils.getIconString(FontUtils.IconStrings.GLOBE);
                String iconFps = FontUtils.getIconString(FontUtils.IconStrings.SETTINGS);
                String iconTime = "a";
                float gap = 4.0f;
                float width = 8.0f + (float)textFont.getStringWidth(initial) + gap + (float)textFont.getStringWidth(nameText) + gap + (float)icons.getStringWidth(iconServer) + gap + (float)textFont.getStringWidth(mp) + gap + (float)icons.getStringWidth(iconFps) + gap + (float)textFont.getStringWidth(fpsText) + gap + (float)icons.getStringWidth(iconTime) + gap + (float)textFont.getStringWidth(timeText);
                float height = (float)textFont.getHeight() + 8.0f;
                if (ClickGUIModule.liquidGlass()) {
                    this.renderGlass(textFont, icons, initial, nameText, mp, fpsText, timeText, iconServer, iconFps, iconTime, gap, width, height);
                    break;
                }
                RoundedUtils.drawRoundOutline(2.0f, 2.0f, width, height, 6.0f, -0.4f, BG_COLOR, ColorManager.getColor());
                float cursorX = 6.0f;
                float cursorY = 6.0f;
                float iconY = cursorY + (float)(textFont.getHeight() - icons.getHeight()) / 2.0f + 0.5f;
                textFont.drawStringWithShadow(initial, cursorX, cursorY, main);
                textFont.drawStringWithShadow(nameText, cursorX += (float)textFont.getStringWidth(initial), cursorY, white);
                icons.drawStringWithShadow(iconServer, cursorX += (float)textFont.getStringWidth(nameText) + gap + 0.5f, iconY - 0.2f, main);
                textFont.drawStringWithShadow(mp, cursorX += (float)icons.getStringWidth(iconServer) + gap, cursorY, white);
                icons.drawStringWithShadow(iconFps, cursorX += (float)textFont.getStringWidth(mp) + gap, iconY, main);
                textFont.drawStringWithShadow(fpsText, cursorX += (float)icons.getStringWidth(iconFps) + gap, cursorY, white);
                icons.drawStringWithShadow(iconTime, cursorX += (float)textFont.getStringWidth(fpsText) + gap, iconY, main);
                textFont.drawStringWithShadow(timeText, cursorX += (float)icons.getStringWidth(iconTime) + gap, cursorY, white);
                break;
            }
            case YURISENSE: {
                String server = mc.isSingleplayer() ? "singleplayer" : (mc.getCurrentServerData() != null ? WatermarkModule.mc.getCurrentServerData().serverIP : "unknown");
                String fullInfo = "sayorisense - " + WatermarkModule.mc.thePlayer.getName() + " - " + server + " - " + ClientInfoUtils.getPing() + "ms";
                CustomFontRenderer font = FontUtils.getFont("sf", 18);
                float textWidth = font.getStringWidth(fullInfo) + 2;
                float x = 4.5f;
                float y = 4.5f;
                Gui.drawRect2(x, y, textWidth + 7.0f, 18.5, YURISENSE_LINE_RGB);
                Gui.drawRect2((double)x + 2.5, (double)y + 2.5, textWidth + 2.0f, 13.0, YURISENSE_BODY_RGB);
                Gui.drawRect2(x + 1.0f, y + 1.0f, textWidth + 5.0f, 0.5, YURISENSE_LINE_DARKER_RGB);
                Gui.drawRect2(x + 1.0f, y + 17.0f, textWidth + 5.0f, 0.5, YURISENSE_LINE_DARKER_RGB);
                Gui.drawRect2(x + 1.0f, (double)y + 1.5, 0.5, 16.0, YURISENSE_LINE_DARKER_RGB);
                Gui.drawRect2((double)x + 1.5 + (double)textWidth, (double)y + 1.5, 0.5, 16.0, YURISENSE_LINE_DARKER_RGB);
                RenderUtils.drawGradientRect((int)(x + 2.5f), (int)(y + 2.5f), (int)(x + textWidth + 4.5f), (int)(y + 3.5f), true, ColorManager.getColors().getFirst().getRGB(), ColorManager.getColors().getSecond().getRGB());
                Gui.drawRect2((double)x + 2.5, (double)y + 3.5, textWidth + 2.0f, 0.5, YURISENSE_LINE_DARKER_RGB);
                font.drawStringWithShadow("sayori", x + 4.5f, y + 5.3f, main);
                font.drawStringWithShadow(fullInfo.substring(6), x + 4.5f + (float)font.getStringWidth("sayori"), y + 5.3f, white);
            }
        }
    }

    /** Glass capsule: bold name, then dimmed icon + value pairs separated by hairlines. */
    private void renderGlass(CustomFontRenderer textFont, CustomFontRenderer icons, String initial, String nameText, String mp, String fpsText, String timeText, String iconServer, String iconFps, String iconTime, float gap, float width, float height) {
        CustomFontRenderer bold = FontUtils.getFont("sf-bold", 18);
        float pad = 9.0f;
        float h = height + 4.0f;
        String title = initial + nameText;
        String[] icon = new String[]{iconServer, iconFps, iconTime};
        String[] text = new String[]{mp, fpsText, timeText};
        float w = pad * 2.0f + (float)bold.getStringWidth(title);
        for (int i = 0; i < 3; ++i) {
            w += gap * 3.0f + 1.0f + (float)icons.getStringWidth(icon[i]) + gap + (float)textFont.getStringWidth(text[i]);
        }
        float x = 4.0f;
        float y = 4.0f;
        LiquidGlass.surface(x, y, w, h, h / 2.0f, 1.0f);
        float cy = y + (h - (float)textFont.getHeight()) / 2.0f + 0.5f;
        float iconY = cy + (float)(textFont.getHeight() - icons.getHeight()) / 2.0f + 0.5f;
        float cursor = x + pad;
        bold.drawString(title, cursor, cy, -1);
        cursor += (float)bold.getStringWidth(title);
        for (int i = 0; i < 3; ++i) {
            cursor += gap * 1.5f;
            LiquidGlass.shape(cursor, y + h * 0.28f, 0.75f, h * 0.44f, 0.0f, Shape.DIVIDER, 1.0f);
            cursor += 1.0f + gap * 1.5f;
            icons.drawString(icon[i], cursor, iconY, 0xBDFFFFFF);
            cursor += (float)icons.getStringWidth(icon[i]) + gap;
            textFont.drawString(text[i], cursor, cy, -1);
            cursor += (float)textFont.getStringWidth(text[i]);
        }
    }

    private String getTime() {
        return new SimpleDateFormat("h:mm a").format(new Date());
    }

    public static enum Type {
        YURI("Sayori"),
        YURISENSE("Sayorisense"),
        SIMPLE("Simple"),
        CLASSIC("Classic"),
        LOGO("Logo"),
        NATSUKI("Natsuki"),
        LESBIAN("Lesbian");

        public final String name;

        private Type(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}

