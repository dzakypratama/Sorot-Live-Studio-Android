plugins {
    alias(libs.plugins.sorot.android.library)
    alias(libs.plugins.sorot.android.views)
    alias(libs.plugins.sorot.android.hilt)
}

android {
    namespace = "com.sorot.studio.feature.auth"
}

dependencies {
    implementation(projects.core.common)
    implementation(projects.core.domain)
    implementation(projects.core.designsystem)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.browser)
    implementation(libs.tiktok.open.sdk.core)
    implementation(libs.tiktok.open.sdk.auth)
    implementation(libs.coil.android)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.truth)
}
