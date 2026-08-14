package jp.kshoji.imageio.sample;

import android.app.Activity;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.util.Log;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.text.AttributedString;

import jp.kshoji.java.awt.Color;
import jp.kshoji.java.awt.Font;
import jp.kshoji.java.awt.Graphics2D;
import jp.kshoji.java.awt.Rectangle;
import jp.kshoji.java.awt.Shape;
import jp.kshoji.java.awt.TextRenderMode;
import jp.kshoji.java.awt.color.CMMException;
import jp.kshoji.java.awt.color.ColorSpace;
import jp.kshoji.java.awt.color.ICC_Profile;
import jp.kshoji.java.awt.font.FontRenderContext;
import jp.kshoji.java.awt.font.GlyphVector;
import jp.kshoji.java.awt.font.LineMetrics;
import jp.kshoji.java.awt.geom.AffineTransform;
import jp.kshoji.java.awt.geom.GeneralPath;
import jp.kshoji.java.awt.image.BufferedImage;
import jp.kshoji.java.awt.image.ColorConvertOp;
import jp.kshoji.javax.imageio.ImageIO;

import org.apache.harmony.awt.gl.color.ColorConverter;
import org.apache.harmony.awt.gl.color.ICC_Transform;
import org.apache.harmony.awt.gl.font.FontManager;
import org.apache.harmony.awt.gl.font.fontlib.FLFontManager;

public class MainActivity extends Activity {
    private static final String TAG = "ImageIOSample";
    private final StringBuilder log = new StringBuilder();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Must be set before FontManager / FLFontManager is first loaded.
        System.setProperty("jp.kshoji.java.awt.fontlib", "true");
        System.setProperty("jp.kshoji.java.awt.fonts.dirs", "/system/fonts:/system/font");

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);
        scroll.addView(root);

        TextView text = new TextView(this);
        text.setTextSize(14f);
        root.addView(text);

        TextView drawStringLabel = new TextView(this);
        drawStringLabel.setTextSize(13f);
        drawStringLabel.setText("TextRenderMode (NONE / SSAA_4X / ANDROID_CANVAS):");
        root.addView(drawStringLabel);

        ImageView drawStringView = new ImageView(this);
        drawStringView.setAdjustViewBounds(true);
        root.addView(drawStringView);

        TextView c4Label = new TextView(this);
        c4Label.setTextSize(13f);
        c4Label.setText("Graphics2D C4 (GV / xform / clip / attr):");
        root.addView(c4Label);

        ImageView c4View = new ImageView(this);
        c4View.setAdjustViewBounds(true);
        root.addView(c4View);

        TextView jpegLabel = new TextView(this);
        jpegLabel.setTextSize(13f);
        jpegLabel.setText("JPEG sample:");
        root.addView(jpegLabel);

        ImageView jpegView = new ImageView(this);
        jpegView.setAdjustViewBounds(true);
        root.addView(jpegView);

        setContentView(scroll);

        try {
            runChecks(drawStringView, c4View, jpegView, text);
            text.setText(log.toString());
        } catch (Throwable t) {
            Log.e(TAG, "Sample failed", t);
            log.append("FATAL: ").append(t).append('\n');
            for (StackTraceElement el : t.getStackTrace()) {
                log.append("  at ").append(el).append('\n');
            }
            for (Throwable c = t; c != null; c = c.getCause()) {
                log.append("  cause: ").append(c).append('\n');
            }
            text.setText(log.toString());
        }
    }

    private void runChecks(ImageView drawStringView, ImageView c4View, ImageView jpegView,
            TextView text) throws Exception {
        checkLibraries();

        BufferedImage png = readAsset("sample.png");
        ok("PNG read " + png.getWidth() + "x" + png.getHeight()
                + " pixel0=0x" + Integer.toHexString(png.getRGB(0, 0)));

        BufferedImage gif = readAsset("sample.gif");
        ok("GIF read " + gif.getWidth() + "x" + gif.getHeight());

        BufferedImage jpeg = readAsset("sample.jpg");
        ok("JPEG read " + jpeg.getWidth() + "x" + jpeg.getHeight()
                + " pixel0=0x" + Integer.toHexString(jpeg.getRGB(0, 0)));

        BufferedImage roundtripPng = roundTrip(png, "png");
        ok("PNG write/read roundtrip " + roundtripPng.getWidth() + "x" + roundtripPng.getHeight());

        BufferedImage roundtripJpeg = roundTrip(png, "jpeg");
        ok("JPEG write/read roundtrip " + roundtripJpeg.getWidth() + "x"
                + roundtripJpeg.getHeight());

        // Soft fill is independent of FL; run before font / lcmm smokes.
        checkSoftGraphics();
        checkFl();
        checkGlyphOutline();

        TextRenderMode previousMode = TextRenderMode.getDefault();
        try {
            // Geometric / clip regressions expect binary outline fill.
            TextRenderMode.setDefault(TextRenderMode.NONE);
            BufferedImage drawStringImage = checkDrawString();
            ok("G2D drawString (NONE) baseline ok "
                    + drawStringImage.getWidth() + "x" + drawStringImage.getHeight());

            BufferedImage c4Image = checkDrawStringExtras();
            showBufferedImage(c4View, c4Image);
            ok("G2D C4 extras -> ImageView displayed "
                    + c4Image.getWidth() + "x" + c4Image.getHeight());
            text.setText(log.toString());

            // Mode comparison (default preference = ANDROID_CANVAS).
            BufferedImage modesImage = checkTextRenderModes();
            showBufferedImage(drawStringView, modesImage);
            ok("TextRenderMode panels -> ImageView displayed "
                    + modesImage.getWidth() + "x" + modesImage.getHeight());
        } finally {
            TextRenderMode.setDefault(previousMode);
        }

        checkLcmm();
        checkColorConvertOp();

        showBufferedImage(jpegView, jpeg);
        ok("BufferedImage JPEG -> Bitmap displayed");
        ok("ALL CHECKS PASSED");
    }

    private void showBufferedImage(ImageView view, BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        int[] pixels = new int[w * h];
        image.getRGB(0, 0, w, h, pixels, 0, w);
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h);
        view.setImageBitmap(bitmap);
    }

    private void checkLibraries() {
        String[] libs = {"gl", "jpegdecoder", "jpegencoder", "pngencoder", "lcmm", "FL"};
        for (String lib : libs) {
            try {
                System.loadLibrary(lib);
                ok("loadLibrary(" + lib + ")");
            } catch (UnsatisfiedLinkError e) {
                // lcmm/FL optional for core path; still report
                log.append("WARN loadLibrary(").append(lib).append("): ")
                        .append(e.getMessage()).append('\n');
                Log.w(TAG, "loadLibrary " + lib, e);
            }
        }
    }

    /**
     * Phase A (lcmm): open Little CMS built-in ICC profiles, read tags, run identity transform.
     */
    private void checkLcmm() throws Exception {
        ICC_Profile srgb = ICC_Profile.getInstance(ColorSpace.CS_sRGB);
        int size = srgb.getData().length;
        if (size <= 0) {
            throw new IllegalStateException("sRGB profile size was " + size);
        }
        ok("lcmm ICC_Profile sRGB open size=" + size
                + " class=" + srgb.getProfileClass()
                + " comps=" + srgb.getNumComponents());

        byte[] header = srgb.getData(ICC_Profile.icSigHead);
        if (header == null || header.length < 128) {
            throw new IllegalStateException("sRGB header tag missing or short");
        }
        ok("lcmm ICC_Profile sRGB header tag bytes=" + header.length);

        ICC_Profile gray = ICC_Profile.getInstance(ColorSpace.CS_GRAY);
        ok("lcmm ICC_Profile GRAY open comps=" + gray.getNumComponents());

        ICC_Profile xyz = ICC_Profile.getInstance(ColorSpace.CS_CIEXYZ);
        ok("lcmm ICC_Profile CIEXYZ open class=" + xyz.getProfileClass()
                + " comps=" + xyz.getNumComponents());

        ICC_Profile lrgb = ICC_Profile.getInstance(ColorSpace.CS_LINEAR_RGB);
        ok("lcmm ICC_Profile LINEAR_RGB open comps=" + lrgb.getNumComponents());

        boolean pyccRejected = false;
        try {
            ICC_Profile.getInstance(ColorSpace.CS_PYCC);
        } catch (IllegalArgumentException expected) {
            pyccRejected = true;
        }
        if (!pyccRejected) {
            throw new IllegalStateException("CS_PYCC should be unavailable");
        }
        ok("lcmm CS_PYCC rejected (not bundled)");

        // Identity sRGB → sRGB via multiprofile transform + cmmTranslateColors
        ICC_Transform xform = new ICC_Transform(new ICC_Profile[]{srgb, srgb});
        ColorConverter converter = new ColorConverter();
        short[] src = new short[]{(short) 0x8000, (short) 0x8000, (short) 0x8000};
        short[] dst = converter.translateColor(xform, src, null);
        if (dst == null || dst.length < 3) {
            throw new IllegalStateException("identity transform returned empty");
        }
        int sum = (dst[0] & 0xFFFF) + (dst[1] & 0xFFFF) + (dst[2] & 0xFFFF);
        if (sum == 0) {
            throw new IllegalStateException("identity transform produced all-zero pixels");
        }
        ok("lcmm identity sRGB→sRGB translate ["
                + (dst[0] & 0xFFFF) + "," + (dst[1] & 0xFFFF) + "," + (dst[2] & 0xFFFF) + "]");

        // Invalid profile must surface as IllegalArgumentException (via CMMException)
        boolean rejected = false;
        try {
            ICC_Profile.getInstance(new byte[]{1, 2, 3, 4, 5, 6, 7, 8});
        } catch (IllegalArgumentException expected) {
            rejected = true;
        } catch (CMMException expected) {
            rejected = true;
        }
        if (!rejected) {
            throw new IllegalStateException("invalid ICC data did not throw");
        }
        ok("lcmm invalid profile rejected");
    }

    /**
     * ColorConvertOp / BufferedImage CMS via lcmm.
     */
    private void checkColorConvertOp() throws Exception {
        ColorSpace srgb = ColorSpace.getInstance(ColorSpace.CS_sRGB);
        ColorSpace gray = ColorSpace.getInstance(ColorSpace.CS_GRAY);

        BufferedImage src = new BufferedImage(4, 2, BufferedImage.TYPE_INT_RGB);
        src.setRGB(0, 0, 0xFF0000); // red
        src.setRGB(1, 0, 0x00FF00); // green
        src.setRGB(2, 0, 0x0000FF); // blue
        src.setRGB(3, 0, 0xFFFFFF); // white
        src.setRGB(0, 1, 0x000000); // black
        src.setRGB(1, 1, 0x808080); // mid gray
        src.setRGB(2, 1, 0xFF00FF); // magenta
        src.setRGB(3, 1, 0xFFFF00); // yellow

        // sRGB → sRGB identity (explicit destination)
        BufferedImage identityDst = new BufferedImage(4, 2, BufferedImage.TYPE_INT_RGB);
        ColorConvertOp identityOp = new ColorConvertOp(srgb, srgb, null);
        BufferedImage identityOut = identityOp.filter(src, identityDst);
        if (identityOut != identityDst) {
            throw new IllegalStateException("identity filter did not write into provided dest");
        }
        int identityMismatches = 0;
        for (int y = 0; y < 2; y++) {
            for (int x = 0; x < 4; x++) {
                int a = src.getRGB(x, y) & 0x00FFFFFF;
                int b = identityOut.getRGB(x, y) & 0x00FFFFFF;
                // Allow small CMS rounding error per channel
                int dr = Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF));
                int dg = Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF));
                int db = Math.abs((a & 0xFF) - (b & 0xFF));
                if (dr > 3 || dg > 3 || db > 3) {
                    identityMismatches++;
                }
            }
        }
        if (identityMismatches > 0) {
            throw new IllegalStateException(
                    "sRGB→sRGB identity mismatches=" + identityMismatches);
        }
        ok("ColorConvertOp sRGB→sRGB identity ok");

        // sRGB → GRAY (dest null → createCompatibleDestImage)
        ColorConvertOp grayOp = new ColorConvertOp(srgb, gray, null);
        BufferedImage grayOut = grayOp.filter(src, null);
        if (grayOut == null) {
            throw new IllegalStateException("sRGB→GRAY filter returned null");
        }
        if (grayOut.getWidth() != 4 || grayOut.getHeight() != 2) {
            throw new IllegalStateException("sRGB→GRAY size "
                    + grayOut.getWidth() + "x" + grayOut.getHeight());
        }
        if (grayOut.getColorModel().getNumColorComponents() != 1) {
            throw new IllegalStateException("sRGB→GRAY comps="
                    + grayOut.getColorModel().getNumColorComponents());
        }

        // White should stay bright; black stay dark; red/green/blue become mid-ish gray
        int white = grayOut.getRGB(3, 0) & 0xFF;
        int black = grayOut.getRGB(0, 1) & 0xFF;
        int redGray = grayOut.getRGB(0, 0) & 0xFF;
        int greenGray = grayOut.getRGB(1, 0) & 0xFF;
        int blueGray = grayOut.getRGB(2, 0) & 0xFF;
        if (white < 240) {
            throw new IllegalStateException("GRAY white too dark: " + white);
        }
        if (black > 15) {
            throw new IllegalStateException("GRAY black too bright: " + black);
        }
        if (redGray < 20 || greenGray < 20 || blueGray < 10) {
            throw new IllegalStateException("GRAY primaries unexpected r="
                    + redGray + " g=" + greenGray + " b=" + blueGray);
        }
        // Luminance: green > red > blue typically for sRGB
        if (!(greenGray >= redGray && redGray >= blueGray)) {
            throw new IllegalStateException("GRAY luminance order unexpected g="
                    + greenGray + " r=" + redGray + " b=" + blueGray);
        }
        ok("ColorConvertOp sRGB→GRAY white=" + white + " black=" + black
                + " r/g/b=" + redGray + "/" + greenGray + "/" + blueGray);
    }

    /**
     * Phase B (FL): enumerate Android TTFs, create Font, canDisplay / line metrics.
     */
    private void checkFl() throws Exception {
        if (!FontManager.IS_FONTLIB) {
            throw new IllegalStateException("IS_FONTLIB is false; expected FLFontManager path");
        }
        ok("FL IS_FONTLIB=true");

        FontManager fm = FontManager.getInstance();
        if (!(fm instanceof FLFontManager)) {
            throw new IllegalStateException("FontManager is " + fm.getClass().getName()
                    + ", expected FLFontManager");
        }
        FLFontManager fl = (FLFontManager) fm;

        // Prefer system fonts; also accept app-local fallback dir if present.
        File appFonts = new File(getFilesDir(), "fonts");
        if (appFonts.isDirectory()) {
            fl.addFontDirectory(appFonts);
        }

        Font[] fonts = fl.getAllFonts();
        if (fonts == null || fonts.length == 0) {
            throw new IllegalStateException(
                    "No fonts registered from Android paths; check /system/fonts access");
        }
        ok("FL getAllFonts count=" + fonts.length
                + " first=" + fonts[0].getName() + " style=" + fonts[0].getStyle());

        String[] families = fl.getAllFamilies();
        if (families == null || families.length == 0) {
            throw new IllegalStateException("getAllFamilies returned empty");
        }
        ok("FL getAllFamilies count=" + families.length
                + " default=" + fl.getResolvedDefaultName());

        String family = fl.getResolvedDefaultName();
        Font font = new Font(family, Font.PLAIN, 24);
        ok("FL Font created name=" + font.getName() + " size=" + font.getSize());

        boolean latin = font.canDisplay('A');
        if (!latin) {
            throw new IllegalStateException("canDisplay('A') was false for " + family);
        }
        ok("FL canDisplay('A')=" + latin
                + " canDisplay('あ')=" + font.canDisplay('あ'));

        LineMetrics metrics = font.getLineMetrics("Ag", new FontRenderContext(null, true, true));
        float ascent = metrics.getAscent();
        float descent = metrics.getDescent();
        float height = metrics.getHeight();
        if (Float.isNaN(ascent) || Float.isNaN(descent) || Float.isNaN(height)
                || height <= 0f) {
            throw new IllegalStateException("invalid line metrics ascent=" + ascent
                    + " descent=" + descent + " height=" + height);
        }
        ok("FL getLineMetrics ascent=" + ascent + " descent=" + descent
                + " height=" + height);

        // Optional: embedFont / createFont from a known system TTF if present
        File[] candidates = new File[] {
                new File("/system/fonts/Roboto-Regular.ttf"),
                new File("/system/fonts/DroidSans.ttf"),
                new File("/system/fonts/NotoSans-Regular.ttf"),
                new File("/system/fonts/Roboto.ttf")
        };
        for (File ttf : candidates) {
            if (ttf.isFile() && ttf.canRead()) {
                Font embedded = Font.createFont(Font.TRUETYPE_FONT, ttf);
                ok("FL createFont/embedFont path=" + ttf.getName()
                        + " family=" + embedded.getName());
                break;
            }
        }
    }

    /**
     * Phase C1.1: Soft Graphics minimal fill on BufferedImageGraphics2D.
     * Must work before outline-fill drawString.
     */
    private void checkSoftGraphics() throws Exception {
        final int w = 64;
        final int h = 48;
        BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        if (g == null) {
            throw new IllegalStateException("BufferedImage.createGraphics returned null");
        }
        ok("G2D createGraphics class=" + g.getClass().getName());

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        int bg = bi.getRGB(0, 0);
        if ((bg & 0x00FFFFFF) != 0x00FFFFFF) {
            throw new IllegalStateException(
                    "fillRect white failed pixel=0x" + Integer.toHexString(bg));
        }
        ok("G2D fillRect white pixel0=0x" + Integer.toHexString(bg));

        g.setColor(Color.BLACK);
        g.fillRect(8, 8, 20, 16);
        int ink = bi.getRGB(10, 10);
        if ((ink & 0x00FFFFFF) != 0) {
            throw new IllegalStateException(
                    "fillRect black failed pixel=0x" + Integer.toHexString(ink));
        }
        int unchanged = bi.getRGB(40, 40);
        if ((unchanged & 0x00FFFFFF) != 0x00FFFFFF) {
            throw new IllegalStateException(
                    "fillRect leaked outside rect pixel=0x" + Integer.toHexString(unchanged));
        }
        ok("G2D setColor/fillRect black ink=0x" + Integer.toHexString(ink));

        g.setColor(Color.RED);
        g.fill(new Rectangle(30, 20, 12, 10));
        int red = bi.getRGB(35, 25);
        int redRgb = (red >> 16) & 0xFF;
        int green = (red >> 8) & 0xFF;
        int blue = red & 0xFF;
        if (redRgb < 200 || green > 80 || blue > 80) {
            throw new IllegalStateException(
                    "fill(Rectangle) red failed pixel=0x" + Integer.toHexString(red));
        }
        ok("G2D fill(Rectangle) red pixel=0x" + Integer.toHexString(red));

        // Optional: simple GeneralPath triangle
        g.setColor(Color.BLUE);
        GeneralPath path = new GeneralPath();
        path.moveTo(50, 5);
        path.lineTo(60, 20);
        path.lineTo(40, 20);
        path.closePath();
        g.fill(path);
        int bluePx = bi.getRGB(50, 12);
        int bR = (bluePx >> 16) & 0xFF;
        int bG = (bluePx >> 8) & 0xFF;
        int bB = bluePx & 0xFF;
        if (bB < 200 || bR > 80 || bG > 80) {
            throw new IllegalStateException(
                    "fill(GeneralPath) blue failed pixel=0x" + Integer.toHexString(bluePx));
        }
        ok("G2D fill(GeneralPath) blue pixel=0x" + Integer.toHexString(bluePx));

        g.dispose();
        ok("G2D soft graphics smoke passed");
    }

    /**
     * Phase C1.2: Glyph outline standalone (JNI getShape / FLPath).
     */
    private void checkGlyphOutline() throws Exception {
        FontManager fm = FontManager.getInstance();
        String family = (fm instanceof FLFontManager)
                ? ((FLFontManager) fm).getResolvedDefaultName()
                : FontManager.DEFAULT_NAME;
        Font font = new Font(family, Font.PLAIN, 48);
        FontRenderContext frc = new FontRenderContext(null, true, true);

        assertOutlineNonEmpty(font, frc, "A");
        assertOutlineNonEmpty(font, frc, "Hello");

        if (font.canDisplay('あ')) {
            assertOutlineNonEmpty(font, frc, "あ");
        } else {
            log.append("WARN: glyph outline skip \"あ\" (canDisplay=false for ")
                    .append(family).append(")\n");
            Log.w(TAG, "skip outline for あ; font=" + family);
        }
        ok("G2D glyph outline smoke passed family=" + family);
    }

    /**
     * Phase C2/C3: drawString on BufferedImage (outline fill via FLTextRenderer).
     * ASCII required; Japanese optional (WARN if font cannot display).
     * Returned image is shown in an ImageView for visual confirmation.
     */
    private BufferedImage checkDrawString() throws Exception {
        String family = resolvedFontFamily();
        // Prefer physical family (avoid logical "Dialog" map failures on Android).
        Font font = new Font(family, Font.PLAIN, 36);
        ok("G2D drawString font family=" + family + " size=" + font.getSize());

        final int w = 320;
        final int h = 160;
        BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        if (g == null) {
            throw new IllegalStateException("createGraphics returned null for drawString");
        }

        FontRenderContext frc = g.getFontRenderContext();
        if (frc == null) {
            throw new IllegalStateException("getFontRenderContext returned null");
        }
        ok("G2D getFontRenderContext aa=" + frc.isAntiAliased()
                + " fm=" + frc.usesFractionalMetrics());

        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        g.setColor(Color.BLACK);
        g.setFont(font);
        g.drawString("ImageIO", 20, 60);

        boolean drewJapanese = false;
        if (font.canDisplayUpTo("あいう") == -1) {
            g.drawString("あいう", 20, 120);
            drewJapanese = true;
        } else {
            log.append("WARN: drawString skip \"あいう\" (canDisplayUpTo=")
                    .append(font.canDisplayUpTo("あいう"))
                    .append(" for ").append(family).append(")\n");
            Log.w(TAG, "skip drawString あいう; font=" + family);
        }
        g.dispose();

        InkStats asciiInk = countDarkInk(bi, 0, 0, w, 90);
        final int minAsciiInk = 80;
        if (asciiInk.count < minAsciiInk) {
            throw new IllegalStateException(
                    "drawString ASCII ink too sparse: darkPixels=" + asciiInk.count
                            + " (need >= " + minAsciiInk + ") family=" + family);
        }
        ok("G2D drawString \"ImageIO\" darkPixels=" + asciiInk.count
                + " bbox=" + asciiInk.bboxString());

        if (drewJapanese) {
            InkStats jpInk = countDarkInk(bi, 0, 90, w, h);
            if (jpInk.count < 40) {
                log.append("WARN: drawString \"あいう\" ink sparse darkPixels=")
                        .append(jpInk.count).append('\n');
                Log.w(TAG, "あいう ink sparse: " + jpInk.count);
            } else {
                ok("G2D drawString \"あいう\" darkPixels=" + jpInk.count
                        + " bbox=" + jpInk.bboxString());
            }
        }

        ok("G2D drawString sample verification passed");
        return bi;
    }

    /**
     * Phase C4: extended soft-text coverage.
     * Panels: drawGlyphVector | AffineTransform | clip | AttributedCharacterIterator.
     * AA quality and JavaTextRenderer bitmap path are intentionally not exercised.
     */
    private BufferedImage checkDrawStringExtras() throws Exception {
        String family = resolvedFontFamily();
        Font font = new Font(family, Font.PLAIN, 28);

        final int panelW = 160;
        final int panelH = 100;
        final int w = panelW * 2;
        final int h = panelH * 2;
        BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);

        // --- C4.1 drawGlyphVector (top-left) ---
        g.setClip(0, 0, panelW, panelH);
        g.setTransform(new AffineTransform());
        g.setColor(Color.BLACK);
        g.setFont(font);
        GlyphVector gv = font.createGlyphVector(g.getFontRenderContext(), "GV");
        g.drawGlyphVector(gv, 16, 60);
        InkStats gvInk = countDarkInk(bi, 0, 0, panelW, panelH);
        if (gvInk.count < 40) {
            throw new IllegalStateException(
                    "drawGlyphVector ink too sparse: " + gvInk.count);
        }
        ok("G2D C4 drawGlyphVector darkPixels=" + gvInk.count
                + " bbox=" + gvInk.bboxString());

        // --- C4.2 scale + rotate (top-right) ---
        g.setClip(panelW, 0, panelW, panelH);
        g.setColor(Color.WHITE);
        g.fillRect(panelW, 0, panelW, panelH);
        g.setColor(Color.BLACK);
        g.setFont(font);
        AffineTransform xform = new AffineTransform();
        xform.translate(panelW + 40, 55);
        xform.rotate(Math.toRadians(-25));
        xform.scale(1.25, 1.25);
        g.setTransform(xform);
        g.drawString("XY", 0, 0);
        g.setTransform(new AffineTransform());
        InkStats xfInk = countDarkInk(bi, panelW, 0, w, panelH);
        if (xfInk.count < 30) {
            throw new IllegalStateException(
                    "transformed drawString ink too sparse: " + xfInk.count);
        }
        ok("G2D C4 AffineTransform drawString darkPixels=" + xfInk.count
                + " bbox=" + xfInk.bboxString());

        // --- C4.3 clip intersection (bottom-left) ---
        g.setClip(0, panelH, panelW, panelH);
        g.setColor(Color.WHITE);
        g.fillRect(0, panelH, panelW, panelH);
        // Clip to a narrow window; text is wider so ink must stay inside.
        final int clipX = 20;
        final int clipY = panelH + 25;
        final int clipW = 55;
        final int clipH = 45;
        g.setClip(clipX, clipY, clipW, clipH);
        g.setColor(Color.BLACK);
        g.setFont(font);
        g.setTransform(new AffineTransform());
        g.drawString("CLIPPED", 8, panelH + 55);
        g.setClip(0, panelH, panelW, panelH);

        InkStats inside = countDarkInk(bi, clipX, clipY, clipX + clipW, clipY + clipH);
        if (inside.count < 20) {
            throw new IllegalStateException(
                    "clipped drawString ink inside clip too sparse: " + inside.count);
        }
        // Outside the clip window (still in the bottom-left panel) must stay white.
        int leaked = countDarkInk(bi, 0, panelH, clipX, panelH + panelH).count
                + countDarkInk(bi, clipX + clipW, panelH, panelW, panelH + panelH).count
                + countDarkInk(bi, clipX, panelH, clipX + clipW, clipY).count
                + countDarkInk(bi, clipX, clipY + clipH, clipX + clipW, panelH + panelH).count;
        if (leaked > 0) {
            throw new IllegalStateException(
                    "clipped drawString leaked outside clip pixels=" + leaked);
        }
        ok("G2D C4 clip drawString inside=" + inside.count
                + " leaked=0 bbox=" + inside.bboxString());

        // --- C4.4 AttributedCharacterIterator (bottom-right) ---
        g.setClip(panelW, panelH, panelW, panelH);
        g.setColor(Color.WHITE);
        g.fillRect(panelW, panelH, panelW, panelH);
        g.setColor(Color.BLACK);
        g.setFont(font);
        g.setTransform(new AffineTransform());
        AttributedString attr = new AttributedString("Attr");
        g.drawString(attr.getIterator(), panelW + 16, panelH + 60);
        InkStats attrInk = countDarkInk(bi, panelW, panelH, w, h);
        if (attrInk.count < 40) {
            throw new IllegalStateException(
                    "AttributedCharacterIterator drawString ink too sparse: "
                            + attrInk.count);
        }
        ok("G2D C4 AttributedCharacterIterator darkPixels=" + attrInk.count
                + " bbox=" + attrInk.bboxString());

        g.dispose();
        ok("G2D C4 extras passed (text AA modes covered separately)");
        return bi;
    }

    /**
     * Compare {@link TextRenderMode} panels: NONE (binary), SSAA_4X, ANDROID_CANVAS.
     * AA modes must produce mid-tone edge pixels; NONE should stay mostly binary.
     */
    private BufferedImage checkTextRenderModes() throws Exception {
        String family = resolvedFontFamily();
        Font font = new Font(family, Font.PLAIN, 36);
        final int panelW = 320;
        final int panelH = 80;
        TextRenderMode[] modes = {
                TextRenderMode.NONE,
                TextRenderMode.SSAA_4X,
                TextRenderMode.ANDROID_CANVAS
        };
        BufferedImage bi = new BufferedImage(panelW, panelH * modes.length,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        try {
            for (int i = 0; i < modes.length; i++) {
                TextRenderMode.setDefault(modes[i]);
                int y0 = i * panelH;
                g.setClip(0, y0, panelW, panelH);
                g.setColor(Color.WHITE);
                g.fillRect(0, y0, panelW, panelH);
                g.setColor(Color.BLACK);
                g.setFont(font);
                g.drawString("ImageIO " + modes[i].name(), 12, y0 + 52);

                InkStats dark = countDarkInk(bi, 0, y0, panelW, y0 + panelH);
                int mid = countMidToneInk(bi, 0, y0, panelW, y0 + panelH);
                if (dark.count + mid < 40) {
                    throw new IllegalStateException(
                            "TextRenderMode " + modes[i] + " ink too sparse dark="
                                    + dark.count + " mid=" + mid);
                }
                if (modes[i] == TextRenderMode.NONE) {
                    if (mid > dark.count / 2) {
                        throw new IllegalStateException(
                                "NONE expected mostly binary ink; mid=" + mid
                                        + " dark=" + dark.count);
                    }
                    ok("TextRenderMode NONE dark=" + dark.count + " mid=" + mid);
                } else {
                    if (mid < 8) {
                        throw new IllegalStateException(
                                "TextRenderMode " + modes[i]
                                        + " expected AA mid-tones; mid=" + mid
                                        + " dark=" + dark.count);
                    }
                    ok("TextRenderMode " + modes[i] + " dark=" + dark.count
                            + " mid=" + mid + " (AA)");
                }
            }
        } finally {
            g.dispose();
            TextRenderMode.setDefault(TextRenderMode.ANDROID_CANVAS);
        }
        return bi;
    }

    /** Pixels that are neither near-black nor near-white (AA fringe). */
    private int countMidToneInk(BufferedImage bi, int x0, int y0, int x1, int y1) {
        int count = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int rgb = bi.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int gr = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                int max = Math.max(r, Math.max(gr, b));
                int min = Math.min(r, Math.min(gr, b));
                // Grayish and between dark and white thresholds
                if (max - min <= 24 && min >= 0x30 && max <= 0xD0) {
                    count++;
                }
            }
        }
        return count;
    }

    private String resolvedFontFamily() {
        FontManager fm = FontManager.getInstance();
        if (fm instanceof FLFontManager) {
            return ((FLFontManager) fm).getResolvedDefaultName();
        }
        return FontManager.DEFAULT_NAME;
    }

    private static final class InkStats {
        final int count;
        final int minX;
        final int minY;
        final int maxX;
        final int maxY;

        InkStats(int count, int minX, int minY, int maxX, int maxY) {
            this.count = count;
            this.minX = minX;
            this.minY = minY;
            this.maxX = maxX;
            this.maxY = maxY;
        }

        String bboxString() {
            if (count == 0) {
                return "empty";
            }
            return "[" + minX + "," + minY + "-" + maxX + "," + maxY + "]";
        }
    }

    /** Count near-black pixels in [x0,x1) × [y0,y1). */
    private InkStats countDarkInk(BufferedImage bi, int x0, int y0, int x1, int y1) {
        final int darkThreshold = 0x40;
        int darkCount = 0;
        int minX = bi.getWidth();
        int minY = bi.getHeight();
        int maxX = -1;
        int maxY = -1;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int rgb = bi.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int gr = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                if (r < darkThreshold && gr < darkThreshold && b < darkThreshold) {
                    darkCount++;
                    if (x < minX) {
                        minX = x;
                    }
                    if (y < minY) {
                        minY = y;
                    }
                    if (x > maxX) {
                        maxX = x;
                    }
                    if (y > maxY) {
                        maxY = y;
                    }
                }
            }
        }
        return new InkStats(darkCount, minX, minY, maxX, maxY);
    }

    private void assertOutlineNonEmpty(Font font, FontRenderContext frc, String text)
            throws Exception {
        GlyphVector gv = font.createGlyphVector(frc, text);
        Shape outline = gv.getOutline(0, 0);
        if (outline == null) {
            throw new IllegalStateException("getOutline null for \"" + text + "\"");
        }
        Rectangle bounds = outline.getBounds();
        if (bounds.width <= 0 || bounds.height <= 0) {
            throw new IllegalStateException(
                    "empty outline for \"" + text + "\" bounds=" + bounds);
        }
        ok("FL getOutline \"" + text + "\" bounds="
                + bounds.width + "x" + bounds.height
                + " @(" + bounds.x + "," + bounds.y + ")");
    }

    private BufferedImage readAsset(String name) throws Exception {
        try (InputStream in = getAssets().open(name)) {
            BufferedImage image = ImageIO.read(in);
            if (image == null) {
                throw new IllegalStateException("ImageIO.read returned null for " + name);
            }
            return image;
        }
    }

    private BufferedImage roundTrip(BufferedImage src, String format) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        if (!ImageIO.write(src, format, bos)) {
            throw new IllegalStateException("ImageIO.write failed for " + format);
        }
        byte[] bytes = bos.toByteArray();
        if (bytes.length == 0) {
            throw new IllegalStateException("Empty encoded " + format);
        }
        BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(bytes));
        if (decoded == null) {
            throw new IllegalStateException("Roundtrip decode null for " + format);
        }
        return decoded;
    }

    private void ok(String msg) {
        log.append("OK: ").append(msg).append('\n');
        Log.i(TAG, msg);
    }
}
