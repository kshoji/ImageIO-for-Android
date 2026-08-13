# ImageIO-for-Android

Apache Harmony ImageIO / soft AWT port for Android.

This software is based in part on the work of the Independent JPEG Group
(via [libjpeg-turbo](https://github.com/libjpeg-turbo/libjpeg-turbo)).

## Status

Core path is buildable on modern Android (Gradle + CMake, `minSdk 21`):

- Native: `gl` (X11-free), `jpegdecoder`, `jpegencoder`, `pngencoder`, `lcmm`, `FL`
- JPEG codec: **libjpeg-turbo 3.0.4** (static `jpeg-static`, libjpeg API)
- Java packages renamed:
  - `javax.imageio.*` → `jp.kshoji.javax.imageio.*`
  - `java.awt.*` → `jp.kshoji.java.awt.*`
- Sample app (`:sample`) verifies:
  - `System.loadLibrary` for all listed `.so` files
  - PNG / GIF / JPEG read → `BufferedImage`
  - PNG and JPEG write/read roundtrip via `ImageIO`
  - `BufferedImage` → Android `Bitmap` display
  - **lcmm**: bundled ICC profiles open/close, tag read, sRGB identity transform
  - **FL**: `/system/fonts` enumeration, default `Font` (Roboto / fallback), `canDisplay` / line metrics
  - Soft `fillRect` / `fill(Shape)` on `BufferedImageGraphics2D`; glyph `getOutline` non-empty
  - `drawString` on `BufferedImage` (outline fill via `FLTextRenderer`) with ink check and ImageView display
  - `drawGlyphVector`, transformed `drawString`, clip intersection, `AttributedCharacterIterator`

See `NOTICE` for third-party license attributions.

## Requirements

- JDK 17+
- Android SDK with Platform 35, Build-Tools, CMake 3.22.1+, NDK 27+
- Gradle 8.9+ (or open in Android Studio)

This repo’s `local.properties` may point at a project-local SDK under `.tools/` (gitignored). Override `sdk.dir` for your machine.

## Build

```bash
# from repository root
./gradlew :imageio:assembleDebug :sample:assembleDebug
# or with a local Gradle install if the wrapper is not present:
gradle :imageio:assembleDebug :sample:assembleDebug
```

Install sample:

```bash
./gradlew :sample:installDebug
adb shell am start -n jp.kshoji.imageio.sample/.MainActivity
adb logcat -s ImageIOSample:I
```

## Modules

| Module | Role |
|--------|------|
| `:imageio` | Android library AAR + JNI (`ImageIO/`) |
| `:sample` | Minimal Activity that exercises ImageIO |

## API usage

```java
import jp.kshoji.javax.imageio.ImageIO;
import jp.kshoji.java.awt.image.BufferedImage;

BufferedImage img = ImageIO.read(inputStream);
ImageIO.write(img, "png", outputStream);
```

## Deferred / known limits

- `lcmm` functionally verified in `:sample` (profile open + identity transform). `ColorConvertOp` / full BufferedImage CMS path not yet covered
- High-quality text anti-aliasing and `JavaTextRenderer` bitmap blit remain deferred
- On LP64, FL `uflong` is fixed to 32-bit so TTF `name` tables parse correctly
- No X11 / windowing AWT surface
- Vendored libpng 1.5.14 / zlib not upgraded
- `:sample` release builds with R8 minify; library ships `consumer-rules.pro` for JNI/SPI keeps

## Legacy

Old Ant / `ndk-build` files remain under `ImageIO/` for reference (`project.properties`, `jni/Android.mk`). Prefer Gradle + `jni/CMakeLists.txt`.
The tree still contains unused jpeg-6b sources under `ImageIO/jni/gl/JPEGDecoder/jpeg-6b/`; the build links libjpeg-turbo instead.
