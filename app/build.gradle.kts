plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.lainaux.prism"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "dev.lainaux.prism"
        minSdk = 31
        targetSdk = 37
        versionCode = 7
        versionName = "0.4.0"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("keystore/prism-release.jks")
            storePassword = "prismrelease"
            keyAlias = "prism"
            keyPassword = "prismrelease"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

configurations.configureEach {
    exclude(group = "io.github.neoruaa.glasmio", module = "glasmio-icons")
}

dependencies {
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    implementation("io.github.neoruaa.glasmio:glasmio-ui:0.1.7")
    implementation("io.github.neoruaa.glasmio:glasmio-scaffold:0.1.7")

    // glasmio-icons ships the entire public SF Symbols catalog as ~72 MB of
    // packed assets, because a Maven consumer cannot tell the kit which names
    // it uses. CI strips those assets from the AAR and the app carries its own
    // subset (scripts/subset_sfcompose.py) instead.
    implementation(files("libs/glasmio-icons-0.1.7.aar"))
    implementation("io.github.nevodev:sfcompose:0.1.2")

    // Standard containers, pure Java so nothing native is added: XZ for the
    // bundle, zip-AES for a bundle that carries a password.
    implementation("org.tukaani:xz:1.10")
    implementation("net.lingala.zip4j:zip4j:2.11.5")
    implementation("androidx.compose.material:material-icons-extended")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
