plugins {
    alias(libs.plugins.sorot.android.library)
    alias(libs.plugins.sorot.android.views)
    alias(libs.plugins.sorot.android.hilt)
}

android {
    namespace = "com.sorot.studio.feature.moderation"
}

dependencies {
    implementation(projects.core.common)
    implementation(projects.core.domain)
    implementation(projects.core.designsystem)
    implementation(libs.androidx.core.ktx)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.truth)
}
