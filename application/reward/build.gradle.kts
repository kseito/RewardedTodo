plugins {
    alias(libs.plugins.rewardedtodo.android.library)
}

dependencies {
    implementation(libs.kotlin.stdlib)
    implementation(libs.hilt.android)

    // Coroutines
    implementation(libs.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(project(":test:reward"))

    implementation(project(":domain:reward"))
}

android {
    namespace = "jp.kztproject.rewardedtodo.application.reward"
}
