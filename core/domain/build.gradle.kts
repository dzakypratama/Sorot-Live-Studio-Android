plugins {
    alias(libs.plugins.sorot.kotlin.jvm)
}

dependencies {
    api(projects.core.common)
    implementation(libs.javax.inject)

    testImplementation(libs.junit5.api)
    testImplementation(libs.junit5.params)
    testRuntimeOnly(libs.junit5.engine)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.truth)
}
