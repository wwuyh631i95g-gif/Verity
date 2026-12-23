plugins { id("com.android.application") }

android {
    namespace = "com.verity.aethernet"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.verity.aethernet"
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

dependencies {
    implementation("androidx.core:core:1.13.1")
    implementation("com.google.android.gms:play-services-nearby:19.3.0")
}
