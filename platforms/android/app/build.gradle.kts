plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// The Lugha bridge into core (../bridge), built by lughac for each ABI before
// the app: `lughac build --shared --jni` makes its library and the Kotlin
// `app.rapidkoi.core.Core` that loads it. Nothing it makes is committed.
val lughaAbis = mapOf("armeabi-v7a" to "armv7-linux-androideabi", "arm64-v8a" to "aarch64-linux-android")
val lughaOut = layout.buildDirectory.dir("generated/lugha").get().asFile
val bridge = rootProject.file("bridge")
// wasmtime's C library for each ABI, which the bridge links and the APK
// carries, built once by ../wasmtime.sh (PRP-082) into the same folder.
val wasmtime = File(
    System.getenv("RAPIDKOI_WASMTIME")
        ?: "${System.getProperty("user.home")}/.cache/rapidkoi/wasmtime-49.0.3",
)
// OpenSSL for each ABI, which lughac links statically into the bridge for
// fetching and checking sites, built once by ../openssl.sh (PRP-083).
val openssl = File(
    System.getenv("RAPIDKOI_OPENSSL")
        ?: "${System.getProperty("user.home")}/.cache/rapidkoi/openssl-3.5.4",
)
// SQLite for each ABI, its header and static library, which lughac links
// into the bridge for apps' data, built once by ../sqlite.sh (PRP-084).
val sqlite = File(
    System.getenv("RAPIDKOI_SQLITE")
        ?: "${System.getProperty("user.home")}/.cache/rapidkoi/sqlite-3.46.1",
)

val lughaBuilds = lughaAbis.map { (abi, target) ->
    tasks.register<Exec>("lughaBridge-$abi") {
        val work = lughaOut.resolve("work/$abi")
        inputs.dir(bridge.resolve("src"))
        inputs.dir(rootProject.file("../../packages/core/src"))
        outputs.dir(work)
        workingDir = work
        doFirst {
            work.mkdirs()
            // Said plainly rather than as Gradle's "problem starting process".
            val onPath = System.getenv("PATH").orEmpty().split(File.pathSeparator).any { File(it, "lughac").canExecute() }
            if (!onPath) {
                throw GradleException("lughac isn't on PATH: install it from Lugha's repository (cargo install --path .)")
            }
            if (System.getenv("ANDROID_NDK_HOME").isNullOrEmpty()) {
                throw GradleException("ANDROID_NDK_HOME isn't set: point it at the Android NDK r29")
            }
            if (!wasmtime.resolve("$abi/libwasmtime.so").isFile) {
                throw GradleException("wasmtime for $abi isn't built: run platforms/android/wasmtime.sh")
            }
            if (!openssl.resolve("$abi/lib/libssl.a").isFile) {
                throw GradleException("OpenSSL for $abi isn't built: run platforms/android/openssl.sh")
            }
            if (!sqlite.resolve("$abi/lib/libsqlite3.a").isFile) {
                throw GradleException("SQLite for $abi isn't built: run platforms/android/sqlite.sh")
            }
        }
        val variable = target.uppercase().replace('-', '_')
        // Where lughac finds the `[link]` libraries built for this target,
        // and the headers their C files include.
        environment(
            "LUGHA_LIBS_$variable",
            wasmtime.resolve(abi).absolutePath + File.pathSeparator + sqlite.resolve("$abi/lib").absolutePath,
        )
        environment("LUGHA_INCLUDE_$variable", sqlite.resolve("$abi/include").absolutePath)
        // The OpenSSL lughac links for this target.
        environment("LUGHA_OPENSSL_" + target.uppercase().replace('-', '_'), openssl.resolve(abi).absolutePath)
        commandLine(
            "lughac", "build", "--target", target, "--shared",
            "--jni", "app.rapidkoi.core.Core",
            bridge.resolve("src/lib.la").absolutePath,
            "-o", work.resolve("libbridge.so").absolutePath,
        )
    }
}

val lughaLibs = tasks.register<Sync>("lughaBridgeLibs") {
    dependsOn(lughaBuilds)
    into(lughaOut.resolve("jniLibs"))
    for (abi in lughaAbis.keys) {
        from(lughaOut.resolve("work/$abi")) {
            include("libbridge.so")
            into(abi)
        }
        from(wasmtime.resolve(abi)) {
            include("libwasmtime.so")
            into(abi)
        }
    }
}

val lughaKotlin = tasks.register<Sync>("lughaBridgeKotlin") {
    dependsOn(lughaBuilds)
    // The Kotlin door is the same for every ABI.
    from(lughaOut.resolve("work/armeabi-v7a")) { include("**/*.kt") }
    into(lughaOut.resolve("kotlin"))
}

tasks.named("preBuild") {
    dependsOn(lughaLibs, lughaKotlin)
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

        // Core runs on 32-bit Android (the owner's phone) and 64-bit Android
        // (which Google Play requires of any app with native code).
        ndk {
            abiFilters += lughaAbis.keys
        }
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

    // The bridge's library and its Kotlin door, built by lughac below.
    sourceSets["main"].jniLibs.srcDir(lughaOut.resolve("jniLibs"))
    sourceSets["main"].java.srcDir(lughaOut.resolve("kotlin"))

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
    // Apps' SVG pictures and icons: Android draws none from bytes (PRP-088).
    implementation(libs.androidsvg)
    testImplementation(libs.junit)
    // Android has org.json built in; its JVM stand-in for unit tests throws.
    testImplementation(libs.json)
}
