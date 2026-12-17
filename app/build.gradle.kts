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
        versionCode = 3
        versionName = "1.2"
    }

    // Two versions: "standard" for customers, "personal" adds Auto-copy codes
    flavorDimensions += "version"
    productFlavors {
        create("standard") {
            dimension = "version"
        }
        create("personal") {
            dimension = "version"
            applicationIdSuffix = ".personal"
            versionNameSuffix = " Personal"
        }
    }

    // The signing key comes from GitHub Secrets (never stored in these files)
    val keystorePath: String? = System.getenv("SIGNING_KEYSTORE_FILE")
    signingConfigs {
        create("release") {
            if (keystorePath != null) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("SIGNING_PASSWORD")
                keyAlias = "snaptext"
                keyPassword = System.getenv("SIGNING_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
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
