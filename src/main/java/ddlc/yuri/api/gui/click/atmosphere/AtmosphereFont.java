package ddlc.yuri.api.gui.click.atmosphere;

import ddlc.yuri.api.font.CustomFontRenderer;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.renderer.GlStateManager;

/**
 * CustomFontRenderer rasterises glyphs assuming two screen pixels per GUI unit. At GUI scale 3/4
 * (the Auto setting on 1080p+) that texture gets stretched, which is what made the click GUI look
 * pixelated. This renders glyphs from a font `density` times larger, drawn scaled back down, while
 * keeping the original font's metrics so every layout calculation stays the same.
 */
public final class AtmosphereFont
extends CustomFontRenderer {
    private static final Map<String, AtmosphereFont> CACHE = new LinkedHashMap<String, AtmosphereFont>(8, 0.75f, true){

        @Override
        protected boolean removeEldestEntry(Map.Entry<String, AtmosphereFont> eldest) {
            return this.size() > 8;
        }
    };
    private final CustomFontRenderer metrics;
    private final float density;

    private AtmosphereFont(String name, float size, float density, CustomFontRenderer metrics) {
        super(name, size * density, 0, true, false);
        this.metrics = metrics;
        this.density = density;
    }

    /** @param metrics the original-resolution font whose sizes the layout was designed around */
    public static synchronized CustomFontRenderer get(String name, float size, float density, CustomFontRenderer metrics) {
        // don't bother below ~1.25x; very large atlases would also run out of texture space
        float snapped = Math.round(Math.min(3.0f, density) * 4.0f) / 4.0f;
        if (snapped < 1.25f || metrics == null) {
            return metrics;
        }
        String key = name + "|" + size + "|" + snapped;
        AtmosphereFont font = CACHE.get(key);
        if (font == null) {
            font = new AtmosphereFont(name, size, snapped, metrics);
            CACHE.put(key, font);
        }
        return font;
    }

    @Override
    public int getStringWidth(String text) {
        return this.metrics.getStringWidth(text);
    }

    @Override
    public int getHeight() {
        return this.metrics.getHeight();
    }

    // Every drawString / drawCenteredString / shadow variant funnels into this one.
    @Override
    public float drawString(String text, double x, double y, int color, boolean shadow) {
        if (text == null) {
            return 0.0f;
        }
        GlStateManager.pushMatrix();
        // the renderer draws its cell 2 units above y; keep that offset in unscaled units
        GlStateManager.translate(x, y - 2.0, 0.0);
        GlStateManager.scale(1.0f / this.density, 1.0f / this.density, 1.0f);
        float end = super.drawString(text, 0.0, 2.0, color, shadow);
        GlStateManager.popMatrix();
        return (float)x + end / this.density;
    }
}
