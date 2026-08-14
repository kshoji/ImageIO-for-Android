# Obsolete ndk-build makefile kept only as a historical pointer.
# The supported native build is Gradle + CMakeLists.txt in this directory.
#
# Removed / relocated since the Ant / ndk-build era:
#   - gl/JPEGDecoder/jpeg-6b and jni/jpeg  → third_party/libjpeg-turbo
#   - pngencoder/libpng-1.5.14 / zlib-1.2.7 → third_party/libpng-1.6.58 + zlib-1.3.2
#   - libX11 / gl X11 sources / _legacy_platform → deferred (not built)
#   - jni/lcms (Little CMS 1.19) → third_party/lcms2-2.19.1
#
# Do not use this file for builds.

LOCAL_PATH := $(call my-dir)
$(error ImageIO native build uses CMakeLists.txt via Gradle; Android.mk is obsolete)
