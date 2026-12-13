plugins {
    id("com.android.application")
}

android {
    namespace = "com.verity.pixelbearflight"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.verity.pixelbearflight.native"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
