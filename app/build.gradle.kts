plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.tiana.chattranslator"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.tiana.chattranslator"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint { abortOnError = false }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    // On-device translation (free, offline after a ~30 MB model download)
    implementation("com.google.mlkit:translate:17.0.3")
    // Detects whether a message is actually Italian
    implementation("com.google.mlkit:language-id:17.0.6")
}
