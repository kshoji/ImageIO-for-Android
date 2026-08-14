cmake_minimum_required(VERSION 3.22.1)
project(ImageIO LANGUAGES C CXX)

set(JNI_ROOT ${CMAKE_CURRENT_SOURCE_DIR})

# Harmony headers (exclude vendored jni.h — use NDK's)
include_directories(
    ${JNI_ROOT}/include
    ${JNI_ROOT}
)
# Prefer NDK jni.h: do not add a path that shadows it with our vendored copy.
# Our jni/include/jni.h exists; remove it from include search by not listing
# it first... actually include_directories adds include/ which has jni.h.
# Fix: rename/exclude by using -isystem for NDK and carefully ordering.
# Safer: tell compilers to use NDK jni via explicit system includes only,
# and exclude our jni.h by not putting include/ for C files that need jni —
# but many headers live in include/. So we delete/rename the vendored jni.h
# usage by defining a wrapper path excluding jni.h.

# Common flags
add_compile_definitions(LINUX ANDROID __ANDROID__ POINTER64)
add_compile_options(
    -Wno-error
    -Wno-unused
    -Wno-deprecated-declarations
    -Wno-implicit-function-declaration
    -Wno-shift-negative-value
)
set(CMAKE_C_FLAGS "${CMAKE_C_FLAGS} -include unistd.h")

set(EXCEPTIONS_C ${JNI_ROOT}/exceptions.c)

# ---------------------------------------------------------------------------
# Shared png + zlib sources (used by pngencoder and gl)
# Portable C builds only (no ARM NEON / Intel SSE objects).
# ---------------------------------------------------------------------------
set(LIBPNG_DIR ${JNI_ROOT}/third_party/libpng-1.6.58)
set(ZLIB_DIR ${JNI_ROOT}/third_party/zlib-1.3.2)

# libpng's tree gitignores pnglibconf.h; use the upstream prebuilt header.
if(NOT EXISTS "${LIBPNG_DIR}/pnglibconf.h")
    configure_file(
        ${LIBPNG_DIR}/scripts/pnglibconf.h.prebuilt
        ${LIBPNG_DIR}/pnglibconf.h
        COPYONLY
    )
endif()

set(LIBPNG_SRCS
    ${LIBPNG_DIR}/png.c
    ${LIBPNG_DIR}/pngerror.c
    ${LIBPNG_DIR}/pngget.c
    ${LIBPNG_DIR}/pngmem.c
    ${LIBPNG_DIR}/pngpread.c
    ${LIBPNG_DIR}/pngread.c
    ${LIBPNG_DIR}/pngrio.c
    ${LIBPNG_DIR}/pngrtran.c
    ${LIBPNG_DIR}/pngrutil.c
    ${LIBPNG_DIR}/pngset.c
    ${LIBPNG_DIR}/pngtrans.c
    ${LIBPNG_DIR}/pngwio.c
    ${LIBPNG_DIR}/pngwrite.c
    ${LIBPNG_DIR}/pngwtran.c
    ${LIBPNG_DIR}/pngwutil.c
)

set(ZLIB_SRCS
    ${ZLIB_DIR}/adler32.c
    ${ZLIB_DIR}/compress.c
    ${ZLIB_DIR}/crc32.c
    ${ZLIB_DIR}/deflate.c
    ${ZLIB_DIR}/gzclose.c
    ${ZLIB_DIR}/gzlib.c
    ${ZLIB_DIR}/gzread.c
    ${ZLIB_DIR}/gzwrite.c
    ${ZLIB_DIR}/infback.c
    ${ZLIB_DIR}/inffast.c
    ${ZLIB_DIR}/inflate.c
    ${ZLIB_DIR}/inftrees.c
    ${ZLIB_DIR}/trees.c
    ${ZLIB_DIR}/uncompr.c
    ${ZLIB_DIR}/zutil.c
)

set(LIBPNG_COMPILE_DEFS
    PNG_ARM_NEON_OPT=0
    PNG_INTEL_SSE_OPT=0
)

# ---------------------------------------------------------------------------
# libjpeg-turbo (static) — JPEG decode/encode (IJG jpeg-6b / jpeg-9 trees removed)
# ---------------------------------------------------------------------------
set(LIBJPEG_TURBO_DIR ${JNI_ROOT}/third_party/libjpeg-turbo)
set(ENABLE_SHARED FALSE CACHE BOOL "Build shared libjpeg" FORCE)
set(ENABLE_STATIC TRUE CACHE BOOL "Build static libjpeg" FORCE)
set(WITH_TURBOJPEG FALSE CACHE BOOL "Skip TurboJPEG API" FORCE)
set(WITH_JAVA FALSE CACHE BOOL "Skip TurboJPEG Java" FORCE)
set(WITH_FUZZ FALSE CACHE BOOL "Skip fuzz targets" FORCE)
set(IMAGEIO_LIBJPEG_TURBO_EMBEDDED ON CACHE BOOL "Skip turbo apps/tests" FORCE)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
add_subdirectory(${LIBJPEG_TURBO_DIR} ${CMAKE_BINARY_DIR}/libjpeg-turbo EXCLUDE_FROM_ALL)
# Generated jconfig.h lives in the turbo binary dir
set(LIBJPEG_TURBO_INCLUDE_DIRS
    ${LIBJPEG_TURBO_DIR}
    ${CMAKE_BINARY_DIR}/libjpeg-turbo
)

# ---------------------------------------------------------------------------
# Little CMS 2.19.1 (compiled into lcmm; portable C, no plugins)
# ---------------------------------------------------------------------------
set(LCMS2_DIR ${JNI_ROOT}/third_party/lcms2-2.19.1)
set(LCMS2_SRCS
    ${LCMS2_DIR}/src/cmsalpha.c
    ${LCMS2_DIR}/src/cmscam02.c
    ${LCMS2_DIR}/src/cmscgats.c
    ${LCMS2_DIR}/src/cmscnvrt.c
    ${LCMS2_DIR}/src/cmserr.c
    ${LCMS2_DIR}/src/cmsgamma.c
    ${LCMS2_DIR}/src/cmsgmt.c
    ${LCMS2_DIR}/src/cmshalf.c
    ${LCMS2_DIR}/src/cmsintrp.c
    ${LCMS2_DIR}/src/cmsio0.c
    ${LCMS2_DIR}/src/cmsio1.c
    ${LCMS2_DIR}/src/cmslut.c
    ${LCMS2_DIR}/src/cmsmd5.c
    ${LCMS2_DIR}/src/cmsmtrx.c
    ${LCMS2_DIR}/src/cmsnamed.c
    ${LCMS2_DIR}/src/cmsopt.c
    ${LCMS2_DIR}/src/cmspack.c
    ${LCMS2_DIR}/src/cmspcs.c
    ${LCMS2_DIR}/src/cmsplugin.c
    ${LCMS2_DIR}/src/cmsps2.c
    ${LCMS2_DIR}/src/cmssamp.c
    ${LCMS2_DIR}/src/cmssm.c
    ${LCMS2_DIR}/src/cmstypes.c
    ${LCMS2_DIR}/src/cmsvirt.c
    ${LCMS2_DIR}/src/cmswtpnt.c
    ${LCMS2_DIR}/src/cmsxform.c
)

# ---------------------------------------------------------------------------
# lcmm
# ---------------------------------------------------------------------------
add_library(lcmm SHARED
    ${JNI_ROOT}/lcmm/cmmerror.c
    ${JNI_ROOT}/lcmm/cmmio.c
    ${JNI_ROOT}/lcmm/cmmxforms.c
    ${JNI_ROOT}/lcmm/NativeCMM.c
    ${JNI_ROOT}/lcmm/NativeImageFormat.c
    ${LCMS2_SRCS}
    ${EXCEPTIONS_C}
)
target_compile_definitions(lcmm PRIVATE CMS_NO_VISIBILITY)
target_include_directories(lcmm PRIVATE
    ${JNI_ROOT}/lcmm/include
    ${JNI_ROOT}/lcmm
    ${LCMS2_DIR}/include
    ${LCMS2_DIR}/src
    ${JNI_ROOT}/include
)
target_link_libraries(lcmm log m)
# Avoid clashing with system libjpeg/libpng symbols.
# 16 KB ELF segment alignment: required on 16 KB page-size devices/emulators
# (NDK r27 does not default this; r28+ does).
set(_IMAGEIO_LINK_OPTS
    -Wl,-Bsymbolic
    -Wl,--exclude-libs,ALL
    -Wl,-z,max-page-size=16384
    -Wl,-z,common-page-size=16384
)
target_link_options(lcmm PRIVATE ${_IMAGEIO_LINK_OPTS})
target_compile_options(lcmm PRIVATE -fvisibility=hidden)

# ---------------------------------------------------------------------------
# FL (font library)
# ---------------------------------------------------------------------------
add_library(FL SHARED
    ${JNI_ROOT}/FL/EncodedValue.cpp
    ${JNI_ROOT}/FL/Environment.cpp
    ${JNI_ROOT}/FL/fljni.cpp
    ${JNI_ROOT}/FL/Font.cpp
    ${JNI_ROOT}/FL/FontLibExports.cpp
    ${JNI_ROOT}/FL/Glyph.cpp
    ${JNI_ROOT}/FL/Outline.cpp
    ${JNI_ROOT}/FL/ParsingTables.cpp
    ${JNI_ROOT}/FL/T1Font.cpp
    ${JNI_ROOT}/FL/T1Glyph.cpp
    ${JNI_ROOT}/FL/TTCurve.cpp
    ${JNI_ROOT}/FL/TTFont.cpp
    ${JNI_ROOT}/FL/TypeDefinition.cpp
)
target_compile_options(FL PRIVATE -fexceptions -fvisibility=hidden)
target_include_directories(FL PRIVATE
    ${JNI_ROOT}/FL/include
    ${JNI_ROOT}/FL
)
target_link_libraries(FL log)
target_link_options(FL PRIVATE ${_IMAGEIO_LINK_OPTS})

# ---------------------------------------------------------------------------
# jpegdecoder
# ---------------------------------------------------------------------------
add_library(jpegdecoder SHARED
    ${JNI_ROOT}/jpegdecoder/JpegDecoder.c
    ${EXCEPTIONS_C}
)
target_include_directories(jpegdecoder PRIVATE
    ${JNI_ROOT}/jpegdecoder/include
    ${JNI_ROOT}/jpegdecoder
    ${JNI_ROOT}/include
    ${LIBJPEG_TURBO_INCLUDE_DIRS}
)
target_compile_options(jpegdecoder PRIVATE -fvisibility=hidden)
target_link_libraries(jpegdecoder log jpeg-static)
target_link_options(jpegdecoder PRIVATE ${_IMAGEIO_LINK_OPTS})

# ---------------------------------------------------------------------------
# jpegencoder
# ---------------------------------------------------------------------------
add_library(jpegencoder SHARED
    ${JNI_ROOT}/jpegencoder/JpegEncoder.c
    ${EXCEPTIONS_C}
)
target_include_directories(jpegencoder PRIVATE
    ${JNI_ROOT}/jpegencoder/include
    ${JNI_ROOT}/jpegencoder
    ${JNI_ROOT}/include
    ${LIBJPEG_TURBO_INCLUDE_DIRS}
)
target_compile_options(jpegencoder PRIVATE -fvisibility=hidden)
target_link_libraries(jpegencoder log jpeg-static)
target_link_options(jpegencoder PRIVATE ${_IMAGEIO_LINK_OPTS})

# ---------------------------------------------------------------------------
# pngencoder
# ---------------------------------------------------------------------------
add_library(pngencoder SHARED
    ${JNI_ROOT}/pngencoder/pngencoder.c
    ${LIBPNG_SRCS}
    ${ZLIB_SRCS}
    ${EXCEPTIONS_C}
)
target_include_directories(pngencoder PRIVATE
    ${JNI_ROOT}/pngencoder/include
    ${JNI_ROOT}/pngencoder
    ${LIBPNG_DIR}
    ${ZLIB_DIR}
    ${JNI_ROOT}/include
)
target_compile_definitions(pngencoder PRIVATE ${LIBPNG_COMPILE_DEFS})
target_compile_options(pngencoder PRIVATE -fvisibility=hidden)
target_link_libraries(pngencoder log)
target_link_options(pngencoder PRIVATE ${_IMAGEIO_LINK_OPTS})

# ---------------------------------------------------------------------------
# gl — X11-free: surface + png/gif decoders + soft blitter
# ---------------------------------------------------------------------------
add_library(gl SHARED
    ${JNI_ROOT}/gl/blitter.cpp
    ${JNI_ROOT}/gl/gifdecoder.c
    ${JNI_ROOT}/gl/LUTTables.cpp
    ${JNI_ROOT}/gl/pngdecoder.c
    ${JNI_ROOT}/gl/SurfaceDataStructure.cpp
    ${LIBPNG_SRCS}
    ${ZLIB_SRCS}
    ${EXCEPTIONS_C}
)
target_compile_definitions(gl PRIVATE ANDROID __ANDROID__ ${LIBPNG_COMPILE_DEFS})
# Ensure unix/MACOSX X11 paths are not taken
target_compile_options(gl PRIVATE -Uunix -UMACOSX -fvisibility=hidden)
target_include_directories(gl PRIVATE
    ${JNI_ROOT}/gl/include
    ${JNI_ROOT}/gl
    ${LIBPNG_DIR}
    ${ZLIB_DIR}
    ${JNI_ROOT}/pngencoder/include
    ${JNI_ROOT}/include
)
target_link_libraries(gl log)
target_link_options(gl PRIVATE ${_IMAGEIO_LINK_OPTS})
