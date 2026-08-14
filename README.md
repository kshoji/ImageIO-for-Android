# ImageIO-for-Android

Apache Harmony ImageIO / soft AWT port for Android.

This software is based in part on the work of the Independent JPEG Group
(via [libjpeg-turbo](https://github.com/libjpeg-turbo/libjpeg-turbo)).

## Status

Core path is buildable on modern Android (Gradle + CMake, `minSdk 21`):

- Native: `gl` (X11-free), `jpegdecoder`, `jpegencoder`, `pngencoder`, `lcmm`, `FL` (16 KB ELF-aligned)
- JPEG codec: **libjpeg-turbo 3.0.4** (static `jpeg-static`, libjpeg API)
- PNG codec: **libpng 1.6.58** + **zlib 1.3.2** (compiled into `gl` / `pngencoder`)
- CMM: **Little CMS 2.19.1** (compiled into `lcmm`)
- Java packages renamed:
  - `javax.imageio.*` → `jp.kshoji.javax.imageio.*`
  - `java.awt.*` → `jp.kshoji.java.awt.*`
- Sample app (`:sample`) verifies:
  - `System.loadLibrary` for all listed `.so` files
  - PNG / GIF / JPEG read → `BufferedImage`
  - PNG and JPEG write/read roundtrip via `ImageIO`
  - `BufferedImage` → Android `Bitmap` display
  - **lcmm**: Little CMS built-in ICC profiles (sRGB / GRAY / CIEXYZ / LINEAR_RGB) open/close, tag read, sRGB identity transform; `CS_PYCC` is not provided
  - **ColorConvertOp**: sRGB→sRGB identity and sRGB→GRAY via `lcmm`
  - **FL**: `/system/fonts` enumeration, default `Font` (Roboto / fallback), `canDisplay` / line metrics
  - Soft `fillRect` / `fill(Shape)` on `BufferedImageGraphics2D`; glyph `getOutline` non-empty
  - `drawString` on `BufferedImage` via `FLTextRenderer` (`TextRenderMode`: default Android Canvas AA; also NONE / 4× SSAA)
  - `drawGlyphVector`, transformed `drawString`, clip intersection, `AttributedCharacterIterator`

## Requirements

- JDK 17+ (Android Studio 2026 bundled JBR 25 is supported)
- Android SDK with Platform 35, Build-Tools, CMake 3.22.1+, NDK 27+
- Gradle 9.5+ (wrapper uses 9.6.1) / Android Gradle Plugin 9.3.1

This repo’s `local.properties` may point at a project-local SDK under `.tools/` (gitignored). Override `sdk.dir` for your machine.

## Maven

Prebuilt AARs (with JNI `.so` for `armeabi-v7a` / `arm64-v8a` / `x86_64`) are published into this repository at `library/repository`.

### Consume

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://raw.githubusercontent.com/kshoji/ImageIO-for-Android/develop/library/repository")
        }
    }
}
```

```kotlin
// module build.gradle.kts
dependencies {
    implementation("jp.kshoji:imageio:0.1.0")
}
```

Groovy equivalent: `implementation 'jp.kshoji:imageio:0.1.0'`.

Point the Maven URL at the branch or tag that contains the published artifacts (default branch is `develop`).

### Publish (maintainers)

Bump `VERSION_NAME` in `gradle.properties`, then:

```bash
./gradlew :imageio:publishReleasePublicationToMavenRepository
```

Commit the updated files under `library/repository/`.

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

- `JavaTextRenderer` bitmap blit remains deferred (outline / Canvas path is the main line)
- Canvas text mode may differ slightly from FL outline metrics; use `TextRenderMode.NONE` for binary AWT-like fill
- On LP64, FL `uflong` is fixed to 32-bit so TTF `name` tables parse correctly
- No X11 / windowing AWT surface
- `:sample` release builds with R8 minify; library ships `consumer-rules.pro` for JNI/SPI keeps

## Legacy

Old Ant metadata (`ImageIO/project.properties`) may remain for reference. Prefer Gradle + `jni/CMakeLists.txt`.
`jni/Android.mk` is an obsolete stub that errors if invoked; native codecs live under `jni/third_party/` (libjpeg-turbo, libpng, zlib, Little CMS 2).

## License

Licensed under the Apache License, Version 2.0. See [`LICENSE`](LICENSE).

Third-party attributions (libjpeg-turbo, libpng, zlib, Little CMS) are in [`NOTICE`](NOTICE).
