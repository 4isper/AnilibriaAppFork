plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.parcelize)
}

android {
    namespace = "ru.radiationx.data"

    compileSdk = libs.versions.app.compile.sdk.version.get().toInt()
    compileSdkMinor = 2

    defaultConfig {
        minSdk = libs.versions.tv.min.sdk.version.get().toInt()
    }
    lint {
        targetSdk = libs.versions.app.target.sdk.version.get().toInt()
    }
    testOptions {
        targetSdk = libs.versions.app.target.sdk.version.get().toInt()
    }
}

kotlin {
    jvmToolchain(libs.versions.jvm.toolchain.version.get().toInt())
}

dependencies {
    implementation(project(":shared-android-ktx"))

    api(platform(libs.okhttp.bom))
    api(libs.okhttp)
    api(libs.okhttp.logging.interceptor)
    api(libs.okhttp.urlconnection)

    implementation(libs.chucker)

    api(libs.kotlin.coroutines.core)

    implementation(libs.kotlin.stdlib)

    api(libs.minitemplator)

    api(libs.timber)

    api(libs.conscrypt.android)

    api(libs.moshi)
    api(libs.moshi.adapters)
    ksp(libs.moshi.compiler)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.datasource.okhttp)
    implementation(libs.media3.datasource.cronet)


    implementation(libs.androidnetworktools)

    implementation(libs.koin.core)
    implementation(libs.javax.inject)

    testImplementation(libs.junit)
}
