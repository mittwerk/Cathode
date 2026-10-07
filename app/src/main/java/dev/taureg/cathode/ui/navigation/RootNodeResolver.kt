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

import androidx.compose.runtime.Composable
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import com.bumble.appyx.navmodel.backstack.BackStack
import com.bumble.appyx.navmodel.backstack.operation.pop
import com.bumble.appyx.navmodel.backstack.operation.push
import com.bumble.appyx.navmodel.backstack.operation.replace
import com.bumble.appyx.navmodel.backstack.operation.singleTop
import dev.taureg.cathode.feature.channel.ChannelNode
import dev.taureg.cathode.feature.channel.subscriptions.SubscriptionsNode
import dev.taureg.cathode.feature.initialization.InitializationNode
import dev.taureg.cathode.feature.playlists.PlaylistDetailNode
import dev.taureg.cathode.feature.playlists.PlaylistsNode
import dev.taureg.cathode.feature.playlists.WatchHistoryNode
import dev.taureg.cathode.feature.playlists.dialog.AddToPlaylistBottomSheet
import dev.taureg.cathode.feature.search.SearchNode
import dev.taureg.cathode.feature.settings.SettingsNode
import dev.taureg.cathode.feature.settings.login.LoginNode
import dev.taureg.cathode.feature.setup.SetupNode
import dev.taureg.cathode.feature.videodetails.VideoDetailNode
import dev.taureg.cathode.feature.videolist.VideoListNode

/**
 * Strategy interface for resolving a [NavTarget] into an Appyx [Node].
 */
interface RootNodeResolver {
    fun resolve(
        navTarget: NavTarget,
        buildContext: BuildContext,
    ): Node
}
    
/**
 * Default implementation of [RootNodeResolver] that wires backstack operations
 * and bottom sheet render callbacks to feature nodes.
 */
class DefaultRootNodeResolver(
    private val backStack: BackStack<NavTarget>,
    private val renderAddToPlaylistSheet: @Composable (String, () -> Unit) -> Unit = { videoUuid, onDismiss ->
        AddToPlaylistBottomSheet(
            videoUuid = videoUuid,
            onDismissRequest = onDismiss,
        )
    },
) : RootNodeResolver {

    override fun resolve(
        navTarget: NavTarget,
        buildContext: BuildContext,
    ): Node = when (navTarget) {
        is NavTarget.Initialization -> InitializationNode(
            buildContext = buildContext,
            onSetupRequired = { backStack.replace(NavTarget.Setup) },
            onReady = { backStack.replace(NavTarget.VideoList) },
            onOpenSettings = { backStack.push(NavTarget.Settings) },
        )

        is NavTarget.Setup -> SetupNode(
            buildContext = buildContext,
            onSetupComplete = { backStack.replace(NavTarget.Initialization) },
        )

        is NavTarget.VideoList -> VideoListNode(
            buildContext = buildContext,
            onVideoClick = { videoUuid -> backStack.push(NavTarget.VideoDetails(videoUuid)) },
            onSearchClick = { backStack.push(NavTarget.Search) },
            onSettingsClick = { backStack.singleTop(NavTarget.Settings) },
            onPlaylistsClick = { backStack.singleTop(NavTarget.Playlists) },
            onSubscriptionsClick = { backStack.singleTop(NavTarget.Subscriptions) },
            onChannelClick = { channelHandle -> backStack.push(NavTarget.ChannelDetails(channelHandle)) },
            addToPlaylistSheet = renderAddToPlaylistSheet,
        )

        is NavTarget.Search -> SearchNode(
            buildContext = buildContext,
            onVideoClick = { videoUuid -> backStack.push(NavTarget.VideoDetails(videoUuid)) },
            onNavigateUp = { backStack.pop() },
            onChannelClick = { channelHandle -> backStack.push(NavTarget.ChannelDetails(channelHandle)) },
            addToPlaylistSheet = renderAddToPlaylistSheet,
        )

        is NavTarget.VideoDetails -> VideoDetailNode(
            buildContext = buildContext,
            videoUuid = navTarget.uuid,
            playlistId = navTarget.playlistId,
            onNavigateUp = { backStack.pop() },
            onChannelClick = { channelHandle ->
                backStack.push(
                    NavTarget.ChannelDetails(
                        channelHandle
                    )
                )
            },
            onNavigateToLogin = { backStack.push(NavTarget.Login) },
            onSearchClick = { backStack.push(NavTarget.Search) },
            addToPlaylistSheet = renderAddToPlaylistSheet,
        )

        is NavTarget.ChannelDetails -> ChannelNode(
            buildContext = buildContext,
            channelHandle = navTarget.channelHandle,
            onNavigateUp = { backStack.pop() },
            onNavigateToVideo = { videoUuid -> backStack.push(NavTarget.VideoDetails(videoUuid)) },
            addToPlaylistSheet = renderAddToPlaylistSheet,
        )

        is NavTarget.Subscriptions -> SubscriptionsNode(
            buildContext = buildContext,
            onNavigateBack = null,
            onNavigateToVideo = { videoUuid -> backStack.push(NavTarget.VideoDetails(videoUuid)) },
            onNavigateToChannel = { channelHandle ->
                backStack.push(
                    NavTarget.ChannelDetails(
                        channelHandle
                    )
                )
            },
            addToPlaylistSheet = renderAddToPlaylistSheet,
        )

        is NavTarget.Playlists -> PlaylistsNode(
            buildContext = buildContext,
            onNavigateToPlaylist = { playlistId ->
                backStack.push(
                    NavTarget.PlaylistDetail(
                        playlistId
                    )
                )
            },
            onNavigateToHistory = { backStack.push(NavTarget.WatchHistory) },
            onNavigateToSubscriptions = { backStack.singleTop(NavTarget.Subscriptions) },
            onNavigateUp = null,
        )

        is NavTarget.PlaylistDetail -> PlaylistDetailNode(
            buildContext = buildContext,
            playlistId = navTarget.playlistId,
            onNavigateUp = { backStack.pop() },
            onNavigateToVideo = { videoUuid ->
                backStack.push(
                    NavTarget.VideoDetails(
                        uuid = videoUuid,
                        playlistId = navTarget.playlistId,
                    )
                )
            },
            onChannelClick = { channelHandle -> backStack.push(NavTarget.ChannelDetails(channelHandle)) },
            addToPlaylistSheet = renderAddToPlaylistSheet,
        )

        is NavTarget.WatchHistory -> WatchHistoryNode(
            buildContext = buildContext,
            onNavigateToVideo = { videoUuid -> backStack.push(NavTarget.VideoDetails(videoUuid)) },
            onNavigateUp = { backStack.pop() },
            addToPlaylistSheet = renderAddToPlaylistSheet,
        )

        is NavTarget.Settings -> SettingsNode(
            buildContext = buildContext,
            onNavigateUp = { backStack.pop() },
            onNavigateToLogin = { backStack.push(NavTarget.Login) },
        )

        is NavTarget.Login -> LoginNode(
            buildContext = buildContext,
            onNavigateUp = { backStack.pop() },
            onLoginSuccess = { backStack.pop() },
        )
    }
}
