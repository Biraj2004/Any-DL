import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val releaseVersionName = providers.gradleProperty("anydlVersionName").getOrElse("1.0.4")
val releaseVersionCode = providers.gradleProperty("anydlVersionCode").getOrElse("6").toInt()
val localSigning = Properties().apply {
    rootProject.file(".signing.properties").takeIf(File::isFile)?.inputStream()?.use(::load)
}

fun signingValue(name: String): String? = providers.environmentVariable(name).orNull
    ?: localSigning.getProperty(name)

val releaseKeystore = signingValue("ANYDL_KEYSTORE")

android {
    namespace = "com.anydl.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.anydl.app"
        minSdk = 26
        targetSdk = 35
        versionCode = releaseVersionCode
        versionName = releaseVersionName

        resValue("string", "app_version", releaseVersionName)
        resValue("string", "about_version_label", "Version $releaseVersionName (Release Build)")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = rootProject.file(releaseKeystore)
                storePassword = signingValue("ANYDL_STORE_PASSWORD")
                keyAlias = signingValue("ANYDL_KEY_ALIAS")
                keyPassword = signingValue("ANYDL_KEY_PASSWORD")
            }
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
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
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
        buildConfig = true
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

    // Image Loading
    implementation(libs.coil.compose)
}

val releaseArtifacts = mapOf(
    "assembleRelease" to "outputs/apk/release/app-release.apk",
    "bundleRelease" to "outputs/bundle/release/app-release.aab"
)
tasks.matching { it.name in releaseArtifacts }.configureEach {
    val source = layout.buildDirectory.file(releaseArtifacts.getValue(name))
    val targetDirectory = rootProject.file("APK Release")
    doLast {
        val artifact = source.get().asFile
        val destination = targetDirectory.resolve("AnyDL-v$releaseVersionName-release.${artifact.extension}")
        artifact.copyTo(destination, overwrite = true)
        logger.lifecycle("Copied release artifact to ${destination.absolutePath}")
    }
}
