package ddlc.yuri.utils.render;

import ddlc.yuri.managers.impl.ColorManager;
import java.awt.Color;

// Fixed palette for color settings, since the click GUIs have no color picker.
public enum NamedColor {
    CLIENT("Client", null),
    RED("Red", new Color(255, 60, 60)),
    DARK_RED("Dark Red", new Color(170, 0, 0)),
    ORANGE("Orange", new Color(255, 150, 30)),
    YELLOW("Yellow", new Color(255, 230, 60)),
    GREEN("Green", new Color(70, 230, 90)),
    DARK_GREEN("Dark Green", new Color(0, 150, 40)),
    AQUA("Aqua", new Color(60, 230, 230)),
    BLUE("Blue", new Color(60, 110, 255)),
    PURPLE("Purple", new Color(170, 80, 255)),
    PINK("Pink", new Color(255, 110, 200)),
    WHITE("White", new Color(255, 255, 255)),
    GRAY("Gray", new Color(150, 150, 150));

    private final String name;
    private final Color color;

    private NamedColor(String name, Color color) {
        this.name = name;
        this.color = color;
    }

    public Color get() {
        return this.color == null ? ColorManager.getColor() : this.color;
    }

    public int rgb() {
        return this.get().getRGB();
    }

    public String toString() {
        return this.name;
    }
}
