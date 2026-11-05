plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.anydl.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.anydl.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Room Database
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // WorkManager (Background downloads)
    implementation(libs.androidx.work.runtime.ktx)

    // Networking & Serialization
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // Media & Image Loading
    implementation(libs.coil.compose)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)

    // Security (EncryptedSharedPreferences for private session cookies)
    implementation(libs.androidx.security.crypto)
}

// Automatically copy newly built release APK and AAB to the root "APK Release" directory
val copyReleaseArtifactsTask = tasks.register("copyReleaseArtifacts") {
    doLast {
        val rootDir = project.rootDir
        val targetDir = File(rootDir, "APK Release")
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }

        val apkFile = File(layout.buildDirectory.asFile.get(), "outputs/apk/release/app-release.apk")
        if (apkFile.exists()) {
            val destApk = File(targetDir, "AnyDL-v${android.defaultConfig.versionName}-release.apk")
            apkFile.copyTo(destApk, overwrite = true)
            println("Successfully copied release APK to: ${destApk.absolutePath}")
        }

        val aabFile = File(layout.buildDirectory.asFile.get(), "outputs/bundle/release/app-release.aab")
        if (aabFile.exists()) {
            val destAab = File(targetDir, "AnyDL-v${android.defaultConfig.versionName}-release.aab")
            aabFile.copyTo(destAab, overwrite = true)
            println("Successfully copied release AAB to: ${destAab.absolutePath}")
        }
    }
}

afterEvaluate {
    tasks.findByName("assembleRelease")?.finalizedBy(copyReleaseArtifactsTask)
    tasks.findByName("bundleRelease")?.finalizedBy(copyReleaseArtifactsTask)
}
