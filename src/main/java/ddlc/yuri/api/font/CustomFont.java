/*
 * Decompiled with CFR 0.152.
 */
package ddlc.yuri.api.font;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.lwjgl.opengl.GL11;

public class CustomFont {
    private float imgSize = 1024.0f;
    protected CharData[] charData = new CharData[65536];
    protected Font font;
    protected boolean antiAlias;
    protected boolean fractionalMetrics;
    protected int fontHeight = -1;
    protected int charOffset = 0;
    protected DynamicTexture tex;
    private static final int PADDING = 2;
    protected int missingCharAdvance = 8;
    private static final int FALLBACK_CHAR_LIMIT = 11264;
    private static final String[] FALLBACK_FONT_NAMES = new String[]{"Segoe UI Symbol", "Segoe UI Emoji", "Noto Sans Symbols", "Noto Sans Symbols 2", "Apple Symbols", "DejaVu Sans", "Symbola", "Arial Unicode MS"};
    private static final int[][] GLYPH_RANGES = new int[][]{{32, 128}, {160, 384}, {896, 976}, {8304, 8352}, {8704, 9216}, {9472, 9728}, {9904, 10176}, {65279, 65280}};
    private int[] inkScratch = new int[0];

    public CustomFont(Font font, boolean antiAlias, boolean fractionalMetrics) {
        this.font = font;
        this.antiAlias = antiAlias;
        this.fractionalMetrics = fractionalMetrics;
        this.tex = this.setupTexture(font, antiAlias, fractionalMetrics, this.charData);
    }

    public DynamicTexture setupTexture(Font font, boolean antiAlias, boolean fractionalMetrics, CharData[] chars) {
        BufferedImage img = this.generateFontImage(font, antiAlias, fractionalMetrics, chars);
        try {
            DynamicTexture texture = new DynamicTexture(img);
            GL11.glBindTexture(3553, texture.getGlTextureId());
            GL11.glTexParameteri(3553, 10241, 9729);
            GL11.glTexParameteri(3553, 10240, 9729);
            GL11.glTexParameteri(3553, 10242, 10496);
            GL11.glTexParameteri(3553, 10243, 10496);
            return texture;
        }
        catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public int getCharOffset() {
        return this.charOffset;
    }

    public void setCharOffset(int charOffset) {
        this.charOffset = charOffset;
    }

    protected BufferedImage generateFontImage(Font font, boolean antiAlias, boolean fractionalMetrics, CharData[] chars) {
        int baseInkHeight;
        int baseInkCenter;
        int imgSize = (int)this.imgSize;
        BufferedImage bufferedImage = new BufferedImage(imgSize, imgSize, 2);
        Graphics2D g = (Graphics2D)bufferedImage.getGraphics();
        g.setFont(font);
        g.setColor(new Color(255, 255, 255, 0));
        g.fillRect(0, 0, imgSize, imgSize);
        g.setColor(Color.WHITE);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, fractionalMetrics ? RenderingHints.VALUE_FRACTIONALMETRICS_ON : RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, antiAlias ? RenderingHints.VALUE_TEXT_ANTIALIAS_ON : RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, antiAlias ? RenderingHints.VALUE_ANTIALIAS_ON : RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        for (int[] range : GLYPH_RANGES) {
            for (int i = range[0]; i < range[1] && i < chars.length; ++i) {
                if (chars[i] != null) continue;
                chars[i] = new CharData();
            }
        }
        List<Font> fallbackFonts = this.loadFallbackFonts(font);
        FontMetrics baseMetrics = g.getFontMetrics(font);
        int maxAscent = Math.max(baseMetrics.getMaxAscent(), 1);
        int maxDescent = Math.max(baseMetrics.getMaxDescent(), 1);
        for (Font fallback : fallbackFonts) {
            FontMetrics metrics = g.getFontMetrics(fallback);
            maxAscent = Math.max(maxAscent, metrics.getMaxAscent());
            maxDescent = Math.max(maxDescent, metrics.getMaxDescent());
        }
        int cellHeight = maxAscent + maxDescent;
        Rectangle2D spaceBounds = baseMetrics.getStringBounds(" ", g);
        this.missingCharAdvance = Math.max((int)spaceBounds.getWidth(), 4);
        BufferedImage scratch = new BufferedImage(128, cellHeight + 4, 2);
        Graphics2D scratchG = (Graphics2D)scratch.getGraphics();
        scratchG.setColor(Color.WHITE);
        scratchG.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, antiAlias ? RenderingHints.VALUE_TEXT_ANTIALIAS_ON : RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        scratchG.setRenderingHint(RenderingHints.KEY_ANTIALIASING, antiAlias ? RenderingHints.VALUE_ANTIALIAS_ON : RenderingHints.VALUE_ANTIALIAS_OFF);
        scratchG.setFont(font);
        CustomFont.fillGlyph(scratchG, font, "H", 2.0f, maxAscent);
        scratchG.dispose();
        int hWidth = Math.min((int)baseMetrics.getStringBounds("H", g).getWidth() + 6, 126);
        int[] baseInk = this.measureInk(scratch, 2, 0, hWidth, cellHeight);
        if (baseInk != null) {
            baseInkCenter = (baseInk[0] + baseInk[1]) / 2;
            baseInkHeight = baseInk[1] - baseInk[0] + 1;
        } else {
            baseInkCenter = maxAscent - baseMetrics.getMaxAscent() / 2;
            baseInkHeight = (int)((double)baseMetrics.getMaxAscent() * 0.75);
        }
        int baseGlyphTop = maxAscent - baseMetrics.getMaxAscent();
        int symbolMaxInkHeight = (int)((double)baseInkHeight * 1.4);
        int[] cursor = new int[]{0, 1};
        for (int[] range : GLYPH_RANGES) {
            this.rasterizeRange(g, chars, bufferedImage, font, baseMetrics, font, range[0], range[1], cursor, imgSize, cellHeight, maxAscent, baseGlyphTop, baseInkCenter, symbolMaxInkHeight);
        }
        if (fallbackFonts.isEmpty()) {
            this.fontHeight = baseMetrics.getHeight();
            return bufferedImage;
        }
        Font logicalFallback = fallbackFonts.get(fallbackFonts.size() - 1);
        for (int[] range : GLYPH_RANGES) {
            if (range[0] < 8192) continue;
            for (Font fallback : fallbackFonts) {
                this.rasterizeRange(g, chars, bufferedImage, fallback, g.getFontMetrics(fallback), font, range[0], range[1], cursor, imgSize, cellHeight, maxAscent, baseGlyphTop, baseInkCenter, symbolMaxInkHeight);
            }
        }
        this.rasterizeRange(g, chars, bufferedImage, logicalFallback, g.getFontMetrics(logicalFallback), font, 9472, 9648, cursor, imgSize, cellHeight, maxAscent, baseGlyphTop, baseInkCenter, symbolMaxInkHeight);
        this.fontHeight = baseMetrics.getHeight();
        return bufferedImage;
    }

    private void rasterizeRange(Graphics2D g, CharData[] chars, BufferedImage atlas, Font renderFont, FontMetrics metrics, Font baseFont, int from, int to, int[] cursor, int imgSize, int cellHeight, int maxAscent, int baseGlyphTop, int baseInkCenter, int symbolMaxInkHeight) {
        int positionX = cursor[0];
        int positionY = cursor[1];
        boolean isBase = renderFont == baseFont;
        for (int i = from; i < to; ++i) {
            char ch = (char)i;
            if (chars[i] == null || chars[i].valid || Character.isISOControl(ch) || CustomFont.isZeroWidth(ch) || !renderFont.canDisplay(ch)) continue;
            int advance = (int)metrics.getStringBounds(String.valueOf(ch), g).getWidth();
            if (positionX + advance + 8 + 2 >= imgSize) {
                positionX = 0;
                positionY += cellHeight + 2;
            }
            if (positionY + cellHeight + 2 >= imgSize) break;
            CharData charData = chars[i];
            charData.width = advance + 8;
            charData.height = cellHeight;
            charData.storedX = positionX;
            charData.storedY = positionY;
            charData.valid = true;
            g.setFont(renderFont);
            if (isBase) {
                CustomFont.fillGlyph(g, renderFont, String.valueOf(ch), positionX + 2, positionY + maxAscent);
            } else {
                g.drawString(String.valueOf(ch), positionX + 2, positionY + maxAscent);
            }
            int[] ink = this.measureInk(atlas, positionX + 2, positionY, advance + 4, cellHeight);
            if (ink == null) {
                if (ch != ' ' && ch != '\u00a0') {
                    charData.width = 8;
                }
            } else {
                charData.glyphTop = !isBase && ink[1] - ink[0] + 1 <= symbolMaxInkHeight ? (ink[0] + ink[1]) / 2 - baseInkCenter + 12 : baseGlyphTop;
            }
            positionX += charData.width + 2;
        }
        cursor[0] = positionX;
        cursor[1] = positionY;
    }

    /*
     * Fills the glyph outline instead of calling drawString. Java's hinted TrueType rasteriser
     * mangles several glyphs of the bundled fonts (sf.ttf's "t" loses the right half of its
     * crossbar, "Z"/"7"/"j" get squashed), so the GUI showed letters that looked cut off.
     * The outlines themselves are fine and the advances stay the same, so layout is unchanged.
     */
    private static void fillGlyph(Graphics2D g, Font font, String text, float x, float y) {
        g.fill(font.createGlyphVector(g.getFontRenderContext(), text).getOutline(x, y));
    }

    private int[] measureInk(BufferedImage image, int x, int y, int width, int height) {
        int[] nArray;
        width = Math.min(width, image.getWidth() - x);
        height = Math.min(height, image.getHeight() - y);
        if (width <= 0 || height <= 0) {
            return null;
        }
        int needed = width * height;
        if (this.inkScratch.length < needed) {
            this.inkScratch = new int[needed];
        }
        int[] pixels = this.inkScratch;
        image.getRGB(x, y, width, height, pixels, 0, width);
        int top = -1;
        int bottom = -1;
        for (int row = 0; row < height; ++row) {
            for (int col = 0; col < width; ++col) {
                if (pixels[row * width + col] >>> 24 == 0) continue;
                if (top < 0) {
                    top = row;
                }
                bottom = row;
            }
        }
        if (top < 0) {
            nArray = null;
        } else {
            int[] nArray2 = new int[2];
            nArray2[0] = top;
            nArray = nArray2;
            nArray2[1] = bottom;
        }
        return nArray;
    }

    private List<Font> loadFallbackFonts(Font base) {
        ArrayList<Font> fallbacks = new ArrayList<Font>();
        float size = base.getSize2D();
        for (String name : FALLBACK_FONT_NAMES) {
            Font candidate = new Font(name, 0, 1).deriveFont(size);
            if (!candidate.getFamily().equalsIgnoreCase(name)) continue;
            fallbacks.add(candidate);
        }
        fallbacks.add(new Font("Dialog", 0, 1).deriveFont(size));
        return fallbacks;
    }

    public void drawChar(CharData[] chars, char c, float x, float y) throws ArrayIndexOutOfBoundsException {
        try {
            if (chars[c] == null || !chars[c].valid) {
                return;
            }
            this.drawQuad(x, y - (float)chars[c].glyphTop, chars[c].width, chars[c].height, chars[c].storedX, chars[c].storedY, chars[c].width, chars[c].height);
        }
        catch (Exception e) {
            e.printStackTrace();
        }
    }

    protected void drawQuad(float x, float y, float width, float height, float srcX, float srcY, float srcWidth, float srcHeight) {
        float renderSRCX = srcX / this.imgSize;
        float renderSRCY = srcY / this.imgSize;
        float renderSRCWidth = srcWidth / this.imgSize;
        float renderSRCHeight = srcHeight / this.imgSize;
        GL11.glTexCoord2f(renderSRCX + renderSRCWidth, renderSRCY);
        GL11.glVertex2d(x + width, y);
        GL11.glTexCoord2f(renderSRCX, renderSRCY);
        GL11.glVertex2d(x, y);
        GL11.glTexCoord2f(renderSRCX, renderSRCY + renderSRCHeight);
        GL11.glVertex2d(x, y + height);
        GL11.glTexCoord2f(renderSRCX, renderSRCY + renderSRCHeight);
        GL11.glVertex2d(x, y + height);
        GL11.glTexCoord2f(renderSRCX + renderSRCWidth, renderSRCY + renderSRCHeight);
        GL11.glVertex2d(x + width, y + height);
        GL11.glTexCoord2f(renderSRCX + renderSRCWidth, renderSRCY);
        GL11.glVertex2d(x + width, y);
    }

    public int getStringHeight(String text) {
        return this.getHeight();
    }

    public int getHeight() {
        return Math.round((float)(this.fontHeight - 8) / 2.0f);
    }

    public int getStringWidth(String text) {
        if (text == null) {
            return 0;
        }
        int width = 0;
        for (int i = 0; i < text.length(); ++i) {
            char c = text.charAt(i);
            if (c >= '\u0000' && c < this.charData.length && this.charData[c] != null && this.charData[c].valid) {
                width += this.charData[c].width - 8 + this.charOffset;
                continue;
            }
            width += this.advanceFor(c);
        }
        return width / 2;
    }

    protected int advanceFor(char c) {
        if (Character.isISOControl(c) || CustomFont.isZeroWidth(c)) {
            return 0;
        }
        int type = Character.getType(c);
        if (type == 0 || type == 18 || type == 19) {
            return 0;
        }
        if (CustomFont.isWideEastAsian(c)) {
            return this.missingCharAdvance * 2;
        }
        return this.missingCharAdvance;
    }

    protected static boolean isWideEastAsian(char c) {
        return c >= '\u2e80' && c <= '\u9fff' || c >= '\uac00' && c <= '\ud7af' || c >= '\uf900' && c <= '\ufaff' || c >= '\uff00' && c <= '\uff60' || c >= '\uffe0' && c <= '\uffe6';
    }

    protected static boolean isZeroWidth(char c) {
        int type = Character.getType(c);
        return type == 16 || type == 6 || type == 8;
    }

    public boolean isAntiAlias() {
        return this.antiAlias;
    }

    public void setAntiAlias(boolean antiAlias) {
        if (this.antiAlias != antiAlias) {
            this.antiAlias = antiAlias;
            this.tex = this.setupTexture(this.font, antiAlias, this.fractionalMetrics, this.charData);
        }
    }

    public boolean isFractionalMetrics() {
        return this.fractionalMetrics;
    }

    public void setFractionalMetrics(boolean fractionalMetrics) {
        if (this.fractionalMetrics != fractionalMetrics) {
            this.fractionalMetrics = fractionalMetrics;
            this.tex = this.setupTexture(this.font, this.antiAlias, fractionalMetrics, this.charData);
        }
    }

    public Font getFont() {
        return this.font;
    }

    public void setFont(Font font) {
        this.font = font;
        this.tex = this.setupTexture(font, this.antiAlias, this.fractionalMetrics, this.charData);
    }

    protected class CharData {
        public int width;
        public int height;
        public int storedX;
        public int storedY;
        public int glyphTop;
        public boolean valid;

        protected CharData() {
        }
    }
}

