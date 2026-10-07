/*
 * Copyright (c) 2025-2026 mittwerk
 *
 * This program is free software: you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software Foundation,
 * either version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.
 * If not, see <https://www.gnu.org/licenses/>.
 */

package dev.taureg.cathode.ui.navigation

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Destinations for Appyx backstack navigation in Cathode.
 */
sealed class NavTarget : Parcelable {
    @Parcelize
    data object Initialization : NavTarget()

    @Parcelize
    data object Setup : NavTarget()

    @Parcelize
    data object VideoList : NavTarget()

    @Parcelize
    data object Search : NavTarget()

    @Parcelize
    data object Playlists : NavTarget()

    @Parcelize
    data object WatchHistory : NavTarget()

    @Parcelize
    data object Subscriptions : NavTarget()

    @Parcelize
    data object Settings : NavTarget()

    @Parcelize
    data object Login : NavTarget()

    @Parcelize
    data class PlaylistDetail(val playlistId: Long) : NavTarget()

    @Parcelize
    data class VideoDetails(
        val uuid: String,
        val playlistId: Long? = null,
    ) : NavTarget()

    @Parcelize
    data class ChannelDetails(val channelHandle: String) : NavTarget()
}
