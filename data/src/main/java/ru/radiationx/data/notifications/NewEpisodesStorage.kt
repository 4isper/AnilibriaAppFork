package ru.radiationx.data.notifications

import android.content.SharedPreferences
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import ru.radiationx.data.DataPreferences
import javax.inject.Inject

/**
 * Хранит момент последней проверки каждой серии, о которой уже уведомляли.
 * Ключ — id релиза, значение — release.torrentUpdate на момент проверки.
 */
class NewEpisodesStorage @Inject constructor(
    @DataPreferences private val preferences: SharedPreferences,
    private val moshi: Moshi,
) {

    companion object {
        private const val KEY_LAST_SEEN = "notifications.new_episodes.last_seen"
    }

    private val adapter by lazy {
        val type = Types.newParameterizedType(
            Map::class.java,
            String::class.java,
            Integer::class.java
        )
        moshi.adapter<Map<String, Int>>(type)
    }

    fun getLastSeen(): Map<String, Int> {
        val raw = preferences.getString(KEY_LAST_SEEN, null) ?: return emptyMap()
        return runCatching { adapter.fromJson(raw) }.getOrNull().orEmpty()
    }

    fun saveLastSeen(values: Map<String, Int>) {
        preferences
            .edit()
            .putString(KEY_LAST_SEEN, adapter.toJson(values))
            .apply()
    }
}
