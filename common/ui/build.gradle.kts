
plugins {
    alias(libs.plugins.rewardedtodo.android.library)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
}

dependencies {
    implementation(libs.kotlin.stdlib)

    // Jetpack Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)

    // Showkase
    debugImplementation(libs.showkase)
    implementation(libs.showkase.annotation)
    kspDebug(libs.showkase.processor)
}

android {
    namespace = "jp.kztproject.rewardedtodo.common.ui"
}
