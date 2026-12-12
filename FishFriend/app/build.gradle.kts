plugins { id("com.android.application") }

android {
    namespace = "com.verity.fishfriend"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.verity.fishfriend"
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
