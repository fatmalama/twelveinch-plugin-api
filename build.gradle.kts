plugins {
    alias(libs.plugins.android.library)
}

group = "music.twelveinch"
version = "1"

android {
    namespace = "music.twelveinch.plugin.api"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        consumerProguardFiles("consumer-rules.pro")
    }

    // Bundle and friends do nothing in JVM tests rather than throw; the
    // tests cover the code that doesn't need them.
    testOptions.unitTests.isReturnDefaultValues = true
}

dependencies {
    testImplementation(libs.junit)
}
