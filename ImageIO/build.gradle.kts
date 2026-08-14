plugins {
    id("com.android.library")
}

android {
    namespace = "jp.kshoji.imageio"
    compileSdk = 35
    ndkVersion = "27.0.12077973"
    enableKotlin = false

    defaultConfig {
        minSdk = 21
        consumerProguardFiles("consumer-rules.pro")

        externalNativeBuild {
            cmake {
                cppFlags += listOf("-fexceptions", "-frtti")
                arguments += listOf(
                    "-DANDROID_STL=c++_shared",
                    "-DANDROID_PLATFORM=android-21",
                    "-DIMAGEIO_LIBJPEG_TURBO_EMBEDDED=ON",
                    "-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON"
                )
                // Only our JNI shared libs — not libjpeg-turbo's cjpeg/djpeg/tests
                targets += listOf(
                    "gl",
                    "jpegdecoder",
                    "jpegencoder",
                    "pngencoder",
                    "lcmm",
                    "FL"
                )
            }
        }

        ndk {
            // Prefer arm64 for emulator/device verification; other ABIs still supported
            abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86_64")
        }
    }

    externalNativeBuild {
        cmake {
            path = file("jni/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs {
            keepDebugSymbols += listOf("**/*.so")
            useLegacyPackaging = false
        }
    }
}
