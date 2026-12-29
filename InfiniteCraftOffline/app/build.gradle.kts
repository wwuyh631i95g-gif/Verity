plugins { id("com.android.application") }

android {
    namespace = "com.verity.infinitecraft.offline"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.verity.infinitecraft.offline"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0-offline"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
