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
import dev.taureg.cathode.feature.channel.ChannelNode
import dev.taureg.cathode.feature.channel.subscriptions.SubscriptionsNode
import dev.taureg.cathode.feature.initialization.InitializationNode
import dev.taureg.cathode.feature.playlists.PlaylistDetailNode
import dev.taureg.cathode.feature.playlists.PlaylistsNode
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RootNodeTest {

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
    fun `resolve returns correct Node for all NavTarget instances`() {
        val rootContext = BuildContext.root(null)
        val rootNode = RootNode(buildContext = rootContext)

        val initNode = rootNode.resolve(NavTarget.Initialization, rootContext)
        assertTrue(initNode is InitializationNode)

        val setupNode = rootNode.resolve(NavTarget.Setup, rootContext)
        assertTrue(setupNode is SetupNode)

        val videoListNode = rootNode.resolve(NavTarget.VideoList, rootContext)
        assertTrue(videoListNode is VideoListNode)

        val searchNode = rootNode.resolve(NavTarget.Search, rootContext)
        assertTrue(searchNode is SearchNode)

        val videoDetailNode = rootNode.resolve(NavTarget.VideoDetails("uuid-123", 1L), rootContext)
        assertTrue(videoDetailNode is VideoDetailNode)

        val settingsNode = rootNode.resolve(NavTarget.Settings, rootContext)
        assertTrue(settingsNode is SettingsNode)

        val loginNode = rootNode.resolve(NavTarget.Login, rootContext)
        assertTrue(loginNode is LoginNode)

        val playlistsNode = rootNode.resolve(NavTarget.Playlists, rootContext)
        assertTrue(playlistsNode is PlaylistsNode)

        val playlistDetailNode = rootNode.resolve(NavTarget.PlaylistDetail(42L), rootContext)
        assertTrue(playlistDetailNode is PlaylistDetailNode)

        val channelNode = rootNode.resolve(NavTarget.ChannelDetails("peertube"), rootContext)
        assertTrue(channelNode is ChannelNode)

        val subscriptionsNode = rootNode.resolve(NavTarget.Subscriptions, rootContext)
        assertTrue(subscriptionsNode is SubscriptionsNode)
    }
}
