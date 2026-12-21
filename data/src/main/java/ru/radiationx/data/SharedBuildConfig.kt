package ru.radiationx.data

interface SharedBuildConfig {
    val applicationName: String
    val applicationId: String
    val versionName: String
    val versionCode: Int
    val buildDate: String
    val debug: Boolean

    /** Токен Kodik API по умолчанию (из local.properties / BuildConfig); пустая строка — не задан. */
    val kodikToken: String
        get() = ""
}