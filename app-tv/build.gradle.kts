import org.gradle.testing.jacoco.tasks.JacocoReport
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    jacoco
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

// Имя приложения в именах собранных APK — константой (как в ContactsApp).
val appFileName = "AniLiberty_TV"
val appVersionName = libs.versions.tv.version.name.get()

fun git(vararg args: String): String =
    providers.exec {
        workingDir(rootProject.rootDir)
        commandLine("git", *args)
    }.standardOutput.asText.get().trim()

val commitCount = git("rev-list", "--count", "HEAD").toInt()
val commitHash = git("rev-parse", "--short", "HEAD")

android {
    namespace = "ru.radiationx.anilibria"

    compileSdk = libs.versions.app.compile.sdk.version.get().toInt()
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.m4isper.aniliberty.tv"
        minSdk = libs.versions.tv.min.sdk.version.get().toInt()
        targetSdk = libs.versions.app.target.sdk.version.get().toInt()
        versionCode = libs.versions.tv.version.code.get().toInt()
        versionName = libs.versions.tv.version.name.get()
        buildConfigField("String", "BUILD_DATE", "\"${getDateTime()}\"")
    }

    buildFeatures {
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
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = false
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
            versionName = "${libs.versions.tv.version.name.get()}-rustore"
        }
    }
}

// Имя APK: AniLiberty_TV-<variant>-<versionName>-<commitCount>-<commitHash>.apk —
// вариант, версия и коммит видны без открывания build/outputs.
androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            val apkName = "$appFileName-${variant.name}-$appVersionName-$commitCount-$commitHash.apk"
            output.outputFileName.set(apkName)

            if (variant.buildType == "release") {
                val buildName = variant.name.replaceFirstChar { it.uppercase() }
                val inputPath = project.layout.buildDirectory
                    .file("outputs/apk/${variant.flavorName}/${variant.buildType}/$apkName")
                    .get()
                    .asFile
                tasks.register<Copy>("copy${buildName}Apk") {
                    description = "Copies $buildName APK to another folder"
                    group = "custom"
                    from(inputPath) {
                        rename { apkName }
                    }
                    into("${rootProject.rootDir}/release-apks/")
                    dependsOn(tasks.named("assemble$buildName"))
                }
            }
        }
    }
}

kotlin {
    jvmToolchain(libs.versions.jvm.toolchain.version.get().toInt())
}

dependencies {
    implementation(libs.kotlin.stdlib)

    implementation(project(":data"))
    implementation(project(":shared-android-ktx"))
    implementation(project(":shared-app"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.google.material)
    implementation(libs.androidx.palette)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.exoplayer.hls)
    implementation("androidx.media3:media3-ui:${libs.versions.media3.get()}")

    implementation(libs.mintpermissions)
    implementation(libs.mintpermissions.flows)

    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)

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
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
}

jacoco {
    toolVersion = libs.versions.jacoco.get()
}

// Покрытие JVM unit-тестов: ./gradlew :app-tv:jacocoTestReport
tasks.register<JacocoReport>("jacocoTestReport") {
    group = "verification"
    description = "JVM unit-test coverage report (JaCoCo XML + HTML)"
    dependsOn("testAppDebugUnitTest")
    reports {
        xml.required.set(true)
        html.required.set(true)
        xml.outputLocation.set(layout.buildDirectory.file("reports/jacoco/jacocoTestReport/jacocoTestReport.xml"))
        html.outputLocation.set(layout.buildDirectory.dir("reports/jacoco/jacocoTestReport/html"))
    }
    val coverageExcludes = listOf(
        "**/R.class",
        "**/R$*.class",
        "**/BuildConfig.*",
        "**/Manifest*.*",
        "**/*_Factory.*",
        "**/*_MembersInjector.*",
        "**/Dagger*.*",
        "**/di/**",
        "**/*ComposableSingletons*.*",
        "**/*\$\$serializer.*",
        "**/*JsonAdapter.*",
    )
    sourceDirectories.setFrom(files("src/main/java", "src/main/kotlin"))
    classDirectories.setFrom(
        files(
            layout.buildDirectory.dir("intermediates/built_in_kotlinc/appDebug/compileAppDebugKotlin/classes"),
            layout.buildDirectory.dir("tmp/kotlin-classes/appDebug"),
            layout.buildDirectory.dir("intermediates/javac/appDebug/compileAppDebugJavaWithJavac/classes"),
        ).asFileTree.matching { exclude(coverageExcludes) }
    )
    executionData.setFrom(layout.buildDirectory.file("jacoco/testAppDebugUnitTest.exec"))
}
