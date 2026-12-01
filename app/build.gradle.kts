plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.example.phonedock"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.phonedock"
        minSdk = 31
        targetSdk = 35
        versionCode = 3
        versionName = "0.3"
    }
    // Permanent signing key, used when GitHub provides it as a secret
    val keyPath = System.getenv("KEYSTORE_FILE")
    if (!keyPath.isNullOrEmpty()) {
        signingConfigs.getByName("debug") {
            storeFile = file(keyPath)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = "phonedock"
            keyPassword = System.getenv("KEYSTORE_PASSWORD")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    // Cuts out the picture subject for the depth effect
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
}
