plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "ru.golos.tv"
    compileSdk = 35
    defaultConfig {
        applicationId = "ru.golos.tv"
        minSdk = 28
        targetSdk = 32
        versionCode = 1
        versionName = "0.1"
    }
}
