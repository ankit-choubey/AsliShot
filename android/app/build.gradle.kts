plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * Copies Ankit's exact config and model-manifest bytes into the APK assets.
 * The receipt stores their SHA-256, so the bytes must never be edited or reformatted.
 */
abstract class CopyEngineAssets : DefaultTask() {
    @get:InputFile abstract val config: RegularFileProperty
    @get:InputFile abstract val modelManifest: RegularFileProperty
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val target = outputDir.get().asFile.resolve("aslishot")
        target.mkdirs()
        config.get().asFile.copyTo(target.resolve("thresholds.v4.dev.json"), overwrite = true)
        modelManifest.get().asFile.copyTo(target.resolve("model_manifest.json"), overwrite = true)
    }
}

val copyEngineAssets = tasks.register<CopyEngineAssets>("copyEngineAssets") {
    config.set(rootProject.file("../config/thresholds.v4.dev.json"))
    modelManifest.set(rootProject.file("../models/manifest.json"))
    outputDir.set(layout.buildDirectory.dir("generated/aslishotAssets"))
}

android {
    namespace = "com.aslishot.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aslishot.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.2.0-r2"
        // arm64-v8a: real phones (Reno 12 Pro, iQOO 16). x86_64: Android emulator only.
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures { compose = true }

    // MediaPipe memory-maps the model, so it must be stored uncompressed in the APK.
    androidResources { noCompress += "task" }

    sourceSets {
        getByName("main") {
            // Ankit's portable engine and OpenCV binding, compiled from their exact source (not copied).
            java.srcDirs(
                "../../engine-core/src/main/kotlin",
                "../../engine-core/opencv-adapter/src/main/kotlin",
            )
        }
    }

    packaging {
        resources { excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/INDEX.LIST", "/META-INF/DEPENDENCIES") }
    }

    testOptions { unitTests.isReturnDefaultValues = true }
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(copyEngineAssets, CopyEngineAssets::outputDir)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.concurrent.futures.ktx)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.opencv)
    implementation(libs.mediapipe.tasks.vision)
    implementation(libs.onnxruntime)
    implementation(libs.litertlm)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test.junit)
}
