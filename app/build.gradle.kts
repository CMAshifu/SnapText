plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.snaptext.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.snaptext.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"
    }

    // One permanent key, so each new build can update the app already on your phone
    signingConfigs {
        getByName("debug") {
            storeFile = file("snaptext.keystore")
            storePassword = "snaptext123"
            keyAlias = "snaptext"
            keyPassword = "snaptext123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    // On-device text recognition (works offline, model bundled in the app)
    implementation("com.google.mlkit:text-recognition:16.0.1")
}
