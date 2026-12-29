plugins {
    id("com.android.application")
}

android {
    namespace = "com.verity.brawlcoach"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.verity.brawlcoach"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
        }
    }
}
