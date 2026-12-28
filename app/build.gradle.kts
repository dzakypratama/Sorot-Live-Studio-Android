import java.util.Properties

plugins {
    alias(libs.plugins.sorot.android.application)
    alias(libs.plugins.sorot.android.compose)
    alias(libs.plugins.sorot.android.hilt)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use(::load)
    }
}

val tiktokClientKey = localProps.getProperty("tiktok.client.key", "sbaw_sorot_dev_placeholder")
val tiktokRedirectUri = localProps.getProperty("tiktok.redirect.uri", "sorotstudio://auth/tiktok/callback")
val sorotApiBaseUrl = localProps.getProperty("sorot.api.base.url", "https://api.sorot.studio/")

android {
    namespace = "com.sorot.studio"

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.sorot.studio"
        versionCode = 2
        versionName = "1.0.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        buildConfigField("String", "TIKTOK_CLIENT_KEY", "\"$tiktokClientKey\"")
        buildConfigField("String", "TIKTOK_REDIRECT_URI", "\"$tiktokRedirectUri\"")
        buildConfigField("String", "SOROT_API_BASE_URL", "\"$sorotApiBaseUrl\"")
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(projects.core.common)
    implementation(projects.core.designsystem)
    implementation(projects.core.domain)
    implementation(projects.core.database)
    implementation(projects.core.network)
    implementation(projects.core.mediaEngine)
    implementation(projects.feature.auth)
    implementation(projects.feature.onboarding)
    implementation(projects.feature.studioPrelive)
    implementation(projects.feature.broadcast)
    implementation(projects.feature.moderation)
    implementation(projects.feature.analytics)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    debugImplementation(libs.leakcanary.android)

    testImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
