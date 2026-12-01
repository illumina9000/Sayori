/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.modules.impl.render;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.DescriptorProperty;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.Representation;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.misc.IMinecraft;
import ddlc.yuri.utils.render.imgui.style.ImGuiStyleType;

@ModuleInfo(label="ClickGUI", category=ModuleCategory.RENDER, key=54, description="Opens the click GUI. Also holds the UI style, theme colours and glass settings")
public class ClickGUIModule
extends Module
implements IMinecraft {
    public static final DescriptorProperty appearanceHeader = new DescriptorProperty("APPEARANCE", 2, 2);
    /** Look of the client's own screens / HUD: the Liquid Glass rebuild or the classic (pre-glass) UI. */
    public static final ModeProperty<UiStyle> uiStyle = new ModeProperty<UiStyle>("UI Style", UiStyle.LIQUID_GLASS);
    public static final ModeProperty<Color> color = new ModeProperty<Color>("Color", Color.YURI);
    public static final NumberProperty colorSpeed = new NumberProperty("Color Speed", 5.0, 1.0, 10.0, 1.0);
    // Custom theme: two gradient stops (the default "Sayori" theme is her hair: soft coral -> dusky rose)
    public static final NumberProperty primaryHue = new NumberProperty("Primary Hue", 8.0, 0.0, 360.0, 1.0, () -> color.getValue() == Color.CUSTOM, Representation.INT);
    public static final NumberProperty primarySaturation = new NumberProperty("Primary Saturation", 43.0, 0.0, 100.0, 1.0, () -> color.getValue() == Color.CUSTOM, Representation.INT);
    public static final NumberProperty primaryBrightness = new NumberProperty("Primary Brightness", 93.0, 0.0, 100.0, 1.0, () -> color.getValue() == Color.CUSTOM, Representation.INT);
    public static final NumberProperty secondaryHue = new NumberProperty("Secondary Hue", 354.0, 0.0, 360.0, 1.0, () -> color.getValue() == Color.CUSTOM, Representation.INT);
    public static final NumberProperty secondarySaturation = new NumberProperty("Secondary Saturation", 52.0, 0.0, 100.0, 1.0, () -> color.getValue() == Color.CUSTOM, Representation.INT);
    public static final NumberProperty secondaryBrightness = new NumberProperty("Secondary Brightness", 69.0, 0.0, 100.0, 1.0, () -> color.getValue() == Color.CUSTOM, Representation.INT);
    public static final ModeProperty<MenuBackground> menuBackground = new ModeProperty<MenuBackground>("Menu Background", MenuBackground.THEME);
    public static final DescriptorProperty glassHeader = new DescriptorProperty("LIQUID GLASS", 6, 2, ClickGUIModule::liquidGlass);
    public static final ModeProperty<GlassTint> glassTint = new ModeProperty<GlassTint>("Glass Tint", GlassTint.GRAPHITE, ClickGUIModule::liquidGlass);
    public static final NumberProperty tintHue = new NumberProperty("Tint Hue", 240.0, 0.0, 360.0, 1.0, () -> ClickGUIModule.liquidGlass() && glassTint.getValue() == GlassTint.CUSTOM, Representation.INT);
    public static final NumberProperty tintSaturation = new NumberProperty("Tint Saturation", 12.0, 0.0, 100.0, 1.0, () -> ClickGUIModule.liquidGlass() && glassTint.getValue() == GlassTint.CUSTOM, Representation.INT);
    public static final NumberProperty tintBrightness = new NumberProperty("Tint Brightness", 26.0, 0.0, 100.0, 1.0, () -> ClickGUIModule.liquidGlass() && glassTint.getValue() == GlassTint.CUSTOM, Representation.INT);
    public static final NumberProperty glassOpacity = new NumberProperty("Glass Opacity", 1.0, 0.3, 2.5, 0.05, ClickGUIModule::liquidGlass, Representation.PERCENTAGE);
    public static final NumberProperty frost = new NumberProperty("Frost", 14.0, 2.0, 40.0, 1.0, ClickGUIModule::liquidGlass, Representation.INT);
    public static final NumberProperty rimLight = new NumberProperty("Rim Light", 1.0, 0.0, 2.0, 0.05, ClickGUIModule::liquidGlass, Representation.PERCENTAGE);
    public static final NumberProperty grain = new NumberProperty("Grain", 1.0, 0.0, 2.0, 0.05, ClickGUIModule::liquidGlass, Representation.PERCENTAGE);
    public static final NumberProperty refraction = new NumberProperty("Refraction", 30.0, 0.0, 80.0, 1.0, ClickGUIModule::liquidGlass, Representation.INT);
    public static final ModeProperty<SwitchColor> switchColor = new ModeProperty<SwitchColor>("Switch Color", SwitchColor.THEME, ClickGUIModule::liquidGlass);
    public static final DescriptorProperty guiHeader = new DescriptorProperty("CLICK GUI", 6, 2);
    public static final ModeProperty<Mode> mode = new ModeProperty<Mode>("Mode", Mode.ATMOSPHERE);
    public static final ModeProperty<ImGuiStyleType> style = new ModeProperty<ImGuiStyleType>("Style", ImGuiStyleType.REGULAR, () -> mode.getValue() == Mode.IMGUI);
    private final Property<Boolean> closePrevious = new Property<Boolean>("Close Previous", true, () -> mode.getValue() == Mode.ATMOSPHERE);
    public static final Property<Boolean> keybinds = new Property<Boolean>("Keybinds In GUI", true, () -> mode.getValue() == Mode.ATMOSPHERE);
    public static final Property<Boolean> tooltips = new Property<Boolean>("Tooltips", true, () -> mode.getValue() == Mode.ATMOSPHERE);
    public static final Property<Boolean> logoInGuis = new Property<Boolean>("Logo In GUIS", false);

    public Property<Boolean> getClosePrevious() {
        return this.closePrevious;
    }

    @Override
    public void onEnable() {
        switch ((Mode)((Object)mode.getValue())) {
            case ATMOSPHERE: {
                mc.displayGuiScreen(Yuri.INSTANCE.getAtmosphereClickGui());
                break;
            }
            case IMGUI: {
                mc.displayGuiScreen(Yuri.INSTANCE.getImGuiClickGui());
                break;
            }
            case CSGO: {
                mc.displayGuiScreen(Yuri.INSTANCE.getCsgoClickGui());
                break;
            }
            case SIGMA: {
                mc.displayGuiScreen(Yuri.INSTANCE.getSigmaClickGui());
            }
        }
    }

    @Override
    public void onDisable() {
        if (ClickGUIModule.mc.currentScreen == Yuri.INSTANCE.getAtmosphereClickGui() && !Yuri.INSTANCE.getAtmosphereClickGui().isClosing()) {
            Yuri.INSTANCE.getAtmosphereClickGui().beginClose();
        } else if (ClickGUIModule.mc.currentScreen == Yuri.INSTANCE.getImGuiClickGui() && !Yuri.INSTANCE.getImGuiClickGui().isClosing()) {
            Yuri.INSTANCE.getImGuiClickGui().beginClose();
        } else if (ClickGUIModule.mc.currentScreen == Yuri.INSTANCE.getCsgoClickGui() && !Yuri.INSTANCE.getCsgoClickGui().isClosing()) {
            Yuri.INSTANCE.getCsgoClickGui().beginClose();
        } else if (ClickGUIModule.mc.currentScreen == Yuri.INSTANCE.getSigmaClickGui() && !Yuri.INSTANCE.getSigmaClickGui().isClosing()) {
            Yuri.INSTANCE.getSigmaClickGui().beginClose();
        }
    }

    public static enum Color {
        YURI("Sayori"),
        NOVOLINE("Novoline"),
        RAINBOW("Rainbow"),
        ASTOLFO("Astolfo"),
        TENACITY("Tenacity"),
        SUNSET("Sunset"),
        PURPLE("Purple"),
        ROYAL_BLUE("Royal Blue"),
        PASTEL_PURPLE("Pastel Purple"),
        PASTEL_BLUE("Pastel Blue"),
        MIDNIGHT("Midnight"),
        OCEAN_BLUE("Ocean Blue"),
        TURQUOISE("Turquoise"),
        PINK("Pink"),
        LIME("Lime"),
        FOREST_GREEN("Forest Green"),
        GOLD("Gold"),
        ORANGE("Orange"),
        RED("Red"),
        ICE_BLUE("Ice Blue"),
        MONOCHROME("Monochrome"),
        CUSTOM("Custom");

        public final String name;

        private Color(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static boolean liquidGlass() {
        return uiStyle.getValue() != UiStyle.CLASSIC;
    }

    public static enum MenuBackground {
        THEME("Theme Tinted"),
        ORIGINAL("Original");

        public final String name;

        private MenuBackground(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum GlassTint {
        GRAPHITE("Graphite"),
        THEME("Theme"),
        CUSTOM("Custom");

        public final String name;

        private GlassTint(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum SwitchColor {
        THEME("Theme"),
        GREEN("Green");

        public final String name;

        private SwitchColor(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum UiStyle {
        LIQUID_GLASS("Liquid Glass"),
        CLASSIC("Classic");

        public final String name;

        private UiStyle(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum Mode {
        ATMOSPHERE("Atmospehere"),
        IMGUI("ImGui"),
        CSGO("CSGO"),
        SIGMA("Sigma");

        public final String name;

        private Mode(String name) {
            this.name = name;
        }

        public String toString() {
            return this.name;
        }
    }
}

