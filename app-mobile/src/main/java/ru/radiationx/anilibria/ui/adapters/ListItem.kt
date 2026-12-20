package ru.radiationx.anilibria.ui.adapters

import ru.radiationx.anilibria.model.DonationCardItemState
import ru.radiationx.anilibria.model.FeedItemState
import ru.radiationx.anilibria.model.ReleaseItemState
import ru.radiationx.anilibria.model.ScheduleItemState
import ru.radiationx.anilibria.model.SocialAuthItemState
import ru.radiationx.anilibria.model.SuggestionItemState
import ru.radiationx.anilibria.model.SuggestionLocalItemState
import ru.radiationx.anilibria.model.YoutubeItemState
import ru.radiationx.anilibria.ui.activities.main.MainActivity
import ru.radiationx.anilibria.ui.adapters.release.detail.EpisodeControlPlace
import ru.radiationx.anilibria.ui.fragments.feed.FeedAppWarning
import ru.radiationx.anilibria.ui.fragments.other.OtherMenuItemState
import ru.radiationx.anilibria.ui.fragments.other.ProfileItemState
import ru.radiationx.anilibria.ui.fragments.release.details.EpisodesTabState
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseBlockedInfoState
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseDetailModifiersState
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseEpisodeItemState
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseEpisodesControlState
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseInfoState
import ru.radiationx.anilibria.ui.fragments.release.details.ReleaseTorrentItemState
import ru.radiationx.data.entity.domain.release.Episode

open class ListItem(private val idData: Any?) {

    open fun getItemId(): Long {
        return generateIdentifier(this::class.java, idData)
    }

    open fun getItemHash(): Int {
        return hashCode()
    }

    open fun getPayloadBy(oldItem: ListItem): Any? {
        return null
    }

    private fun generateIdentifier(vararg obj: Any?): Long {
        var identifier = 0L
        obj.forEach {
            if (it != null) {
                identifier = identifier * 31 + it.hashCode()
            }
        }
        return identifier
    }
}

/* Other screen*/

enum class ShadowDirection {
    Top, Bottom, Double
}


/* Common */

data class BottomTabListItem(
    val item: MainActivity.Tab,
    val selected: Boolean,
) : ListItem(item.screen.screenKey)

data class PlaceholderListItem(
    val icRes: Int,
    val titleRes: Int,
    val descRes: Int,
) : ListItem(titleRes)

/* Releases list screen */



/* Release detail screen */

data class ReleaseEpisodeListItem(
    val state: ReleaseEpisodeItemState,
    val isEven: Boolean,
) : ListItem("${state.id}")

data class ReleaseEpisodeControlItem(
    val state: ReleaseEpisodesControlState,
    val place: EpisodeControlPlace,
) : ListItem(place)

data class ReleaseEpisodesHeadListItem(
    val id: Any,
    val tabs: List<EpisodesTabState>,
    val selectedTag: String?,
) : ListItem(id)

data class ReleaseHeadListItem(
    val id: Any,
    val item: ReleaseInfoState,
    val modifiers: ReleaseDetailModifiersState,
) : ListItem(id)


/* Search screen */





data class FeedSectionListItem(
    val tag: String,
    val title: String,
    val route: String? = null,
    val routeIconRes: Int? = null,
    val hasBg: Boolean = false,
    val center: Boolean = false,
) : ListItem(tag)

data class FeedListItem(val item: FeedItemState) :
    ListItem("${item.id}")



/* Player */
data class PlaylistEpisodeListItem(
    val episode: Episode,
    val isPlaying: Boolean,
) : ListItem(episode.id)