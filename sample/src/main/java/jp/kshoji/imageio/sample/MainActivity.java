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

import jp.kshoji.java.awt.Font;
import jp.kshoji.java.awt.color.CMMException;
import jp.kshoji.java.awt.color.ColorSpace;
import jp.kshoji.java.awt.color.ICC_Profile;
import jp.kshoji.java.awt.font.FontRenderContext;
import jp.kshoji.java.awt.font.LineMetrics;
import jp.kshoji.java.awt.image.BufferedImage;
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

        ImageView imageView = new ImageView(this);
        imageView.setAdjustViewBounds(true);
        root.addView(imageView);

        setContentView(scroll);

        try {
            runChecks(imageView);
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

    private void runChecks(ImageView imageView) throws Exception {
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

        checkLcmm();
        checkFl();

        // Show JPEG on screen via ARGB ints
        int w = jpeg.getWidth();
        int h = jpeg.getHeight();
        int[] pixels = new int[w * h];
        jpeg.getRGB(0, 0, w, h, pixels, 0, w);
        Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h);
        imageView.setImageBitmap(bitmap);
        ok("BufferedImage -> Bitmap displayed");
        ok("ALL CHECKS PASSED");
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
     * Phase A (lcmm): open bundled ICC profiles, read tags, run identity transform.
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

        // Identity sRGB → sRGB via multiprofile transform + cmmTranslateColors
        ICC_Transform xform = new ICC_Transform(new ICC_Profile[]{srgb, srgb});
        ColorConverter converter = new ColorConverter();
        // mid-gray RGB in 16-bit PCS scale used by ColorConverter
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
