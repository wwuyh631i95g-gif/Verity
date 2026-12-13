plugins { id("com.android.application") }
android {
    namespace = "app.verity.cartoonblocks"
    compileSdk = 35
    defaultConfig {
        applicationId = "app.verity.cartoonblocks"
        minSdk = 26
        targetSdk = 28
        versionCode = 2
        versionName = "1.1"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
