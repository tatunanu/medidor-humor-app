plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val runNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "br.alexandre.medidor"
    compileSdk = 34

    defaultConfig {
        applicationId = "br.alexandre.medidor"
        minSdk = 26
        targetSdk = 34
        versionCode = runNumber
        versionName = "1.0.$runNumber"
    }

    // Same key on every build, so new versions install over the old one without losing data.
    signingConfigs {
        create("fixo") {
            storeFile = file("medidor.jks")
            storePassword = "medidor123"
            keyAlias = "medidor"
            keyPassword = "medidor123"
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("fixo")
        }
        getByName("debug") {
            signingConfig = signingConfigs.getByName("fixo")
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
        checkReleaseBuilds = false
        abortOnError = false
    }
}
