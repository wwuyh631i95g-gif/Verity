plugins { id("com.android.application") }

android {
    namespace = "com.verity.infinitecraft"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.verity.infinitecraft"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildFeatures {
        buildConfig = true
    }

    flavorDimensions += "visual"
    productFlavors {
        create("glyph") {
            dimension = "visual"
            applicationIdSuffix = ".glyph"
            versionNameSuffix = "-glyph"
            buildConfigField("String", "VISUAL_MODE", "\"glyph\"")
            buildConfigField("boolean", "MOTION_ENABLED", "false")
        }
        create("vector") {
            dimension = "visual"
            applicationIdSuffix = ".vector"
            versionNameSuffix = "-vector"
            buildConfigField("String", "VISUAL_MODE", "\"vector\"")
            buildConfigField("boolean", "MOTION_ENABLED", "false")
        }
        create("glyphMotion") {
            dimension = "visual"
            applicationIdSuffix = ".glyphmotion"
            versionNameSuffix = "-glyph-motion"
            buildConfigField("String", "VISUAL_MODE", "\"glyph\"")
            buildConfigField("boolean", "MOTION_ENABLED", "true")
        }
        create("vectorMotion") {
            dimension = "visual"
            applicationIdSuffix = ".vectormotion"
            versionNameSuffix = "-vector-motion"
            buildConfigField("String", "VISUAL_MODE", "\"vector\"")
            buildConfigField("boolean", "MOTION_ENABLED", "true")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
