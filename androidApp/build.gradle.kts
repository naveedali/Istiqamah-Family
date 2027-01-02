import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

// The upload key for Google Play lives outside the repository (see "Release to Google Play" in README.md).
// Without it, bundleRelease still works but the bundle is unsigned and Play refuses it.
val signingDir = providers.environmentVariable("ISTIQAMAH_SIGNING_DIR")
    .orElse(providers.systemProperty("user.home").map { "$it/.istiqamah-signing" })
val uploadKey = providers.fileContents(
    layout.file(signingDir.map { File(it, "keystore.properties") }),
).asText.map { text -> Properties().apply { load(text.reader()) } }.orNull

android {
    namespace = "com.istiqamah.family"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        // Permanent once uploaded to Play. Differs from the namespace, which only names the code packages.
        applicationId = "com.istiqamah360.family"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"
    }
    signingConfigs {
        if (uploadKey != null) {
            create("upload") {
                storeFile = File(signingDir.get(), uploadKey.getProperty("storeFile"))
                storePassword = uploadKey.getProperty("storePassword")
                keyAlias = uploadKey.getProperty("keyAlias")
                keyPassword = uploadKey.getProperty("storePassword")
            }
        }
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("upload")
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(projects.shared)
    implementation(libs.androidx.activity.compose)
    implementation(project.dependencies.platform(libs.koin.bom))
    implementation(libs.koin.android)
}
