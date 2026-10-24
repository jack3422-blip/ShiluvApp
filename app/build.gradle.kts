plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "il.shiluv.home"
    compileSdk = 34

    defaultConfig {
        applicationId = "il.shiluv.home"
        minSdk = 24
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
        // Site URL loaded by the app. Change here and rebuild.
        buildConfigField("String", "START_URL", "\"https://shiluv-home.onrender.com/\"")
    }
    signingConfigs {
        // Fixed key so future APK builds install as an update over the existing app.
        getByName("debug") {
            storeFile = file("shiluv-debug.keystore")
            storePassword = "shiluv123"
            keyAlias = "shiluv"
            keyPassword = "shiluv123"
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
}
