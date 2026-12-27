plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.atlasllc.anteater"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.atlasllc.anteater"
        minSdk = 24
        targetSdk = 34
        versionCode = 7
        versionName = "0.5"
    }

    buildFeatures { buildConfig = true }

    testOptions { unitTests.isReturnDefaultValues = true }

    // Every release is signed with the same Anteater key, so updates install over older versions.
    // The key lives in GitHub secrets (ANTEATER_KEYSTORE_B64 and friends); the build writes it to a file.
    signingConfigs {
        // v1 + v2 + v3 signatures, so every Android installer accepts the file.
        getByName("debug") {
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
        create("anteater") {
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
            val ks = System.getenv("ANTEATER_KEYSTORE")
            if (ks != null && file(ks).exists()) {
                storeFile = file(ks)
                storePassword = System.getenv("ANTEATER_KEYSTORE_PASSWORD")
                // Alias defaults to "anteater"; key password defaults to the store password (PKCS12).
                keyAlias = System.getenv("ANTEATER_KEY_ALIAS")?.takeIf { it.isNotBlank() } ?: "anteater"
                keyPassword = System.getenv("ANTEATER_KEY_PASSWORD")?.takeIf { it.isNotBlank() }
                    ?: System.getenv("ANTEATER_KEYSTORE_PASSWORD")
            }
        }
    }

    // One APK per phone chip type keeps each file about half the size.
    // arm64-v8a fits almost every phone from the last several years.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            val ks = System.getenv("ANTEATER_KEYSTORE")
            signingConfig = if (ks != null && file(ks).exists()) signingConfigs.getByName("anteater")
                else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    // yt-dlp's Python runtime has to be unpacked from the APK to run.
    packaging { jniLibs { useLegacyPackaging = true } }
}

dependencies {
    implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.recyclerview:recyclerview:1.3.2")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
