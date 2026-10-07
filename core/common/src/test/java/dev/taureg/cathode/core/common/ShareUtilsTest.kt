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

package dev.taureg.cathode.core.common

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShareUtilsTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `createShareIntent creates valid ACTION_SEND intent with title and url`() {
        val intent = ShareUtils.createShareIntent(
            title = "Test Video",
            uuid = "1234-5678",
            baseUrl = "https://peertube.example.com/",
        )

        intent.action shouldBe Intent.ACTION_SEND
        intent.type shouldBe "text/plain"
        intent.getStringExtra(Intent.EXTRA_SUBJECT) shouldBe "Test Video"
        intent.getStringExtra(Intent.EXTRA_TEXT) shouldBe "Test Video\nhttps://peertube.example.com/w/1234-5678"
    }

    @Test
    fun `createShareIntent without title creates intent with only url`() {
        val intent = ShareUtils.createShareIntent(
            title = null,
            uuid = "1234-5678",
            baseUrl = "https://peertube.example.com",
        )

        intent.action shouldBe Intent.ACTION_SEND
        intent.type shouldBe "text/plain"
        intent.getStringExtra(Intent.EXTRA_SUBJECT) shouldBe null
        intent.getStringExtra(Intent.EXTRA_TEXT) shouldBe "https://peertube.example.com/w/1234-5678"
    }

    @Test
    fun `createShareIntent normalizes base url without scheme`() {
        val intent = ShareUtils.createShareIntent(
            title = "Scheme Test",
            uuid = "vid-scheme-1",
            baseUrl = "peertube.tv",
        )

        intent.getStringExtra(Intent.EXTRA_TEXT) shouldBe "Scheme Test\nhttps://peertube.tv/w/vid-scheme-1"
    }

    @Test
    fun `shareVideo launches chooser intent on non-activity context with NEW_TASK flag`() {
        val title = "Cool PeerTube Clip"
        val uuid = "uuid-999"

        ShareUtils.shareVideo(
            context = context,
            title = title,
            uuid = uuid,
        )

        val shadowApp = shadowOf(ApplicationProvider.getApplicationContext<Application>())
        val startedIntent = shadowApp.nextStartedActivity
        startedIntent.shouldNotBeNull()

        startedIntent.action shouldBe Intent.ACTION_CHOOSER
        (startedIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) shouldBe Intent.FLAG_ACTIVITY_NEW_TASK
        startedIntent.getStringExtra(Intent.EXTRA_TITLE) shouldBe title

        val extraIntent = IntentCompat.getParcelableExtra(
            startedIntent,
            Intent.EXTRA_INTENT,
            Intent::class.java,
        )
        extraIntent.shouldNotBeNull()
        extraIntent.action shouldBe Intent.ACTION_SEND
        extraIntent.type shouldBe "text/plain"

        val expectedBase = AppConstants.BASE_URL.trimEnd('/')
        extraIntent.getStringExtra(Intent.EXTRA_TEXT) shouldBe "$title\n$expectedBase/w/$uuid"
    }
}
