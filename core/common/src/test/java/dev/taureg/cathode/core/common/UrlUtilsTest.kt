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

import io.kotest.matchers.shouldBe
import org.junit.Test

class UrlUtilsTest {

    @Test
    fun `empty and blank inputs return empty string`() {
        UrlUtils.normalizeInstanceUrl("") shouldBe ""
        UrlUtils.normalizeInstanceUrl("   ") shouldBe ""
    }

    @Test
    fun `standard domain without scheme adds https prefix and strips trailing slash`() {
        UrlUtils.normalizeInstanceUrl("peertube.tv") shouldBe "https://peertube.tv"
        UrlUtils.normalizeInstanceUrl("peertube.tv/") shouldBe "https://peertube.tv"
        UrlUtils.normalizeInstanceUrl("  peertube.tv///  ") shouldBe "https://peertube.tv"
    }

    @Test
    fun `standard domain with port without scheme adds https prefix`() {
        UrlUtils.normalizeInstanceUrl("peertube.tv:8443") shouldBe "https://peertube.tv:8443"
        UrlUtils.normalizeInstanceUrl("peertube.tv:8443/") shouldBe "https://peertube.tv:8443"
    }

    @Test
    fun `urls with existing scheme preserve scheme and strip trailing slash`() {
        UrlUtils.normalizeInstanceUrl("https://framatube.org/") shouldBe "https://framatube.org"
        UrlUtils.normalizeInstanceUrl("http://local.peertube.org:9000/") shouldBe "http://local.peertube.org:9000"
    }

    @Test
    fun `onion domain without scheme defaults to http`() {
        val onion = "vww6ybal4bd7szmgncyruucpgfkqahzddi37ktceo3ah7ngmcopnpyyd.onion"
        UrlUtils.normalizeInstanceUrl(onion) shouldBe "http://$onion"
        UrlUtils.normalizeInstanceUrl("$onion/") shouldBe "http://$onion"
    }

    @Test
    fun `onion domain with port without scheme defaults to http`() {
        val onionWithPort = "testinstance.onion:8080"
        UrlUtils.normalizeInstanceUrl(onionWithPort) shouldBe "http://$onionWithPort"
    }

    @Test
    fun `i2p domain without scheme defaults to http`() {
        UrlUtils.normalizeInstanceUrl("peertube.i2p") shouldBe "http://peertube.i2p"
    }

    @Test
    fun `isValidInstanceUrl validates clearnet darknet and invalid urls`() {
        UrlUtils.isValidInstanceUrl("https://peertube.example.com") shouldBe true
        UrlUtils.isValidInstanceUrl("example.onion") shouldBe true
        UrlUtils.isValidInstanceUrl("example.i2p") shouldBe true
        UrlUtils.isValidInstanceUrl("bad-url") shouldBe false
        UrlUtils.isValidInstanceUrl("javascript:alert(1)") shouldBe false
        UrlUtils.isValidInstanceUrl("   ") shouldBe false
    }
}
