plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.rapidkoi"
    compileSdk = 36

    defaultConfig {
        // As registered on Google Play; fixed for good once uploaded. The
        // Kotlin package (`namespace`) is internal and can differ.
        applicationId = "org.rapidkoi.app"
        // Android 10: the oldest lughac's Android target builds for, so
        // core can be linked later without raising it.
        minSdk = 29
        targetSdk = 36
        // Each bundle uploaded to Google Play needs a higher version code
        // than the last: build.sh passes one from the time, so every
        // release build's is higher. Built by hand, it's 2.
        versionCode = System.getenv("RAPIDKOI_VERSION_CODE")?.toIntOrNull() ?: 2
        versionName = "0.1.0"
    }

    // The release is signed with the owner's upload key when the four
    // RAPIDKOI_* variables say where it is and its passwords; otherwise it
    // builds unsigned. The key and its passwords never live in this
    // repository.
    // Named apart from the signing config's own properties, which a bare
    // name inside `create` would mean instead.
    val envKeystore = System.getenv("RAPIDKOI_KEYSTORE")
    val envStorePassword = System.getenv("RAPIDKOI_KEYSTORE_PASSWORD")
    val envKeyAlias = System.getenv("RAPIDKOI_KEY_ALIAS")
    val envKeyPassword = System.getenv("RAPIDKOI_KEY_PASSWORD")
    val signed = listOf(envKeystore, envStorePassword, envKeyAlias, envKeyPassword).all { !it.isNullOrEmpty() }

    signingConfigs {
        if (signed) {
            create("release") {
                storeFile = file(envKeystore!!)
                storePassword = envStorePassword
                keyAlias = envKeyAlias
                keyPassword = envKeyPassword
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
