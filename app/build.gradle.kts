plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.josebtan.tapbubble"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.josebtan.tapbubble"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
    }

    signingConfigs {
        create("shared") {
            storeFile = file("tapbubble.keystore")
            storePassword = "tapbubble"
            keyAlias = "tapbubble"
            keyPassword = "tapbubble"
        }
    }
    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("shared") }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
