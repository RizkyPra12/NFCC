import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
}

android {
    namespace = "com.heimdall.nfcc"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    ndkVersion = "26.3.11579264"

    defaultConfig {
        applicationId = "com.heimdall.nfcc"
        minSdk = 24 // Lowered from 27 after replacing libnfcc_native.so with pure Kotlin
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        androidResources {
            localeFilters += listOf("id", "en")
        }

        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++17 -O2"
            }
        }

        val buildChannel = ((project.findProperty("buildChannel") as? String) ?: "DEV")
            .trim()
            .uppercase()
        val phaseLabel = when (buildChannel) {
            "DEV" -> "Dev Build"
            "NIGHTLY" -> "Nightly"
            "ALPHA" -> "Alpha"
            "BETA" -> "Beta"
            "PR" -> "Pre-release"
            "RC" -> "Release Candidate"
            "GA" -> "GA"
            else -> "Dev Build"
        }
        val localProps = Properties().apply {
            val f = rootProject.file("local.properties")
            if (f.isFile) f.inputStream().use { load(it) }
        }
        val proxyOrigin = ((project.findProperty("nfccProxyOrigin") as? String)
            ?: localProps.getProperty("nfcc.proxyOrigin")
            ?: "https://nfcc-ai-proxy.muhammadhammam0909-642.workers.dev")
            .trim()
            .trimEnd('/')
        buildConfigField("String", "BUILD_CHANNEL", "\"$buildChannel\"")
        buildConfigField("String", "BUILD_PHASE_LABEL", "\"$phaseLabel\"")
        buildConfigField("Boolean", "ENABLE_APP_LOG", "${buildChannel == "DEV"}")
        buildConfigField("String", "NFCC_PROXY_ORIGIN", "\"$proxyOrigin\"")
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    signingConfigs {
        val ksFile = rootProject.file("keystore.properties")
        if (ksFile.isFile) {
            val ksProps = Properties().apply { ksFile.inputStream().use { load(it) } }
            val storePath = ksProps.getProperty("storeFile")?.trim().orEmpty()
            if (storePath.isNotEmpty() && file(storePath).isFile) {
                create("release") {
                    storeFile = file(storePath)
                    storePassword = ksProps.getProperty("storePassword")
                    keyAlias = ksProps.getProperty("keyAlias")
                    keyPassword = ksProps.getProperty("keyPassword")
                }
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
            excludes += listOf("**/*_neon.so")
        }
        resources {
            excludes += listOf(
                "META-INF/DEPENDENCIES",
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json",
                "play-services-*.properties"
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.text.google.fonts)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.database)
    implementation(libs.firebase.crashlytics)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation("androidx.media3:media3-transformer:1.7.1")
    implementation("androidx.media3:media3-effect:1.7.1")
}
