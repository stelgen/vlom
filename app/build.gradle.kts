plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.stelgen.vlom"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.stelgen.vlom"
        minSdk = 28          // Android 9.0 (REQ-001 P2)
        targetSdk = 36
        versionCode = 11
        versionName = "0.9.2"
        // REQ-001 P3: universal APK = arm32 + arm64 в одном APK
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86_64")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Персональный проект: release подписывается debug-ключом для установки
            // по sideload. Прод-подпись (секреты CI) — при публичном релизе (v2 backlog).
            signingConfig = signingConfigs.getByName("debug")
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
        buildConfig = true
    }

    // R-10: НЕ сжимать звуковые ассеты — openFd() у DEFLATE-сжатых ассетов
    // бросает FileNotFoundException, это был корень «полной тишины» на устройстве
    androidResources {
        noCompress += listOf("bin", "wav")
    }
}

// R-10.8: осмысленное имя APK (не безликое app-release.apk)
tasks.register("renameReleaseApk") {
    dependsOn("assembleRelease")
    val outDir = file("build/outputs/apk/release")
    doLast {
        val finalName = "VLOM-launcher-v0.9.1.apk"
        outDir.listFiles()?.filter { it.name.endsWith(".apk") }?.forEach { f ->
            if (f.name != finalName) {
                val target = outDir.resolve(finalName)
                f.copyTo(target, overwrite = true)
                f.delete()
            }
        }
    }
}

dependencies {
    // Тесты с первого дня (профессиональный канон: фича без теста = незаконченная фича)
    testImplementation("junit:junit:4.13.2")
    // org.json на JVM (unit-тесты McmlJson); на Android — встроенная реализация
    testImplementation("org.json:json:20240303")
    implementation("eu.agno3.jcifs:jcifs-ng:2.1.10")
}
