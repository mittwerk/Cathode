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

package dev.taureg.cathode.core.designsystem.core

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.taureg.cathode.core.designsystem.R
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UiTextTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `DynamicString asString returns exact text`() {
        val uiText = UiText.DynamicString("Antigravity Dynamic Text")
        uiText.asString(context) shouldBe "Antigravity Dynamic Text"
    }

    @Test
    fun `StringResource asString returns resolved Android string`() {
        val uiText = UiText.StringResource(R.string.tor_status_connected)
        val expected = context.getString(R.string.tor_status_connected)
        uiText.asString(context) shouldBe expected
    }

    @Test
    fun `StringResource with format arguments formats string correctly`() {
        val uiText = UiText.StringResource(R.string.playlists_video_count, 5)
        val expected = context.getString(R.string.playlists_video_count, 5)
        uiText.asString(context) shouldBe expected
    }

    @Test
    fun `StringResource equals and hashCode handle vararg arguments properly`() {
        val res1 = UiText.StringResource(R.string.playlists_video_count, 10)
        val res2 = UiText.StringResource(R.string.playlists_video_count, 10)
        val res3 = UiText.StringResource(R.string.playlists_video_count, 20)
        val res4 = UiText.StringResource(R.string.tor_status_connected)

        res1 shouldBe res2
        res1.hashCode() shouldBe res2.hashCode()

        res1 shouldNotBe res3
        res1 shouldNotBe res4
    }
}
