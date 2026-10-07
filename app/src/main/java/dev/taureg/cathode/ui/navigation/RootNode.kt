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

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bumble.appyx.core.composable.Children
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import com.bumble.appyx.core.node.ParentNode
import com.bumble.appyx.navmodel.backstack.BackStack
import com.bumble.appyx.navmodel.backstack.activeElement
import com.bumble.appyx.navmodel.backstack.operation.singleTop
import com.bumble.appyx.navmodel.backstack.transitionhandler.rememberBackstackFader
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.components.AnimatedNavigationBar
import dev.taureg.cathode.core.designsystem.components.AnimatedNavTabItem
import dev.taureg.cathode.core.designsystem.components.BallAnimationType

private tailrec fun Context.findActivityOrNull(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}

/**
 * Root navigation node for Cathode using Appyx BackStack.
 * Delegates node resolution to [RootNodeResolver].
 * Hosts the persistent [AnimatedNavigationBar] across all destinations.
 */
class RootNode(
    buildContext: BuildContext,
    private val backStack: BackStack<NavTarget> = BackStack(
        initialElement = NavTarget.Initialization,
        savedStateMap = buildContext.savedStateMap,
    ),
    private val resolver: RootNodeResolver = DefaultRootNodeResolver(backStack),
) : ParentNode<NavTarget>(
    buildContext = buildContext,
    navModel = backStack,
) {

    override fun resolve(
        navTarget: NavTarget,
        buildContext: BuildContext,
    ): Node = resolver.resolve(navTarget, buildContext)

    @Composable
    override fun View(modifier: Modifier) {
        val backStackElements by backStack.elements.collectAsStateWithLifecycle()
        val currentNavTarget = backStackElements.activeElement

        val homeTitle = stringResource(R.string.nav_home)
        val searchTitle = stringResource(R.string.action_search)
        val subscriptionsTitle = stringResource(R.string.subscriptions_title)
        val playlistsTitle = stringResource(R.string.playlists_title)
        val settingsTitle = stringResource(R.string.settings_title)

        val navItems = remember(homeTitle, searchTitle, subscriptionsTitle, playlistsTitle, settingsTitle) {
            listOf(
                AnimatedNavTabItem(
                    icon = Icons.Default.Home,
                    title = homeTitle,
                    testTag = "bottom_nav_home",
                ),
                AnimatedNavTabItem(
                    icon = Icons.Default.Search,
                    title = searchTitle,
                    testTag = "bottom_nav_search",
                ),
                AnimatedNavTabItem(
                    icon = Icons.Default.Subscriptions,
                    title = subscriptionsTitle,
                    testTag = "bottom_nav_subscriptions",
                ),
                AnimatedNavTabItem(
                    icon = Icons.AutoMirrored.Filled.List,
                    title = playlistsTitle,
                    testTag = "bottom_nav_playlists",
                ),
                AnimatedNavTabItem(
                    icon = Icons.Default.Settings,
                    title = settingsTitle,
                    testTag = "bottom_nav_settings",
                ),
            )
        }

        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val context = LocalContext.current
        val activity = remember(context) { context.findActivityOrNull() }
        val isInPip = activity?.isInPictureInPictureMode == true

        val showBottomBar = currentNavTarget != null &&
            !isLandscape &&
            !isInPip &&
            currentNavTarget !is NavTarget.Initialization &&
            currentNavTarget !is NavTarget.Setup &&
            currentNavTarget !is NavTarget.VideoDetails

        var lastSelectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
        val targetTabIndex = when (currentNavTarget) {
            is NavTarget.VideoList -> 0
            is NavTarget.Search -> 1
            is NavTarget.Subscriptions -> 2
            is NavTarget.Playlists, is NavTarget.PlaylistDetail, is NavTarget.WatchHistory -> 3
            is NavTarget.Settings, is NavTarget.Login -> 4
            else -> null
        }

        LaunchedEffect(targetTabIndex) {
            if (targetTabIndex != null) {
                lastSelectedTabIndex = targetTabIndex
            }
        }

        val selectedIndex = targetTabIndex ?: lastSelectedTabIndex

        Scaffold(
            modifier = modifier.fillMaxSize(),
            bottomBar = {
                if (showBottomBar) {
                    AnimatedNavigationBar(
                        selectedIndex = selectedIndex,
                        onSelectIndex = { index ->
                            when (index) {
                                0 -> backStack.singleTop(NavTarget.VideoList)
                                1 -> backStack.singleTop(NavTarget.Search)
                                2 -> backStack.singleTop(NavTarget.Subscriptions)
                                3 -> backStack.singleTop(NavTarget.Playlists)
                                4 -> backStack.singleTop(NavTarget.Settings)
                            }
                        },
                        items = navItems,
                        ballAnimationType = BallAnimationType.PARABOLIC,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            },
        ) { paddingValues ->
            Children(
                navModel = backStack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = paddingValues.calculateBottomPadding()),
                transitionHandler = rememberBackstackFader(),
            )
        }
    }
}
