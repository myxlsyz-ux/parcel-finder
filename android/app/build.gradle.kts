plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.example.parcelfinder"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.parcelfinder"
        minSdk = 26          // PP-OCRv6 Android SDK 要求 Android 8.0+
        targetSdk = 35
        versionCode = 2
        versionName = "1.1"
        ndk {
            // Find X8 Ultra 是 arm64，只保留 arm64 减小包体
            abiFilters += listOf("arm64-v8a")
        }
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
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += setOf("META-INF/DEPENDENCIES", "META-INF/ASL2.0")
        }
    }

    // 可选：集成 PaddleOCR 官方 SDK 时，用 -PincludePaddle=true 打开
    val includePaddle = (project.findProperty("includePaddle") as String?)?.toBoolean() ?: false
    sourceSets {
        getByName("main") {
            if (includePaddle) {
                java.srcDirs("src/main/java", "src/paddle/java")
            }
        }
    }
}

dependencies {
    // ---- Compose / Material 3 ----
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    // XML 主题 Theme.Material3.* 的来源（Compose Material3 不提供 XML 主题）
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // ---- 生命周期 / Activity ----
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    // ---- 协程 ----
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // ---- 图片加载 ----
    implementation("io.coil-kt:coil-compose:2.6.0")

    // ---- ML Kit 端侧 OCR（首选引擎，bundled 模型随包，不依赖 GMS 下载）----
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    // ---- 云端兜底引擎（可选）----
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.json:json:20240303")

    // ---- PaddleOCR 端侧引擎（可选，-PincludePaddle=true 时启用）----
    val includePaddle = (project.findProperty("includePaddle") as String?)?.toBoolean() ?: false
    if (includePaddle) {
        implementation(project(":ppocr-sdk"))
        implementation("com.microsoft.onnxruntime:onnxruntime-android:1.21.1")
        implementation("com.quickbirdstudios:opencv:4.5.3")
    }
}
