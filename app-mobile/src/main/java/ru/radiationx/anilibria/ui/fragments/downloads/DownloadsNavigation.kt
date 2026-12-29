package ru.radiationx.anilibria.ui.fragments.downloads

import ru.radiationx.anilibria.navigation.AppRoute
import ru.radiationx.anilibria.navigation.KodikTitleRoute
import ru.radiationx.anilibria.navigation.ReleaseRoute

/**
 * Маршрут карточки тайтла для шапки группы «Загрузок»:
 * - AniLiberty-релиз (положительный id) открывается по id;
 * - Kodik-тайтл — по сохранённым в записи параметрам его карточки.
 * null — открывать нечего (Kodik-загрузки, сделанные до сохранения параметров).
 */
fun DownloadsGroup.toTitleRoute(): AppRoute? {
    if (releaseId.id > 0) return ReleaseRoute(id = releaseId.id)
    val kodik = items.firstNotNullOfOrNull { it.kodikTitle } ?: return null
    val hasQuery = !kodik.id.isNullOrBlank() ||
        !kodik.shikimoriId.isNullOrBlank() ||
        !kodik.kinopoiskId.isNullOrBlank() ||
        !kodik.titleOrig.isNullOrBlank()
    if (!hasQuery) return null
    return KodikTitleRoute(
        id = kodik.id,
        shikimoriId = kodik.shikimoriId,
        kinopoiskId = kodik.kinopoiskId,
        titleOrig = kodik.titleOrig,
        year = kodik.year,
        title = kodik.title?.takeIf { it.isNotBlank() } ?: title,
    )
}
