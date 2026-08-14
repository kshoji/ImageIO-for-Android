JPEG decode/encode uses libjpeg-turbo (libjpeg API), vendored at:

  ImageIO/jni/third_party/libjpeg-turbo/

Build via Gradle + ImageIO/jni/CMakeLists.txt (targets jpegdecoder / jpegencoder
link jpeg-static). The old IJG jpeg-6b / jpeg-9 trees under gl/JPEGDecoder and
jni/jpeg have been removed.
