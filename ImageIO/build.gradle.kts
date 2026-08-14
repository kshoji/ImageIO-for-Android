plugins {
    id("com.android.library")
    id("maven-publish")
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

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

group = providers.gradleProperty("GROUP_ID").get()
version = providers.gradleProperty("VERSION_NAME").get()

publishing {
    publications {
        register<MavenPublication>("release") {
            groupId = providers.gradleProperty("GROUP_ID").get()
            artifactId = providers.gradleProperty("ARTIFACT_ID").get()
            version = providers.gradleProperty("VERSION_NAME").get()

            afterEvaluate {
                from(components["release"])
            }

            pom {
                name.set("ImageIO for Android")
                description.set("Apache Harmony ImageIO / soft AWT port for Android.")
                url.set("https://github.com/kshoji/ImageIO-for-Android")
                licenses {
                    license {
                        name.set("Apache License, Version 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                    }
                }
                developers {
                    developer {
                        id.set("kshoji")
                        name.set("kshoji")
                        url.set("https://github.com/kshoji")
                    }
                }
                scm {
                    connection.set("scm:git:git://github.com/kshoji/ImageIO-for-Android.git")
                    developerConnection.set("scm:git:ssh://github.com/kshoji/ImageIO-for-Android.git")
                    url.set("https://github.com/kshoji/ImageIO-for-Android")
                }
            }
        }
    }

    repositories {
        maven {
            url = uri(rootProject.layout.projectDirectory.dir("library/repository"))
        }
    }
}
