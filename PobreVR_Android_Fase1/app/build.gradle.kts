plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.pobrevr.diagnostico"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.pobrevr.diagnostico"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
}
