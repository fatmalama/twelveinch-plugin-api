// The project's name and group are its coordinates, music.twelveinch:plugin-api:
// an app that includes this build (`includeBuild`) depends on them and gets
// this project in their place.
rootProject.name = "plugin-api"

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
