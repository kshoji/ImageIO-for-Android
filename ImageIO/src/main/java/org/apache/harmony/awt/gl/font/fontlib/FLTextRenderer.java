/*
 *  Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  See the NOTICE file distributed with
 *  this work for additional information regarding copyright ownership.
 *  The ASF licenses this file to You under the Apache License, Version 2.0
 *  (the "License"); you may not use this file except in compliance with
 *  the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package org.apache.harmony.awt.gl.font.fontlib;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import jp.kshoji.java.awt.Color;
import jp.kshoji.java.awt.Font;
import jp.kshoji.java.awt.Graphics2D;
import jp.kshoji.java.awt.Rectangle;
import jp.kshoji.java.awt.Shape;
import jp.kshoji.java.awt.TextRenderMode;
import jp.kshoji.java.awt.font.GlyphVector;
import jp.kshoji.java.awt.geom.AffineTransform;
import jp.kshoji.java.awt.geom.Rectangle2D;
import jp.kshoji.java.awt.image.BufferedImage;

import org.apache.harmony.awt.gl.TextRenderer;
import org.apache.harmony.awt.gl.font.FontManager;
import org.apache.harmony.awt.gl.font.FontPeerImpl;
import org.apache.harmony.awt.gl.image.BufferedImageGraphics2D;

/**
 * Fontlib text renderer with selectable Android-oriented modes
 * ({@link TextRenderMode}): outline fill, text-only 4× SSAA, or Skia Canvas.
 */
public class FLTextRenderer extends TextRenderer {

    private static final FLTextRenderer inst = new FLTextRenderer();

    /** Cap hi-res SSAA pixels (~8 MiB ARGB) to avoid OOM on large strings. */
    private static final int SSAA_MAX_HIRES_PIXELS = 2 * 1024 * 1024;

    private static final int SSAA_SCALE = 4;
    private static final int BBOX_PAD = 2;

    public static FLTextRenderer getInstance() {
        return inst;
    }

    @Override
    public void drawString(Graphics2D g2d, String str, float x, float y) {
        if (str == null || str.length() == 0) {
            return;
        }
        TextRenderMode mode = TextRenderMode.getDefault();
        if (mode == TextRenderMode.ANDROID_CANVAS
                && drawStringAndroidCanvas(g2d, str, x, y)) {
            return;
        }
        if (mode == TextRenderMode.SSAA_4X
                && drawOutlineSsaa(g2d, str, null, x, y)) {
            return;
        }
        // NONE, or AA mode failed → faithful outline fill
        g2d.fill(g2d.getFont().createGlyphVector(g2d.getFontRenderContext(), str)
                .getOutline(x, y));
    }

    @Override
    public void drawGlyphVector(Graphics2D g2d, GlyphVector gv, float x, float y) {
        if (gv == null) {
            return;
        }
        TextRenderMode mode = TextRenderMode.getDefault();
        // Canvas path needs a String; fall back to outline/SSAA for GlyphVector.
        if (mode == TextRenderMode.SSAA_4X
                && drawOutlineSsaa(g2d, null, gv, x, y)) {
            return;
        }
        g2d.fill(gv.getOutline(x, y));
    }

    private boolean drawOutlineSsaa(Graphics2D g2d, String str, GlyphVector gv,
            float x, float y) {
        BufferedImage dest = bufferedImageOf(g2d);
        if (dest == null) {
            return false;
        }

        GlyphVector vector = gv;
        if (vector == null) {
            vector = g2d.getFont().createGlyphVector(g2d.getFontRenderContext(), str);
        }
        Shape outline = vector.getOutline(x, y);
        AffineTransform at = g2d.getTransform();
        Shape deviceShape = at.createTransformedShape(outline);
        Rectangle2D deviceBounds = deviceShape.getBounds2D();
        if (deviceBounds.getWidth() <= 0 || deviceBounds.getHeight() <= 0) {
            return false;
        }

        int bx = (int) Math.floor(deviceBounds.getX()) - BBOX_PAD;
        int by = (int) Math.floor(deviceBounds.getY()) - BBOX_PAD;
        int bw = (int) Math.ceil(deviceBounds.getWidth()) + 2 * BBOX_PAD;
        int bh = (int) Math.ceil(deviceBounds.getHeight()) + 2 * BBOX_PAD;

        // Intersect with destination + clip
        Rectangle destBounds = new Rectangle(0, 0, dest.getWidth(), dest.getHeight());
        Shape clip = g2d.getClip();
        if (clip != null) {
            Rectangle clipBounds = at.createTransformedShape(clip).getBounds();
            destBounds = destBounds.intersection(clipBounds);
        }
        Rectangle area = new Rectangle(bx, by, bw, bh).intersection(destBounds);
        if (area.width <= 0 || area.height <= 0) {
            return true; // fully clipped
        }

        long hires = (long) area.width * SSAA_SCALE * (long) area.height * SSAA_SCALE;
        if (hires <= 0 || hires > SSAA_MAX_HIRES_PIXELS) {
            return false;
        }

        int tw = area.width * SSAA_SCALE;
        int th = area.height * SSAA_SCALE;
        BufferedImage hi = new BufferedImage(tw, th, BufferedImage.TYPE_INT_ARGB);
        Graphics2D hg = hi.createGraphics();
        try {
            hg.setColor(new Color(0, 0, 0, 0));
            hg.fillRect(0, 0, tw, th);
            // Map user space → hi-res: scale then shift so area.(x,y) → (0,0)
            AffineTransform hiAt = new AffineTransform();
            hiAt.scale(SSAA_SCALE, SSAA_SCALE);
            hiAt.translate(-area.x, -area.y);
            hiAt.concatenate(at);
            hg.setTransform(hiAt);
            jp.kshoji.java.awt.Paint awtPaint = g2d.getPaint();
            if (awtPaint instanceof Color) {
                hg.setColor((Color) awtPaint);
            } else {
                hg.setPaint(awtPaint);
            }
            hg.fill(outline);
        } finally {
            hg.dispose();
        }

        Color ink = (g2d.getPaint() instanceof Color)
                ? (Color) g2d.getPaint()
                : g2d.getColor();
        int ir = ink.getRed();
        int ig = ink.getGreen();
        int ib = ink.getBlue();

        for (int dy = 0; dy < area.height; dy++) {
            for (int dx = 0; dx < area.width; dx++) {
                int sumA = 0;
                int sx0 = dx * SSAA_SCALE;
                int sy0 = dy * SSAA_SCALE;
                for (int sy = 0; sy < SSAA_SCALE; sy++) {
                    for (int sx = 0; sx < SSAA_SCALE; sx++) {
                        int p = hi.getRGB(sx0 + sx, sy0 + sy);
                        sumA += (p >>> 24) & 0xFF;
                    }
                }
                int coverage = (sumA + (SSAA_SCALE * SSAA_SCALE / 2))
                        / (SSAA_SCALE * SSAA_SCALE);
                if (coverage <= 0) {
                    continue;
                }
                int dxAbs = area.x + dx;
                int dyAbs = area.y + dy;
                int dst = dest.getRGB(dxAbs, dyAbs);
                int da = (dst >>> 24) & 0xFF;
                int dr = (dst >> 16) & 0xFF;
                int dg = (dst >> 8) & 0xFF;
                int db = dst & 0xFF;
                // SrcOver with coverage as source alpha (opaque ink color)
                int sa = coverage;
                int outA = sa + (da * (255 - sa) + 127) / 255;
                int outR = (ir * sa + dr * (255 - sa) + 127) / 255;
                int outG = (ig * sa + dg * (255 - sa) + 127) / 255;
                int outB = (ib * sa + db * (255 - sa) + 127) / 255;
                dest.setRGB(dxAbs, dyAbs,
                        (outA << 24) | (outR << 16) | (outG << 8) | outB);
            }
        }
        return true;
    }

    private boolean drawStringAndroidCanvas(Graphics2D g2d, String str,
            float x, float y) {
        BufferedImage dest = bufferedImageOf(g2d);
        if (dest == null) {
            return false;
        }

        Font font = g2d.getFont();
        Typeface typeface = resolveTypeface(font);
        if (typeface == null) {
            return false;
        }

        AffineTransform at = g2d.getTransform();
        // Estimate device baseline from user (x,y)
        double[] pt = new double[]{x, y};
        at.transform(pt, 0, pt, 0, 1);
        float baselineX = (float) pt[0];
        float baselineY = (float) pt[1];

        android.graphics.Paint paint = new android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG
                        | android.graphics.Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(typeface);
        paint.setTextSize(font.getSize2D() * (float) Math.hypot(at.getScaleX(), at.getShearY()));
        if (paint.getTextSize() < 1f) {
            paint.setTextSize(font.getSize2D());
        }
        Color ink = (g2d.getPaint() instanceof Color)
                ? (Color) g2d.getPaint()
                : g2d.getColor();
        paint.setColor(android.graphics.Color.argb(
                ink.getAlpha(), ink.getRed(), ink.getGreen(), ink.getBlue()));
        paint.setStyle(android.graphics.Paint.Style.FILL);

        android.graphics.Rect textBounds = new android.graphics.Rect();
        paint.getTextBounds(str, 0, str.length(), textBounds);
        float width = paint.measureText(str);
        int pad = 4;
        int bw = (int) Math.ceil(Math.max(width, textBounds.width())) + 2 * pad;
        int bh = (int) Math.ceil(textBounds.height()) + 2 * pad;
        if (bw <= 0 || bh <= 0) {
            return false;
        }

        // Origin of temp bitmap in device space: top-left so baseline maps inside
        int bx = (int) Math.floor(baselineX + textBounds.left) - pad;
        int by = (int) Math.floor(baselineY + textBounds.top) - pad;

        Rectangle destBounds = new Rectangle(0, 0, dest.getWidth(), dest.getHeight());
        Shape clip = g2d.getClip();
        if (clip != null) {
            destBounds = destBounds.intersection(
                    at.createTransformedShape(clip).getBounds());
        }
        Rectangle area = new Rectangle(bx, by, bw, bh).intersection(destBounds);
        if (area.width <= 0 || area.height <= 0) {
            return true;
        }

        Bitmap bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        try {
            bmp.eraseColor(android.graphics.Color.TRANSPARENT);
            Canvas canvas = new Canvas(bmp);
            float drawX = baselineX - bx;
            float drawY = baselineY - by;
            // Apply residual rotation/shear relative to translation
            double rot = Math.atan2(at.getShearY(), at.getScaleX());
            if (Math.abs(rot) > 1e-4) {
                canvas.save();
                canvas.rotate((float) Math.toDegrees(rot), drawX, drawY);
                canvas.drawText(str, drawX, drawY, paint);
                canvas.restore();
            } else {
                canvas.drawText(str, drawX, drawY, paint);
            }

            int[] pixels = new int[area.width * area.height];
            int srcX = area.x - bx;
            int srcY = area.y - by;
            bmp.getPixels(pixels, 0, area.width, srcX, srcY, area.width, area.height);
            for (int row = 0; row < area.height; row++) {
                for (int col = 0; col < area.width; col++) {
                    int src = pixels[row * area.width + col];
                    int sa = (src >>> 24) & 0xFF;
                    if (sa == 0) {
                        continue;
                    }
                    int dxAbs = area.x + col;
                    int dyAbs = area.y + row;
                    int sr = (src >> 16) & 0xFF;
                    int sg = (src >> 8) & 0xFF;
                    int sb = src & 0xFF;
                    if (sa == 255) {
                        dest.setRGB(dxAbs, dyAbs, src);
                        continue;
                    }
                    int dst = dest.getRGB(dxAbs, dyAbs);
                    int da = (dst >>> 24) & 0xFF;
                    int dr = (dst >> 16) & 0xFF;
                    int dg = (dst >> 8) & 0xFF;
                    int db = dst & 0xFF;
                    int outA = sa + (da * (255 - sa) + 127) / 255;
                    int outR = (sr * sa + dr * (255 - sa) + 127) / 255;
                    int outG = (sg * sa + dg * (255 - sa) + 127) / 255;
                    int outB = (sb * sa + db * (255 - sa) + 127) / 255;
                    dest.setRGB(dxAbs, dyAbs,
                            (outA << 24) | (outR << 16) | (outG << 8) | outB);
                }
            }
        } finally {
            bmp.recycle();
        }
        return true;
    }

    private static Typeface resolveTypeface(Font font) {
        String path = null;
        try {
            FontPeerImpl peer = (FontPeerImpl) font.getPeer();
            if (peer != null) {
                path = peer.getTempFontFileName();
            }
        } catch (RuntimeException ignored) {
        }
        if (path == null && FontManager.getInstance() instanceof FLFontManager) {
            path = ((FLFontManager) FontManager.getInstance())
                    .getFontFilePath(font.getFamily(), font.getStyle());
        }
        if (path != null) {
            try {
                Typeface tf = Typeface.createFromFile(path);
                if (tf != null) {
                    return tf;
                }
            } catch (RuntimeException ignored) {
            }
        }
        int style = Typeface.NORMAL;
        if (font.isBold() && font.isItalic()) {
            style = Typeface.BOLD_ITALIC;
        } else if (font.isBold()) {
            style = Typeface.BOLD;
        } else if (font.isItalic()) {
            style = Typeface.ITALIC;
        }
        Typeface tf = Typeface.create(font.getFamily(), style);
        return tf != null ? tf : Typeface.DEFAULT;
    }

    private static BufferedImage bufferedImageOf(Graphics2D g2d) {
        if (g2d instanceof BufferedImageGraphics2D) {
            return ((BufferedImageGraphics2D) g2d).getBufferedImage();
        }
        return null;
    }
}
