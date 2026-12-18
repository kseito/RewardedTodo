import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.dagger.hilt)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.rewardedtodo.android.library.detekt)
    alias(libs.plugins.rewardedtodo.android.jacoco)
    alias(libs.plugins.kotlin.serialization)
}

val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}

// E2E用のフェイクバックエンド。エミュレータから見たホストのアドレス。
val mockServerUrl = "http://10.0.2.2:8080"

android {
    //noinspection GradleDependency
    compileSdk = libs.versions.androidCompileSdkVersion.get().toInt()
    compileSdkMinor = libs.versions.androidCompileSdkMinorVersion.get().toInt()

    defaultConfig {
        applicationId = "jp.kztproject.rewardedtodo"
        minSdk = libs.versions.androidMinSdkVersion.get().toInt()
        //noinspection OldTargetApi
        targetSdk = libs.versions.androidTargetSdkVersion.get().toInt()
        versionCode = libs.versions.versionCode.get().toInt()
        versionName = libs.versions.versionName.get()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "TODOIST_URL", "\"https://todoist.com\"")
        buildConfigField("String", "TODOIST_API_URL", "\"https://api.todoist.com/\"")
        buildConfigField(
            "String",
            "REWARD_SERVER_URL",
            "\"${localProperties.getProperty("reward.server.url", "")}\"",
        )

        // Todoist OAuth (公開クライアント / PKCE)。client_secretは持たないため、以下はいずれも秘匿情報ではない。
        // client_idはOAuth Client ID Metadata DocumentのURLそのもの。
        buildConfigField("String", "TODOIST_AUTHORIZE_URL", "\"https://todoist.com/oauth/authorize\"")
        buildConfigField(
            "String",
            "TODOIST_CLIENT_ID",
            "\"https://kseito.github.io/rewardedtodo/oauth/client.json\"",
        )
        buildConfigField("String", "TODOIST_REDIRECT_HOST", "\"kseito.github.io\"")
        buildConfigField("String", "TODOIST_REDIRECT_PATH", "\"/rewardedtodo/oauth/callback\"")
        buildConfigField(
            "String",
            "TODOIST_REDIRECT_URI",
            "\"https://kseito.github.io/rewardedtodo/oauth/callback\"",
        )
        buildConfigField("String", "TODOIST_SCOPE", "\"data:read_write\"")
    }


    signingConfigs {
        getByName("debug") {
            // CIで配置した固定keystoreがあればそれで署名し、無ければ
            // 各自の ~/.android/debug.keystore（AGPデフォルト）を使う
            val debugKeystore = rootProject.file("debug.keystore")
            if (debugKeystore.isFile) {
                storeFile = debugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        getByName("debug") {
            applicationIdSuffix = ".debug"
        }
        // E2E専用。フェイクバックエンドを向き、認可をブラウザ無しで完了させる実装を持つ。
        // debugとは別のビルドタイプにすることで、配布されるdebug APKにモックが入らない。
        create("e2e") {
            initWith(getByName("debug"))
            matchingFallbacks += "debug"
            buildConfigField("String", "TODOIST_API_URL", "\"$mockServerUrl/todoist/\"")
            buildConfigField("String", "TODOIST_AUTHORIZE_URL", "\"$mockServerUrl/todoist/oauth/authorize\"")
            buildConfigField("String", "REWARD_SERVER_URL", "\"$mockServerUrl/reward\"")
        }
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    kotlin {
        jvmToolchain(libs.versions.jvmToolchain.get().toInt())
    }
    packaging {
        resources {
            excludes += listOf(
                "META-INF/LICENSE.txt",
                "META-INF/todo_debug.kotlin_module",
                "META-INF/reward_debug.kotlin_module",
                "META-INF/metadata.kotlin_module",
                "META-INF/metadata.jvm.kotlin_module",
                "META-INF/kotlinx-metadata-jvm.kotlin_module",
                "META-INF/elements.kotlin_module",
                "META-INF/kotlinx-metadata.kotlin_module",
                "META-INF/core.kotlin_module",
                "META-INF/specs.kotlin_module",
                "META-INF/gradle/incremental.annotation.processors"
            )
        }
    }

    buildFeatures {
        buildConfig = true
    }
    sourceSets {
        getByName("test") {
            java.srcDirs("src/test/kotlin")
        }

    }
    namespace = "jp.kztproject.rewardedtodo"
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    lint {
        warningsAsErrors = true
    }
}

dependencies {
    implementation(project(":common:rewardserver"))
    implementation(libs.kotlin.stdlib)

    implementation(libs.activity.compose)
    implementation(libs.material)
    implementation(libs.preference)
    implementation(libs.datastore.preferences)
    implementation(libs.androidx.browser)

    // Jetpack Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui.tooling)
    implementation(libs.androidx.compose.material3)
    implementation(libs.compose.material.icon.core)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.lifecycle.viewmodel.navigation3)
    implementation(libs.kotlinx.serialization.core)

    // Room

    // Dagger
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // Retrofit
    implementation(libs.retrofit.core)
    implementation(libs.coroutines.adapter)
    implementation(libs.retrofit.moshi)
    implementation(libs.okhttp.interceptor)
    implementation(libs.moshi)

    // Showkase
    debugImplementation(libs.showkase)
    implementation(libs.showkase.annotation)
    kspDebug(libs.showkase.processor)

    implementation(libs.timber)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.ui.test.junit4)
    testImplementation(libs.espresso.core)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.mockk)
    testImplementation(libs.mockwebserver)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.rule)
    debugImplementation(libs.androidx.ui.test.manifest)

    implementation(project(":feature:reward"))
    implementation(project(":common:kvs"))

    implementation(project(":feature:todo"))
    implementation(project(":feature:setting"))
    implementation(project(":feature:auth"))
    implementation(project(":data:todo"))
    implementation(project(":data:ticket"))
    implementation(project(":common:ui"))
    implementation(project(":domain:reward"))
    implementation(project(":data:reward"))
    implementation(project(":data:todoist"))
    implementation(project(":application:reward"))
    implementation(project(":application:todo"))
    implementation(project(":domain:todo"))
}


// TODO: Move to convention plugin
roborazzi {
    outputDir.set(file("screenshots"))
}

