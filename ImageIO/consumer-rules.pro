# Consumer ProGuard / R8 rules for ImageIO-for-Android.
# Keep only names that JNI (FindClass / GetFieldID / GetMethodID) or
# Class.forName-based SPI discovery require. Native method symbols are
# also kept explicitly (AGP defaults usually cover this already).

-keepattributes InnerClasses,EnclosingMethod,Signature

-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# --- JNI FindClass targets ---

-keep class jp.kshoji.java.awt.Font {
    <init>(java.lang.String, int, int);
}

-keep class org.apache.harmony.awt.gl.font.fontlib.FLOutline {
    void setOutline(byte[], float[]);
}

-keep class jp.kshoji.java.awt.color.CMMException {
    <init>(...);
}

-keep class jp.kshoji.javax.imageio.IIOException {
    <init>(...);
}

# Binary names hard-coded in gifdecoder.h
-keep class org.apache.harmony.awt.gl.image.GifDecoder
-keep class org.apache.harmony.awt.gl.image.GifDecoder$*

# --- GetFieldID / GetMethodID targets ---

-keepclassmembers class org.apache.harmony.awt.gl.image.JpegDecoder {
    int imageWidth;
    int imageHeight;
    boolean progressive;
    int jpegColorSpace;
    int bytesConsumed;
    int currScanline;
    long hNativeDecoder;
}

-keepclassmembers class org.apache.harmony.awt.gl.image.PngDecoder {
    int imageWidth;
    int imageHeight;
    int colorType;
    int bitDepth;
    byte[] cmap;
    int updateFromScanline;
    int numScanlines;
    int[] intOut;
    byte[] byteOut;
    void returnHeader();
}

-keepclassmembers class org.apache.harmony.awt.gl.image.GifDecoder {
    boolean forceRGB;
    long hNativeDecoder;
    int bytesConsumed;
    void setComment(java.lang.String);
}

-keepclassmembers class org.apache.harmony.awt.gl.image.GifDecoder$GifDataStream {
    org.apache.harmony.awt.gl.image.GifDecoder$GifLogicalScreen logicalScreen;
    int loopCount;
    boolean completed;
}

-keepclassmembers class org.apache.harmony.awt.gl.image.GifDecoder$GifLogicalScreen {
    int logicalScreenWidth;
    int logicalScreenHeight;
    int backgroundColor;
    org.apache.harmony.awt.gl.image.GifDecoder$GifColorTable globalColorTable;
    boolean completed;
}

-keepclassmembers class org.apache.harmony.awt.gl.image.GifDecoder$GifColorTable {
    byte[] colors;
    int size;
    boolean completed;
}

-keepclassmembers class org.apache.harmony.awt.gl.image.GifDecoder$GifGraphicBlock {
    int imageLeft;
    int imageTop;
    int imageWidth;
    int imageHeight;
    int disposalMethod;
    int delayTime;
    int transparentColor;
    boolean interlace;
    byte[] imageData;
    int[] rgbImageData;
    int currY;
    boolean completed;
}

-keepclassmembers class org.apache.harmony.awt.gl.color.NativeImageFormat {
    int cmmFormat;
    int cols;
    int rows;
    int scanlineStride;
    java.lang.Object imageData;
    int dataOffset;
    int alphaOffset;
}

-keepclassmembers class org.apache.harmony.x.imageio.plugins.jpeg.JPEGImageWriter {
    void getScanLine(int);
}

# JPEG / PNG encoders call ImageOutputStream.write from native
-keepclassmembers class * implements jp.kshoji.javax.imageio.stream.ImageOutputStream {
    void write(byte[], int, int);
}

# Optional classpath SPI discovery (Class.forName + newInstance)
-keep class org.apache.harmony.x.imageio.plugins.** {
    <init>(...);
}
-keep class org.apache.harmony.x.imageio.spi.** {
    <init>(...);
}
