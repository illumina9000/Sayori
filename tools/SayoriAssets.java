import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.io.File;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/**
 * Generates the Sayori branding assets into src/main/resources.
 * args: <built Yuri.jar (for the fonts)> <art dir> <resources out dir>
 * e.g. javac tools/SayoriAssets.java && java -Djava.awt.headless=true -cp tools SayoriAssets build/libs/Yuri.jar art src/main/resources
 */
public final class SayoriAssets {
    // Sayori's hair (sampled from the art): soft coral highlight -> dusky rose
    static final Color CORAL = new Color(238, 152, 136);
    static final Color ROSE = new Color(176, 84, 92);

    public static void main(String[] args) throws Exception {
        ZipFile jar = new ZipFile(args[0]);
        File art = new File(args[1]);
        File gui = new File(args[2], "assets/minecraft/yuri/gui");
        new File(gui, "menu").mkdirs();
        Font bold = Font.createFont(Font.TRUETYPE_FONT, read(jar, "assets/minecraft/yuri/fonts/sf-bold.ttf"));
        Font regular = Font.createFont(Font.TRUETYPE_FONT, read(jar, "assets/minecraft/yuri/fonts/sf.ttf"));

        BufferedImage happy = ImageIO.read(new File(art, "sayori_happy.png"));
        BufferedImage casual = ImageIO.read(new File(art, "sayori_casual.png"));
        BufferedImage startled = removeWhite(ImageIO.read(new File(art, "sayori_scared.png")));
        BufferedImage scared = ImageIO.read(new File(art, "sayori_scared2.png"));
        // companion portraits, head to waist (4:5), framed per image by its head centre / bow top / hair width
        portrait(happy, 490, 105, 325, gui, "sayori.png");            // big smile: default, kills
        portrait(casual, 305, 5, 350, gui, "sayori_calm.png");        // gentle smile: idle chatter
        portrait(startled, 385, 112, 340, gui, "sayori_worried.png"); // startled: taking damage
        portrait(scared, 490, 105, 325, gui, "sayori_scared.png");    // hands up: dying
        // the "Logo" watermark / old portrait slot
        ImageIO.write(happy, "png", new File(gui, "logo.png"));
        // Classic UI style keeps the original Yuri companion portrait
        ImageIO.write(ImageIO.read(read(jar, "assets/minecraft/yuri/gui/logo.png")), "png", new File(gui, "yuri_logo.png"));

        BufferedImage textLogo = textLogo(bold, "Sayori", 1800);
        ImageIO.write(textLogo, "png", new File(gui, "menu/text_logo.png"));
        ImageIO.write(textLogo, "png", new File(gui, "text_logo.png"));
        ImageIO.write(splash(bold, regular), "jpg", new File(gui, "yuri_splash.jpg"));

        for (String icon : new String[]{"singleplayer", "multiplayer", "alt", "options", "shop"}) {
            BufferedImage src = ImageIO.read(read(jar, "assets/minecraft/yuri/gui/menu/" + icon + ".png"));
            ImageIO.write(recolour(src), "png", new File(gui, "menu/" + icon + ".png"));
        }
        jar.close();
        System.out.println("Sayori assets written to " + gui);
    }

    static InputStream read(ZipFile jar, String path) throws Exception {
        ZipEntry e = jar.getEntry(path);
        if (e == null) {
            throw new IllegalStateException("missing " + path);
        }
        return jar.getInputStream(e);
    }

    /**
     * Crop around her head. cx = head centre x, top = top of the bow, hair = hair width (all in
     * source px). The reference framing (hair 325 px wide) is 500 x 624 starting 38 px above the bow.
     */
    static void portrait(BufferedImage src, int cx, int top, int hair, File gui, String name) throws Exception {
        float k = hair / 325f;
        int w = Math.round(500 * k);
        int h = Math.round(624 * k);
        int x = cx - w / 2;
        int y = top - Math.round(38 * k);
        // pad so crops reaching past the picture edge stay transparent
        int pad = Math.max(w, h);
        BufferedImage padded = new BufferedImage(src.getWidth() + pad * 2, src.getHeight() + pad * 2, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = padded.createGraphics();
        g.drawImage(src, pad, pad, null);
        g.dispose();
        float fx = (x + pad) / (float)padded.getWidth();
        float fy = (y + pad) / (float)padded.getHeight();
        ImageIO.write(crop(padded, fx, fy, w / (float)padded.getWidth(), h / (float)padded.getHeight(), 256, 320), "png", new File(gui, name));
    }

    /** Flood-fill the white backdrop from the edges to transparency (soft edge for near-white). */
    static BufferedImage removeWhite(BufferedImage src) {
        int w = src.getWidth();
        int h = src.getHeight();
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; ++y) {
            for (int x = 0; x < w; ++x) {
                dst.setRGB(x, y, src.getRGB(x, y));
            }
        }
        boolean[] seen = new boolean[w * h];
        java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<int[]>();
        for (int x = 0; x < w; ++x) {
            queue.add(new int[]{x, 0});
            queue.add(new int[]{x, h - 1});
        }
        for (int y = 0; y < h; ++y) {
            queue.add(new int[]{0, y});
            queue.add(new int[]{w - 1, y});
        }
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            int x = p[0];
            int y = p[1];
            if (x < 0 || y < 0 || x >= w || y >= h || seen[y * w + x]) {
                continue;
            }
            seen[y * w + x] = true;
            int argb = dst.getRGB(x, y);
            int lo = Math.min(argb >> 16 & 0xFF, Math.min(argb >> 8 & 0xFF, argb & 0xFF));
            if (lo < 212) {
                continue;
            }
            int alpha = lo >= 246 ? 0 : Math.round(255f * (246 - lo) / 34f);
            dst.setRGB(x, y, Math.min(argb >>> 24, alpha) << 24 | argb & 0xFFFFFF);
            queue.add(new int[]{x + 1, y});
            queue.add(new int[]{x - 1, y});
            queue.add(new int[]{x, y + 1});
            queue.add(new int[]{x, y - 1});
        }
        return dst;
    }

    static BufferedImage crop(BufferedImage src, float fx, float fy, float fw, float fh, int outW, int outH) {
        int cw = Math.round(src.getWidth() * fw);
        int ch = Math.round(src.getHeight() * fh);
        int x = Math.round(src.getWidth() * fx);
        int y = Math.round(src.getHeight() * fy);
        BufferedImage dst = new BufferedImage(outW, outH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        // fade the bottom edge so the crop doesn't end in a hard line
        g.drawImage(src, 0, 0, outW, outH, x, y, x + cw, y + ch, null);
        g.setComposite(AlphaComposite.DstIn);
        g.setPaint(new GradientPaint(0, outH * 0.86f, new Color(0, 0, 0, 255), 0, outH, new Color(0, 0, 0, 0)));
        g.fillRect(0, 0, outW, outH);
        g.dispose();
        return dst;
    }

    /** White word, coral -> rose outline, soft drop shadow (same layout as the old text logo). */
    static BufferedImage textLogo(Font base, String word, int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Font font = base.deriveFont(Font.PLAIN, size * 0.235f);
        FontRenderContext frc = new FontRenderContext(null, true, true);
        TextLayout layout = new TextLayout(word, font, frc);
        java.awt.geom.Rectangle2D b = layout.getBounds();
        float tx = (float)((size - b.getWidth()) / 2 - b.getX());
        float ty = (float)((size - b.getHeight()) / 2 - b.getY());
        Shape outline = layout.getOutline(AffineTransform.getTranslateInstance(tx, ty));

        BufferedImage shadow = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D sg = shadow.createGraphics();
        aa(sg);
        sg.translate(size * 0.012, size * 0.018);
        sg.setColor(new Color(40, 10, 12, 150));
        sg.fill(outline);
        sg.dispose();
        shadow = blur(blur(shadow, 9), 9);

        Graphics2D g = img.createGraphics();
        aa(g);
        g.drawImage(shadow, 0, 0, null);
        g.setStroke(new BasicStroke(size * 0.016f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setPaint(new GradientPaint((float)(tx + b.getX()), 0, CORAL, (float)(tx + b.getX() + b.getWidth()), 0, ROSE));
        g.draw(outline);
        g.setColor(Color.WHITE);
        g.fill(outline);
        g.dispose();
        return img;
    }

    static BufferedImage splash(Font bold, Font regular) {
        int w = 1920;
        int h = 1080;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        aa(g);
        g.setColor(new Color(17, 15, 16));
        g.fillRect(0, 0, w, h);
        // faint warm glow behind the text
        java.awt.RadialGradientPaint glow = new java.awt.RadialGradientPaint(w / 2f, h / 2f - 40f, w * 0.45f, new float[]{0f, 1f}, new Color[]{new Color(238, 152, 136, 46), new Color(238, 152, 136, 0)});
        g.setPaint(glow);
        g.fillRect(0, 0, w, h);
        String title = "Welcome back to Sayori!";
        String sub = "Ehehe~ I saved you a seat.";
        Font tf = bold.deriveFont(Font.PLAIN, 128f);
        Font sf = regular.deriveFont(Font.PLAIN, 52f);
        BufferedImage glowLayer = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = glowLayer.createGraphics();
        aa(gg);
        drawCentered(gg, tf, title, w, 560, new Color(255, 220, 210, 170));
        drawCentered(gg, sf, sub, w, 690, new Color(255, 210, 200, 90));
        gg.dispose();
        g.drawImage(blur(blur(glowLayer, 13), 13), 0, 0, null);
        drawCentered(g, tf, title, w, 560, Color.WHITE);
        drawCentered(g, sf, sub, w, 690, new Color(214, 200, 198));
        g.dispose();
        return img;
    }

    static void drawCentered(Graphics2D g, Font f, String s, int w, int baseline, Color c) {
        g.setFont(f);
        g.setColor(c);
        int sw = g.getFontMetrics().stringWidth(s);
        g.drawString(s, (w - sw) / 2, baseline);
    }

    /** Menu icon glyphs: magenta -> coral (hue rotate, a little less saturated). */
    static BufferedImage recolour(BufferedImage src) {
        BufferedImage dst = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        float[] coral = Color.RGBtoHSB(CORAL.getRed(), CORAL.getGreen(), CORAL.getBlue(), null);
        for (int y = 0; y < src.getHeight(); ++y) {
            for (int x = 0; x < src.getWidth(); ++x) {
                int argb = src.getRGB(x, y);
                int a = argb >>> 24;
                int r = argb >> 16 & 0xFF;
                int gr = argb >> 8 & 0xFF;
                int b = argb & 0xFF;
                float[] hsb = Color.RGBtoHSB(r, gr, b, null);
                if (hsb[1] > 0.25f) {
                    int rgb = Color.HSBtoRGB(coral[0], Math.min(hsb[1], 0.55f), Math.max(hsb[2] * 0.95f, 0.0f));
                    argb = a << 24 | rgb & 0xFFFFFF;
                }
                dst.setRGB(x, y, argb);
            }
        }
        return dst;
    }

    static void aa(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    static BufferedImage blur(BufferedImage src, int radius) {
        int size = radius * 2 + 1;
        float[] data = new float[size];
        float sigma = radius / 2f;
        float sum = 0f;
        for (int i = 0; i < size; ++i) {
            float x = i - radius;
            data[i] = (float)Math.exp(-x * x / (2 * sigma * sigma));
            sum += data[i];
        }
        for (int i = 0; i < size; ++i) {
            data[i] /= sum;
        }
        BufferedImage padded = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = padded.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        BufferedImage h = new ConvolveOp(new Kernel(size, 1, data), ConvolveOp.EDGE_NO_OP, null).filter(padded, null);
        return new ConvolveOp(new Kernel(1, size, data), ConvolveOp.EDGE_NO_OP, null).filter(h, null);
    }
}
