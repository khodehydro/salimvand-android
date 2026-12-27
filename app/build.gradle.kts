plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.hydro.salimvand"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.hydro.salimvand"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        // Normal debug/release builds keep the runtime fast-demo switch off by default.
        // The dedicated fastDemo build type overrides this value to true below.
        buildConfigField("Boolean", "FAST_DEMO", "false")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // R8 removes unused Kotlin/Compose/dependency code; shrinkResources
            // removes resources made unreachable after code shrinking.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }

        /**
         * A separate Android Studio build variant for the offline demo.
         * It is intentionally non-debuggable and uses the same shrinking rules as release.
         * Select `fastDemo` in Build Variant, then run `assembleFastDemo`.
         */
        create("fastDemo") {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            buildConfigField("Boolean", "FAST_DEMO", "true")
            matchingFallbacks += listOf("release", "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)

    // Jetpack Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    // آیکون‌ها همگی از پک مرجع DropIcons می‌آیند؛ وابستگی متریال آیکون حذف شد
    implementation(libs.androidx.activity.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Room — کش محلی، صف عملیات و تضادها
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // شبکه
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)

    // خواندن بارکد از دوربین (ZXing core — کاملاً آفلاین، بدون Play Services)
    implementation(libs.zxing.core)

    // همگام‌سازی در پس‌زمینه
    implementation(libs.androidx.work.runtime.ktx)

    // ذخیره‌سازی امن توکن و شناسهٔ دستگاه (Keystore)
    implementation(libs.androidx.security.crypto)

    // نمایش تصویر محصول (imageUrl مستقیم از سرور)
    implementation(libs.coil.compose)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
