plugins {
    id("com.android.application")
}

android {
    namespace = "jp.kshoji.imageio.sample"
    compileSdk = 35
    enableKotlin = false

    defaultConfig {
        applicationId = "jp.kshoji.imageio.sample"
        minSdk = 21
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }

    // Verify :imageio consumer-rules.pro under R8 (release only; debuggable
    // builds disable R8 obfuscation even when minifyEnabled is true).
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

dependencies {
    implementation(project(":imageio"))
}
