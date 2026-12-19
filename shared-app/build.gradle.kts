plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "ru.radiationx.shared_app"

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
    implementation(libs.kotlin.stdlib)

    implementation(project(":data"))
    implementation(libs.koin.core)
    implementation(project(":shared-android-ktx"))
    implementation(libs.androidx.appcompat)
    implementation(libs.coil)
    implementation(libs.coil.network.okhttp)


    implementation(libs.cicerone)

}
