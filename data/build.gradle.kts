import org.gradle.testing.jacoco.tasks.JacocoReport
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.parcelize)
    jacoco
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
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.json)
}

jacoco {
    toolVersion = libs.versions.jacoco.get()
}

// Покрытие JVM unit-тестов: ./gradlew :data:jacocoTestReport
tasks.register<JacocoReport>("jacocoTestReport") {
    group = "verification"
    description = "JVM unit-test coverage report (JaCoCo XML + HTML)"
    dependsOn("testDebugUnitTest")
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
            layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"),
            layout.buildDirectory.dir("tmp/kotlin-classes/debug"),
            layout.buildDirectory.dir("intermediates/javac/debug/compileDebugJavaWithJavac/classes"),
        ).asFileTree.matching { exclude(coverageExcludes) }
    )
    executionData.setFrom(layout.buildDirectory.file("jacoco/testDebugUnitTest.exec"))
}
