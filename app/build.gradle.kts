plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.pilex.app"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.pilex.app"
        minSdk = 24
        targetSdk = 34
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.3.$versionCode"
    }
    signingConfigs {
        getByName("debug") {
            storeFile = file("pilex.keystore")
            storePassword = "android"
            keyAlias = "pilex"
            keyPassword = "android"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
