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

package dev.taureg.cathode.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeUtilsTest {

    @Test
    fun formatDurationMs_zeroAndNegative_returns0000() {
        assertEquals("00:00", TimeUtils.formatDurationMs(0L))
        assertEquals("00:00", TimeUtils.formatDurationMs(-5000L))
    }

    @Test
    fun formatDurationMs_underAnHour_returnsMinutesAndSeconds() {
        assertEquals("00:05", TimeUtils.formatDurationMs(5000L))
        assertEquals("01:30", TimeUtils.formatDurationMs(90000L))
        assertEquals("59:59", TimeUtils.formatDurationMs(3599000L))
    }

    @Test
    fun formatDurationMs_overAnHour_returnsHoursMinutesAndSeconds() {
        assertEquals("1:00:00", TimeUtils.formatDurationMs(3600000L))
        assertEquals("1:05:23", TimeUtils.formatDurationMs(3923000L))
        assertEquals("12:34:56", TimeUtils.formatDurationMs(45296000L))
    }

    @Test
    fun formatDurationSeconds_delegatesCorrectly() {
        assertEquals("0:00", TimeUtils.formatDurationSeconds(0))
        assertEquals("0:00", TimeUtils.formatDurationSeconds(-10))
        assertEquals("0:05", TimeUtils.formatDurationSeconds(5))
        assertEquals("1:05", TimeUtils.formatDurationSeconds(65))
        assertEquals("1:30", TimeUtils.formatDurationSeconds(90))
        assertEquals("2:05", TimeUtils.formatDurationSeconds(125))
        assertEquals("1:00:00", TimeUtils.formatDurationSeconds(3600))
        assertEquals("1:01:05", TimeUtils.formatDurationSeconds(3665))
        assertEquals("1:05:23", TimeUtils.formatDurationSeconds(3923))
    }
}
