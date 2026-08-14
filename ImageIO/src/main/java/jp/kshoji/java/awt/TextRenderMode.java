/*
 * Copyright (C) 2026 ImageIO-for-Android contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package jp.kshoji.java.awt;

import org.apache.harmony.awt.Utils;

/**
 * Soft Graphics2D text drawing strategy on Android.
 * <p>
 * Default is {@link #ANDROID_CANVAS} (Skia AA). Override globally via
 * {@link #setDefault(TextRenderMode)} or system property
 * {@value #PROPERTY} ({@code none}, {@code ssaa4x}, {@code android_canvas}).
 * </p>
 */
public enum TextRenderMode {
    /** Outline fill via {@code JavaShapeRasterizer} (binary ink, AWT-faithful). */
    NONE,
    /**
     * Text-only 4× supersampling of glyph outlines into a bbox-limited buffer,
     * then box-filter down. Keeps FL outlines; higher peak memory than
     * {@link #ANDROID_CANVAS}.
     */
    SSAA_4X,
    /**
     * Android {@code Canvas}/{@code Paint} with anti-alias. Best look and lowest
     * memory on device; glyph metrics may differ from FL outlines.
     */
    ANDROID_CANVAS;

    public static final String PROPERTY = "jp.kshoji.java.awt.textRenderMode";

    private static volatile TextRenderMode defaultMode = resolveInitial();

    private static TextRenderMode resolveInitial() {
        String raw = Utils.getSystemProperty(PROPERTY);
        TextRenderMode parsed = parse(raw);
        return parsed != null ? parsed : ANDROID_CANVAS;
    }

    /**
     * @return parsed mode, or {@code null} if {@code raw} is null/blank/unknown
     */
    public static TextRenderMode parse(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        if (s.length() == 0) {
            return null;
        }
        if ("none".equalsIgnoreCase(s) || "off".equalsIgnoreCase(s)) {
            return NONE;
        }
        if ("ssaa4x".equalsIgnoreCase(s) || "ssaa".equalsIgnoreCase(s)
                || "a".equalsIgnoreCase(s)) {
            return SSAA_4X;
        }
        if ("android_canvas".equalsIgnoreCase(s) || "android".equalsIgnoreCase(s)
                || "canvas".equalsIgnoreCase(s) || "c".equalsIgnoreCase(s)) {
            return ANDROID_CANVAS;
        }
        try {
            return valueOf(s.toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static TextRenderMode getDefault() {
        return defaultMode;
    }

    public static void setDefault(TextRenderMode mode) {
        if (mode == null) {
            throw new NullPointerException("mode");
        }
        defaultMode = mode;
    }
}
