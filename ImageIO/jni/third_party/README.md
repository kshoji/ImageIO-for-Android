# Third-party native dependencies

## libjpeg-turbo 3.0.4

Vendored from https://github.com/libjpeg-turbo/libjpeg-turbo/releases/download/3.0.4/libjpeg-turbo-3.0.4.tar.gz

Used as a **static** `jpeg-static` library by `jpegdecoder` and `jpegencoder` (libjpeg API only; TurboJPEG API is not linked).

License: IJG + Modified BSD + zlib (see `libjpeg-turbo/LICENSE.md` and `libjpeg-turbo/README.ijg`).

### Downstream CMake patches

libjpeg-turbo does not officially support `add_subdirectory()`. This tree applies small
downstream modifications under `IMAGEIO_LIBJPEG_TURBO_EMBEDDED`:

1. Allow subdirectory inclusion (status message instead of `FATAL_ERROR`)
2. Skip apps / tests / install rules so AGP only builds `jpeg-static` (+ SIMD)

Rebuild with Gradle `:imageio:assembleDebug`; CMake targets are limited to the ImageIO
JNI shared libraries in `ImageIO/build.gradle.kts`.

## libpng 1.6.58

Vendored from https://download.sourceforge.net/libpng/libpng-1.6.58.tar.gz

Compiled as **portable C sources** into `gl` and `pngencoder` (not a separate shared library).
ARM NEON / Intel SSE are disabled via `PNG_ARM_NEON_OPT=0` / `PNG_INTEL_SSE_OPT=0`.

`pnglibconf.h` is the prebuilt config from `scripts/pnglibconf.h.prebuilt`.

License: libpng license (see `libpng-1.6.58/LICENSE`).

## zlib 1.3.2

Vendored from https://github.com/madler/zlib/releases/download/v1.3.2/zlib-1.3.2.tar.gz

Compiled into `gl` and `pngencoder` alongside libpng.

License: zlib license (see `zlib-1.3.2/LICENSE`).
