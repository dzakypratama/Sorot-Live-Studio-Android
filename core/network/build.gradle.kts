plugins {
    alias(libs.plugins.sorot.android.library)
    alias(libs.plugins.sorot.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.sorot.studio.core.network"
}

dependencies {
    api(projects.core.domain)
    implementation(projects.core.database)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.truth)
    testImplementation(libs.okhttp.mockwebserver)
}
