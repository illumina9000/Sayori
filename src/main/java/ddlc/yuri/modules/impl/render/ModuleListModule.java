package ddlc.yuri.modules.impl.render;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.events.annotations.EventHook;
import ddlc.yuri.utils.render.glass.LiquidGlass;
import ddlc.yuri.utils.render.glass.Shape;
import ddlc.yuri.api.events.impl.render.Render2DEvent;
import ddlc.yuri.api.events.impl.render.Shader2DEvent;
import ddlc.yuri.api.font.CustomFontRenderer;
import ddlc.yuri.api.properties.Property;
import ddlc.yuri.api.properties.impl.ModeProperty;
import ddlc.yuri.api.properties.impl.NumberProperty;
import ddlc.yuri.managers.impl.ColorManager;
import ddlc.yuri.modules.Module;
import ddlc.yuri.modules.ModuleCategory;
import ddlc.yuri.modules.ModuleInfo;
import ddlc.yuri.utils.render.FontUtils;
import ddlc.yuri.utils.render.RenderUtils;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;

/**
 * Enabled-module list pinned to any screen corner. Rows are sorted longest first so the list
 * steps away from the corner, slide in/out from the screen edge, and the whole list shrinks
 * when it would not fit on screen.
 */
@ModuleInfo(label="ModuleList", category=ModuleCategory.RENDER, description="Lists your enabled modules in a corner of the screen")
public class ModuleListModule
extends Module {
    private static final float MARGIN = 2.0f;
    private static final float BAR_WIDTH = 1.5f;
    private static final float MIN_SCALE = 0.35f;
    private final ModeProperty<Corner> corner = new ModeProperty<Corner>("Corner", Corner.TOP_RIGHT);
    private final ModeProperty<Size> size = new ModeProperty<Size>("Size", Size.MEDIUM);
    private final Property<Boolean> suffixes = new Property<Boolean>("Show Suffix", true);
    private final Property<Boolean> lowercase = new Property<Boolean>("Lowercase", false);
    private final Property<Boolean> hideVisuals = new Property<Boolean>("Hide Visuals", false);
    private final Property<Boolean> accentBar = new Property<Boolean>("Accent Bar", true);
    private final Property<Boolean> background = new Property<Boolean>("Background", true);
    private final NumberProperty backgroundOpacity = new NumberProperty("Background Opacity", 110.0, 0.0, 255.0, 1.0, this.background::getValue);
    private final Map<Module, Float> progress = new HashMap<Module, Float>();
    private final List<Row> rows = new ArrayList<Row>();
    private float scale = 1.0f;
    private long lastFrame;

    @Override
    public void onEnable() {
        this.progress.clear();
        this.lastFrame = 0L;
    }

    @EventHook(value=4)
    public void onRender2D(Render2DEvent event) {
        this.update();
        this.draw(false);
    }

    // blur/bloom/shadow passes: only the backgrounds, so text stays crisp
    @EventHook(value=4)
    public void onShader2D(Shader2DEvent event) {
        if (this.background.getValue().booleanValue()) {
            this.draw(true);
        }
    }

    private void update() {
        long now = System.currentTimeMillis();
        float delta = this.lastFrame == 0L ? 1.0f : Math.min(0.1f, (float)(now - this.lastFrame) / 1000.0f);
        this.lastFrame = now;
        float ease = 1.0f - (float)Math.exp(-14.0f * delta);
        CustomFontRenderer font = this.font();
        this.rows.clear();
        for (Module module : Yuri.INSTANCE.getModuleManager().getModules()) {
            float target = this.shows(module) ? 1.0f : 0.0f;
            Float stored = this.progress.get(module);
            float current = stored == null ? target : stored;
            current += (target - current) * ease;
            if (Math.abs(target - current) < 0.005f) {
                current = target;
            }
            this.progress.put(module, current);
            if (current <= 0.0f) continue;
            String text = this.text(module);
            this.rows.add(new Row(text, font.getStringWidth(text), current, target > 0.0f));
        }
        this.rows.sort((a, b) -> a.width != b.width ? Float.compare(b.width, a.width) : a.text.compareToIgnoreCase(b.text));
        // fit against the settled list (rows still sliding out don't count), so the scale doesn't wobble
        ScaledResolution sr = new ScaledResolution(mc);
        Size size = (Size)((Object)this.size.getValue());
        float height = 0.0f;
        float width = 0.0f;
        for (Row row : this.rows) {
            if (!row.shown) continue;
            height += this.rowHeight(font, size);
            width = Math.max(width, row.width + 2.0f * size.padding + BAR_WIDTH);
        }
        float fit = 1.0f;
        if (height > 0.0f) {
            fit = Math.min(fit, ((float)sr.getScaledHeight() - 2.0f * MARGIN) / height);
            fit = Math.min(fit, (float)sr.getScaledWidth() * 0.5f / width);
        }
        fit = Math.max(MIN_SCALE, fit);
        this.scale += (fit - this.scale) * ease;
    }

    private void draw(boolean shapesOnly) {
        if (this.rows.isEmpty()) {
            return;
        }
        if (ClickGUIModule.liquidGlass()) {
            // glass blurs on its own; skip the post-processing mask passes
            if (!shapesOnly) {
                this.drawGlass();
            }
            return;
        }
        ScaledResolution sr = new ScaledResolution(mc);
        Corner corner = (Corner)((Object)this.corner.getValue());
        Size size = (Size)((Object)this.size.getValue());
        CustomFontRenderer font = this.font();
        float rowHeight = this.rowHeight(font, size);
        float pad = size.padding;
        float bar = this.accentBar.getValue() != false ? BAR_WIDTH : 0.0f;
        int bgAlpha = this.background.getValue() != false ? ((Double)this.backgroundOpacity.getValue()).intValue() : 0;
        // draw in corner-local units: x/y grow inward from the anchor, mirrored for right/bottom corners
        float anchorX = corner.right ? (float)sr.getScaledWidth() - MARGIN : MARGIN;
        float anchorY = corner.bottom ? (float)sr.getScaledHeight() - MARGIN : MARGIN;
        GlStateManager.pushMatrix();
        GlStateManager.translate(anchorX, anchorY, 0.0f);
        GlStateManager.scale(this.scale, this.scale, 1.0f);
        float offset = 0.0f;
        for (int i = 0; i < this.rows.size(); ++i) {
            Row row = this.rows.get(i);
            float eased = row.progress * row.progress * (3.0f - 2.0f * row.progress);
            float width = row.width + 2.0f * pad + bar;
            float slide = (1.0f - eased) * (width + MARGIN + 4.0f);
            float left = corner.right ? -width + slide : -slide;
            float top = corner.bottom ? -offset - rowHeight : offset;
            int color = ModuleListModule.withAlpha(ModuleListModule.themeColor(i), eased);
            if (bgAlpha > 0) {
                Gui.drawRect(left, top, left + width, top + rowHeight, new Color(0, 0, 0, Math.round((float)bgAlpha * eased)).getRGB());
            }
            if (bar > 0.0f) {
                float barLeft = corner.right ? left + width - bar : left;
                Gui.drawRect(barLeft, top, barLeft + bar, top + rowHeight, color);
            }
            if (!shapesOnly) {
                float textX = corner.right ? left + pad : left + bar + pad;
                font.drawStringWithShadow(row.text, textX, top + pad, color);
            }
            offset += rowHeight * eased;
        }
        GlStateManager.popMatrix();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    /** One glass capsule per module, with a theme-coloured dot on the anchored side. */
    private void drawGlass() {
        ScaledResolution sr = new ScaledResolution(mc);
        Corner corner = (Corner)((Object)this.corner.getValue());
        Size size = (Size)((Object)this.size.getValue());
        CustomFontRenderer font = this.font();
        float rowHeight = this.rowHeight(font, size) + 2.0f;
        float gap = 2.0f;
        float pad = size.padding + 3.0f;
        float dot = this.accentBar.getValue() != false ? Math.max(3.0f, rowHeight * 0.22f) : 0.0f;
        boolean glassBg = this.background.getValue() != false && ((Double)this.backgroundOpacity.getValue()).intValue() > 0;
        float anchorX = corner.right ? (float)sr.getScaledWidth() - MARGIN : MARGIN;
        float anchorY = corner.bottom ? (float)sr.getScaledHeight() - MARGIN : MARGIN;
        GlStateManager.pushMatrix();
        GlStateManager.translate(anchorX, anchorY, 0.0f);
        GlStateManager.scale(this.scale, this.scale, 1.0f);
        float offset = 0.0f;
        for (int i = 0; i < this.rows.size(); ++i) {
            Row row = this.rows.get(i);
            float eased = row.progress * row.progress * (3.0f - 2.0f * row.progress);
            float width = row.width + 2.0f * pad + (dot > 0.0f ? dot + 4.0f : 0.0f);
            float slide = (1.0f - eased) * (width + MARGIN + 4.0f);
            float left = corner.right ? -width + slide : -slide;
            float top = corner.bottom ? -offset - rowHeight : offset;
            if (glassBg) {
                LiquidGlass.surface(left, top, width, rowHeight, rowHeight / 2.0f, eased, false);
            }
            float textX = corner.right ? left + pad : left + pad + (dot > 0.0f ? dot + 4.0f : 0.0f);
            if (dot > 0.0f) {
                float dx = corner.right ? left + width - pad - dot : left + pad;
                Shape paint = Shape.tinted(ModuleListModule.themeColor(i) & 0xFFFFFF, 1.0f);
                LiquidGlass.shape(dx, top + (rowHeight - dot) / 2.0f, dot, dot, dot / 2.0f, paint, eased);
            }
            int textColor = Math.round(255.0f * eased) << 24 | 0xFFFFFF;
            if (glassBg) {
                font.drawString(row.text, textX, top + size.padding + 1.0f, textColor);
            } else {
                font.drawStringWithShadow(row.text, textX, top + size.padding + 1.0f, textColor);
            }
            offset += (rowHeight + gap) * eased;
        }
        GlStateManager.popMatrix();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private boolean shows(Module module) {
        if (!module.isVisible() || module == this || module instanceof ClickGUIModule) {
            return false;
        }
        return this.hideVisuals.getValue() == false || module.getCategory() != ModuleCategory.RENDER;
    }

    private String text(Module module) {
        String label = YuriChatModule.displayName(module);
        String suffix = this.suffixes.getValue() != false ? module.getSuffix() : null;
        String text = suffix == null || suffix.isEmpty() ? label : label + " §7" + suffix;
        return this.lowercase.getValue() != false ? text.toLowerCase() : text;
    }

    private CustomFontRenderer font() {
        return FontUtils.getFont("sf", ((Size)((Object)this.size.getValue())).fontSize);
    }

    private float rowHeight(CustomFontRenderer font, Size size) {
        return (float)font.getHeight() + 2.0f * size.padding;
    }

    private static int withAlpha(int rgb, float alpha) {
        return Math.max(4, Math.round(255.0f * Math.max(0.0f, Math.min(1.0f, alpha)))) << 24 | rgb & 0xFFFFFF;
    }

    // same theme colouring as Mod List's "Fade" mode, offset per row
    private static int themeColor(int index) {
        ClickGUIModule.Color theme = (ClickGUIModule.Color)((Object)ClickGUIModule.color.getValue());
        if (theme == ClickGUIModule.Color.ASTOLFO) {
            return RenderUtils.astolfoColors(0, index * 10).getRGB();
        }
        if (theme == ClickGUIModule.Color.RAINBOW || theme == ClickGUIModule.Color.NOVOLINE) {
            float hue = ((float)(System.currentTimeMillis() % 3000L) / 3000.0f + (float)index * 0.035f) % 1.0f;
            return Color.getHSBColor(hue, theme == ClickGUIModule.Color.RAINBOW ? 0.55f : 0.25f, 0.9f).getRGB();
        }
        return RenderUtils.interpolateColorsBackAndForth(((Double)ClickGUIModule.colorSpeed.getValue()).intValue(), index * 10, ColorManager.getColors().getFirst(), ColorManager.getColors().getSecond(), false).getRGB();
    }

    private static final class Row {
        final String text;
        final float width;
        final float progress;
        final boolean shown;

        Row(String text, float width, float progress, boolean shown) {
            this.text = text;
            this.width = width;
            this.progress = progress;
            this.shown = shown;
        }
    }

    public static enum Corner {
        TOP_RIGHT("Top Right", true, false),
        TOP_LEFT("Top Left", false, false),
        BOTTOM_LEFT("Bottom Left", false, true),
        BOTTOM_RIGHT("Bottom Right", true, true);

        public final String name;
        final boolean right;
        final boolean bottom;

        private Corner(String name, boolean right, boolean bottom) {
            this.name = name;
            this.right = right;
            this.bottom = bottom;
        }

        public String toString() {
            return this.name;
        }
    }

    public static enum Size {
        SMALL("Small", 16, 1.5f),
        MEDIUM("Medium", 19, 2.0f),
        LARGE("Large", 23, 2.5f);

        public final String name;
        final int fontSize;
        final float padding;

        private Size(String name, int fontSize, float padding) {
            this.name = name;
            this.fontSize = fontSize;
            this.padding = padding;
        }

        public String toString() {
            return this.name;
        }
    }
}
