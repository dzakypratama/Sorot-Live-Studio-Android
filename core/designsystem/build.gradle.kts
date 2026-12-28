plugins {
    alias(libs.plugins.sorot.android.library)
    alias(libs.plugins.sorot.android.views)
}

android {
    namespace = "com.sorot.studio.core.designsystem"
}

dependencies {
    implementation(libs.androidx.core.ktx)

    testImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso)
}
