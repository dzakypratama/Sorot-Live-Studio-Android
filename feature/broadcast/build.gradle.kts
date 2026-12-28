plugins {
    alias(libs.plugins.sorot.android.library)
    alias(libs.plugins.sorot.android.views)
    alias(libs.plugins.sorot.android.hilt)
}

android {
    namespace = "com.sorot.studio.feature.broadcast"
}

dependencies {
    implementation(projects.core.common)
    implementation(projects.core.domain)
    implementation(projects.core.designsystem)
    implementation(projects.core.mediaEngine)
    implementation(projects.core.network)
    implementation(projects.feature.moderation)
    implementation(projects.feature.studioPrelive)
    implementation(libs.androidx.core.ktx)
    implementation(libs.rootencoder.library)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.truth)
    testImplementation(libs.okhttp)
}
