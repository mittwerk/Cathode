/*
 * Copyright (c) 2026 mittwerk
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

import android.os.Looper
import androidx.arch.core.executor.ArchTaskExecutor
import androidx.arch.core.executor.TaskExecutor
import com.bumble.appyx.core.modality.BuildContext
import com.bumble.appyx.core.node.Node
import com.bumble.appyx.navmodel.backstack.BackStack
import dev.taureg.cathode.feature.channel.ChannelNode
import dev.taureg.cathode.feature.channel.subscriptions.SubscriptionsNode
import dev.taureg.cathode.feature.initialization.InitializationNode
import dev.taureg.cathode.feature.playlists.PlaylistDetailNode
import dev.taureg.cathode.feature.playlists.PlaylistsNode
import dev.taureg.cathode.feature.playlists.WatchHistoryNode
import dev.taureg.cathode.feature.search.SearchNode
import dev.taureg.cathode.feature.settings.SettingsNode
import dev.taureg.cathode.feature.settings.login.LoginNode
import dev.taureg.cathode.feature.setup.SetupNode
import dev.taureg.cathode.feature.videodetails.VideoDetailNode
import dev.taureg.cathode.feature.videolist.VideoListNode
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RootNodeResolverTest {

    private val testDispatcher = kotlinx.coroutines.test.UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        kotlinx.coroutines.Dispatchers.setMain(testDispatcher)

        ArchTaskExecutor.getInstance().setDelegate(object : TaskExecutor() {
            override fun executeOnDiskIO(runnable: Runnable) = runnable.run()
            override fun postToMainThread(runnable: Runnable) = runnable.run()
            override fun isMainThread(): Boolean = true
        })

        mockkStatic(Looper::class)
        val mockLooper = mockk<Looper>(relaxed = true)
        every { Looper.getMainLooper() } returns mockLooper
        every { Looper.myLooper() } returns mockLooper
    }

    @After
    fun tearDown() {
        ArchTaskExecutor.getInstance().setDelegate(null)
        kotlinx.coroutines.Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `DefaultRootNodeResolver resolves all NavTarget types correctly`() {
        val rootContext = BuildContext.root(null)
        val backStack = BackStack<NavTarget>(initialElement = NavTarget.Initialization, savedStateMap = null)
        val resolver = DefaultRootNodeResolver(backStack = backStack)

        assertTrue(resolver.resolve(NavTarget.Initialization, rootContext) is InitializationNode)
        assertTrue(resolver.resolve(NavTarget.Setup, rootContext) is SetupNode)
        assertTrue(resolver.resolve(NavTarget.VideoList, rootContext) is VideoListNode)
        assertTrue(resolver.resolve(NavTarget.Search, rootContext) is SearchNode)
        assertTrue(resolver.resolve(NavTarget.VideoDetails("uuid-123", 1L), rootContext) is VideoDetailNode)
        assertTrue(resolver.resolve(NavTarget.Settings, rootContext) is SettingsNode)
        assertTrue(resolver.resolve(NavTarget.Login, rootContext) is LoginNode)
        assertTrue(resolver.resolve(NavTarget.Playlists, rootContext) is PlaylistsNode)
        assertTrue(resolver.resolve(NavTarget.PlaylistDetail(42L), rootContext) is PlaylistDetailNode)
        assertTrue(resolver.resolve(NavTarget.ChannelDetails("peertube"), rootContext) is ChannelNode)
        assertTrue(resolver.resolve(NavTarget.Subscriptions, rootContext) is SubscriptionsNode)
        assertTrue(resolver.resolve(NavTarget.WatchHistory, rootContext) is WatchHistoryNode)
    }

    @Test
    fun `RootNode delegates resolve to custom RootNodeResolver`() {
        val rootContext = BuildContext.root(null)
        val mockResolver = mockk<RootNodeResolver>()
        val mockNode = mockk<Node>()
        every { mockResolver.resolve(NavTarget.Initialization, rootContext) } returns mockNode

        val rootNode = RootNode(
            buildContext = rootContext,
            resolver = mockResolver,
        )

        val resolved = rootNode.resolve(NavTarget.Initialization, rootContext)
        assertEquals(mockNode, resolved)
        verify { mockResolver.resolve(NavTarget.Initialization, rootContext) }
    }
}
