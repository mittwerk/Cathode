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

package dev.taureg.cathode.core.designsystem.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.taureg.cathode.core.designsystem.theme.CathodeTheme
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AnimatedNavigationBarTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val navItems =
        listOf(
            AnimatedNavTabItem(
                icon = Icons.Default.Home,
                title = "Home",
                testTag = "nav_tab_home",
            ),
            AnimatedNavTabItem(
                icon = Icons.Default.Subscriptions,
                title = "Subscriptions",
                testTag = "nav_tab_subscriptions",
            ),
            AnimatedNavTabItem(
                icon = Icons.AutoMirrored.Filled.List,
                title = "Playlists",
                testTag = "nav_tab_playlists",
            ),
            AnimatedNavTabItem(
                icon = Icons.Default.Settings,
                title = "Settings",
                testTag = "nav_tab_settings",
            ),
        )

    @Test
    fun `animatedNavigationBar renders all tabs and handles click selection`() {
        var selectedIndex = 0

        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                AnimatedNavigationBar(
                    selectedIndex = selectedIndex,
                    onSelectIndex = { selectedIndex = it },
                    items = navItems,
                )
            }
        }

        composeTestRule.onNodeWithTag("animated_navigation_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Home").assertIsDisplayed()
        composeTestRule.onNodeWithText("Subscriptions").assertIsDisplayed()
        composeTestRule.onNodeWithText("Playlists").assertIsDisplayed()
        composeTestRule.onNodeWithText("Settings").assertIsDisplayed()

        // Click subscriptions
        composeTestRule.onNodeWithTag("nav_tab_subscriptions").assertIsDisplayed().performClick()
        selectedIndex shouldBe 1

        // Click settings
        composeTestRule.onNodeWithTag("nav_tab_settings").assertIsDisplayed().performClick()
        selectedIndex shouldBe 3
    }

    @Test
    fun `calculateParabolicPosition correctly computes start, apex and landing points`() {
        val from = androidx.compose.ui.geometry.Offset(100f, 50f)
        val to = androidx.compose.ui.geometry.Offset(300f, 50f)
        val jumpHeightPx = 40f

        // Start (progress = 0)
        val start = calculateParabolicPosition(from, to, 0f, jumpHeightPx)
        start.x shouldBe 100f
        start.y shouldBe 50f

        // Apex (progress = 0.5)
        val apex = calculateParabolicPosition(from, to, 0.5f, jumpHeightPx)
        apex.x shouldBe 200f
        apex.y shouldBe (50f - jumpHeightPx) // 10f, peak elevation!

        // Landing (progress = 1.0)
        val landing = calculateParabolicPosition(from, to, 1f, jumpHeightPx)
        landing.x shouldBe 300f
        landing.y shouldBe 50f

        // Intermediate symmetry: t = 0.25 and t = 0.75 should have equal elevation
        val q1 = calculateParabolicPosition(from, to, 0.25f, jumpHeightPx)
        val q3 = calculateParabolicPosition(from, to, 0.75f, jumpHeightPx)
        q1.x shouldBe 150f
        q3.x shouldBe 250f
        q1.y shouldBe q3.y
        q1.y shouldBe (50f - 4f * jumpHeightPx * 0.25f * 0.75f) // 20f
    }

    @Test
    fun `animatedNavigationBar renders in droplet mode`() {
        composeTestRule.setContent {
            CathodeTheme(darkTheme = true, dynamicColor = false) {
                AnimatedNavigationBar(
                    selectedIndex = 2,
                    onSelectIndex = {},
                    items = navItems,
                    ballAnimationType = BallAnimationType.DROPLET,
                )
            }
        }

        composeTestRule.onNodeWithTag("animated_navigation_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Playlists").assertIsDisplayed()
    }
}
