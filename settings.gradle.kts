pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "ImageIO-for-Android"
include(":imageio")
include(":sample")

project(":imageio").projectDir = file("ImageIO")
project(":sample").projectDir = file("sample")
