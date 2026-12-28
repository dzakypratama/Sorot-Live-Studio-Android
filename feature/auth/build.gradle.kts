plugins {
    alias(libs.plugins.sorot.android.library)
    alias(libs.plugins.sorot.android.compose)
    alias(libs.plugins.sorot.android.hilt)
}

android {
    namespace = "com.sorot.studio.feature.auth"
}

dependencies {
    implementation(projects.core.domain)
    implementation(projects.core.designsystem)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.tiktok.open.sdk.core)
    implementation(libs.tiktok.open.sdk.auth)
    implementation(libs.coil.compose)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.truth)
}
