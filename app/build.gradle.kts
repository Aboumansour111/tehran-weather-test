plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "ir.tehranweather.test"
    compileSdk = 35

    defaultConfig {
        applicationId = "ir.orsi.weather" // namespace (Kotlin package) intentionally unchanged
        minSdk = 24
        targetSdk = 35
        versionCode = 30
        versionName = "0.14.0"
    }

    // One fixed signing key from CI secrets, so every new APK installs over the previous one.
    val orosiKeystore = System.getenv("OROSI_KEYSTORE")?.let { file(it) }?.takeIf { it.exists() }
    signingConfigs {
        if (orosiKeystore != null) {
            create("orosi") {
                storeFile = orosiKeystore
                storeType = "pkcs12"
                storePassword = System.getenv("OROSI_KEYSTORE_PASSWORD")
                keyAlias = "orosi"
                keyPassword = System.getenv("OROSI_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            if (orosiKeystore != null) signingConfig = signingConfigs.getByName("orosi")
        }
        release {
            // Store build: R8 shrinking/obfuscation + resource shrinking, signed with the same fixed key as debug.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (orosiKeystore != null) signingConfig = signingConfigs.getByName("orosi")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = false
    }
    testOptions { unitTests.isReturnDefaultValues = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    // Tapsell Plus (standard banner only). Same SDK/version as Harf-be-Harf; resolved from Maven Central.
    implementation(libs.tapsell.plus)
    // 0.10.0 trip map: OpenStreetMap tiles, no API key, no Play Services.
    implementation(libs.osmdroid.android)
    // 0.10.0 weather-warning notifications: periodic background check (no Play Services).
    implementation(libs.androidx.work.runtime.ktx)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
