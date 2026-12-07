plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Her CI derlemesinde artan sürüm numarası: yeni APK eskisinin üzerine güncelleme olarak kurulur.
val runNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "com.brickforge.game"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.brickforge.game"
        minSdk = 26
        targetSdk = 34
        versionCode = runNumber
        versionName = "1.0.$runNumber"
    }

    signingConfigs {
        create("release") {
            // Sabit imza anahtarı: her sürüm aynı imzayla güncellenebilir.
            storeFile = file("brickforge.jks")
            storePassword = "brickforge"
            keyAlias = "brickforge"
            keyPassword = "brickforge"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}
