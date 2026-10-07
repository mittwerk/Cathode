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

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class EnumExtTest {

    private enum class SampleEnum {
        ALPHA,
        BETA,
        GAMMA,
    }

    @Test
    fun `toEnumOrDefault returns matching enum constant when name matches exactly`() {
        "ALPHA".toEnumOrDefault(SampleEnum.GAMMA) shouldBe SampleEnum.ALPHA
        "BETA".toEnumOrDefault(SampleEnum.GAMMA) shouldBe SampleEnum.BETA
        "GAMMA".toEnumOrDefault(SampleEnum.ALPHA) shouldBe SampleEnum.GAMMA
    }

    @Test
    fun `toEnumOrDefault returns default when receiver is null`() {
        val nullStr: String? = null
        nullStr.toEnumOrDefault(SampleEnum.ALPHA) shouldBe SampleEnum.ALPHA
        nullStr.toEnumOrDefault(SampleEnum.BETA) shouldBe SampleEnum.BETA
    }

    @Test
    fun `toEnumOrDefault returns default when receiver is not a valid enum name`() {
        "UNKNOWN".toEnumOrDefault(SampleEnum.GAMMA) shouldBe SampleEnum.GAMMA
        "".toEnumOrDefault(SampleEnum.BETA) shouldBe SampleEnum.BETA
        "   ".toEnumOrDefault(SampleEnum.ALPHA) shouldBe SampleEnum.ALPHA
    }

    @Test
    fun `toEnumOrDefault is case sensitive by default and returns default for mismatched case`() {
        "alpha".toEnumOrDefault(SampleEnum.GAMMA, ignoreCase = false) shouldBe SampleEnum.GAMMA
        "Beta".toEnumOrDefault(SampleEnum.GAMMA, ignoreCase = false) shouldBe SampleEnum.GAMMA
    }

    @Test
    fun `toEnumOrDefault matches case-insensitively when ignoreCase is true`() {
        "alpha".toEnumOrDefault(SampleEnum.GAMMA, ignoreCase = true) shouldBe SampleEnum.ALPHA
        "bEtA".toEnumOrDefault(SampleEnum.GAMMA, ignoreCase = true) shouldBe SampleEnum.BETA
    }

    @Test
    fun `toEnumOrNull returns enum constant or null for invalid inputs`() {
        "ALPHA".toEnumOrNull<SampleEnum>() shouldBe SampleEnum.ALPHA
        "DELTA".toEnumOrNull<SampleEnum>().shouldBeNull()
        "".toEnumOrNull<SampleEnum>().shouldBeNull()
        val nullStr: String? = null
        nullStr.toEnumOrNull<SampleEnum>().shouldBeNull()
    }
}
