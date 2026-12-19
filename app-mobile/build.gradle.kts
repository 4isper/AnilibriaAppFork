import java.text.SimpleDateFormat
import java.util.Date
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

fun getDateTime(): String {
    val df = SimpleDateFormat("dd MMMMM yyyy")
    return "${df.format(Date())} г."
}

val localProperties = Properties().apply {
    rootProject.file("local.properties")
        .takeIf { it.isFile }
        ?.inputStream()
        ?.use { load(it) }
}
val releaseSigningProperties = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
val hasReleaseSigningConfig = releaseSigningProperties.all {
    !localProperties.getProperty(it).isNullOrBlank()
}

android {
    namespace = "ru.radiationx.anilibria"

    compileSdk = libs.versions.app.compile.sdk.version.get().toInt()
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.m4isper.aniliberty"
        minSdk = libs.versions.app.min.sdk.version.get().toInt()
        targetSdk = libs.versions.app.target.sdk.version.get().toInt()
        versionCode = libs.versions.mobile.version.code.get().toInt()
        versionName = libs.versions.mobile.version.name.get()
        buildConfigField("String", "BUILD_DATE", "\"${getDateTime()}\"")
        vectorDrawables.useSupportLibrary = true
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    androidResources {
        localeFilters += listOf("ru")
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
        compose = true
    }

    signingConfigs {
        if (hasReleaseSigningConfig) {
            create("release") {
                storeFile = file(localProperties.getProperty("storeFile"))
                storePassword = localProperties.getProperty("storePassword")
                keyAlias = localProperties.getProperty("keyAlias")
                keyPassword = localProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    flavorDimensions += listOf("type")
    productFlavors {
        create("app") {
            dimension = "type"
        }

        create("rustore") {
            dimension = "type"
            versionName = "${libs.versions.mobile.version.name.get()}-rustore"
        }

        create("store") {
            dimension = "type"
            applicationId = "com.m4isper.aniliberty.lite"
            versionName = "${libs.versions.mobile.version.name.get()}-lite"
        }
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val inputApkName = buildString {
            append("${project.name}-")
            variant.productFlavors.forEach { (dimension, flavor) ->
                append("${flavor}-")
            }
            variant.buildType?.also { append(it) }
            append(".apk")
        }
        val inputApkPath = buildString {
            append("outputs/apk/")
            variant.flavorName?.also { append("$it/") }
            variant.buildType?.also { append("$it/") }
            append(inputApkName)
        }
        val inputPath = project.layout.buildDirectory.file(inputApkPath).get().asFile

        val appName = "AniLiberty"
        val versionName = variant.outputs[0].versionName.get()
        val outputApkName = "${appName}_v${versionName}.apk"

        val buildName = variant.name.capitalize()
        tasks.register<Copy>("copy${buildName}Apk") {
            description = "Copies $buildName APK to another folder"
            group = "custom"
            from(inputPath) {
                rename { outputApkName }
            }
            into("${rootProject.rootDir}/release-apks/")
            dependsOn(tasks.named("assemble$buildName"))
        }
    }
}

kotlin {
    jvmToolchain(libs.versions.jvm.toolchain.version.get().toInt())
}

dependencies {
    implementation(libs.kotlin.stdlib)
    implementation(libs.androidx.constraintlayout)

    implementation(project(":data"))
    implementation(project(":shared-android-ktx"))
    implementation(project(":shared-app"))
    implementation(project(":media-mobile"))
    implementation(project(":taiwa"))
    implementation(project(":envoy"))

    implementation(libs.androidx.activity)
    implementation(libs.androidx.appcompat)
    implementation(libs.google.material)
    implementation(libs.androidx.cardview)
    implementation(libs.androidx.swiperefreshlayout)
    implementation(libs.androidx.preference)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.kotlin.coroutines.core)

    implementation(libs.cicerone)

    implementation(project(":searchbar"))

    implementation(libs.google.flexbox)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.session)

    implementation(libs.minitemplator)

    implementation(libs.adapterdelegates)

    implementation(libs.mintpermissions)
    implementation(libs.mintpermissions.flows)

    implementation(libs.materialprogressbar)


    implementation(libs.androidnetworktools)



    implementation(libs.viewbindingpropertydelegate)

    implementation(libs.koin.android)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.lifecycle.runtime.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.koin.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
