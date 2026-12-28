plugins {
    alias(libs.plugins.sorot.android.library)
    alias(libs.plugins.sorot.android.hilt)
}

android {
    namespace = "com.sorot.studio.core.media"
}

dependencies {
    api(projects.core.domain)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.rootencoder.library)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.truth)
}
