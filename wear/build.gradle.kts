plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "org.vander.android.vinylify.wear"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        // Même identifiant et même signature que le téléphone : exigés par la Data Layer.
        applicationId = "org.vander.android.vinylify"
        minSdk = 30
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // Google Play exige un code différent de celui du téléphone sous le même applicationId.
        versionCode = 100_000_000 + (System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1)
        versionName = providers.gradleProperty("vinylify.versionName").get()
    }

    // Même clé que le téléphone, sans quoi les deux applications ne se parlent pas.
    val releaseKeystore: String? = System.getenv("KEYSTORE_FILE")
    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            if (releaseKeystore != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.activity.compose)
    implementation(libs.wear.compose.material)
    implementation(libs.androidx.wear)
    // Fourni par la montre à l'exécution ; nécessaire au mode ambiant.
    compileOnly(libs.wearable)
    implementation(libs.play.services.wearable)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(project(":wear-protocol"))
}
