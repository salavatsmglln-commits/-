plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "ru.promtechsnab.pts"
    compileSdk = 35

    defaultConfig {
        applicationId = "ru.promtechsnab.pts"
        minSdk = 26
        targetSdk = 35
        versionCode = 18
        versionName = "mobile-04-12-2026-v18"
        vectorDrawables { useSupportLibrary = true }
    }

    // Подпись release в CI (GitHub Actions): keystore и пароли приходят из
    // переменных окружения PTS_KEYSTORE_PATH / PTS_KEYSTORE_PASSWORD /
    // PTS_KEY_ALIAS / PTS_KEY_PASSWORD. Локально переменных нет — release
    // собирается неподписанным, подпись делается в Android Studio как обычно.
    val ciKeystore = System.getenv("PTS_KEYSTORE_PATH")
    if (ciKeystore != null && file(ciKeystore).exists()) {
        signingConfigs {
            create("ci") {
                storeFile = file(ciKeystore)
                storePassword = System.getenv("PTS_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PTS_KEY_ALIAS")
                keyPassword = System.getenv("PTS_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (ciKeystore != null && file(ciKeystore).exists()) {
                signingConfig = signingConfigs.getByName("ci")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint {
        // CI собирает assembleRelease; lintVital не должен валить облачную сборку.
        checkReleaseBuilds = false
        abortOnError = false
    }
    buildFeatures { compose = true }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("org.bouncycastle:bcprov-jdk18on:1.78.1")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
