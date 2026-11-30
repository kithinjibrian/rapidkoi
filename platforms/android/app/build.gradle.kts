plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.rapidkoi"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.rapidkoi"
        // Android 10: the oldest lughac's Android target builds for, so
        // core can be linked later without raising it.
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    // The release is signed with the owner's upload key when the four
    // RAPIDKOI_* variables say where it is and its passwords; otherwise it
    // builds unsigned. The key and its passwords never live in this
    // repository.
    val keystore = System.getenv("RAPIDKOI_KEYSTORE")
    val storePassword = System.getenv("RAPIDKOI_KEYSTORE_PASSWORD")
    val keyAlias = System.getenv("RAPIDKOI_KEY_ALIAS")
    val keyPassword = System.getenv("RAPIDKOI_KEY_PASSWORD")
    val signed = listOf(keystore, storePassword, keyAlias, keyPassword).all { !it.isNullOrEmpty() }

    signingConfigs {
        if (signed) {
            create("release") {
                storeFile = file(keystore!!)
                this.storePassword = storePassword
                this.keyAlias = keyAlias
                this.keyPassword = keyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (signed) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    testImplementation(libs.junit)
}
