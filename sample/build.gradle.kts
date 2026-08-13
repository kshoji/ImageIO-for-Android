plugins {
    id("com.android.application")
}

android {
    namespace = "jp.kshoji.imageio.sample"
    compileSdk = 35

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
}

dependencies {
    implementation(project(":imageio"))
}
