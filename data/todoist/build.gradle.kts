plugins {
    alias(libs.plugins.rewardedtodo.android.library)
}

dependencies {
    implementation(libs.kotlin.stdlib)
    implementation(project(":domain:todo"))

    // Retrofit
    implementation(libs.retrofit.core)
    implementation(libs.moshi)
}

android {
    namespace = "jp.kztproject.rewardedtodo.data.todoist"
}
