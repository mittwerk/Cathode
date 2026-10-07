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

import java.util.Locale

/**
 * Utility functions for formatting playback progress and media durations
 * into human-readable time strings (`H:MM:SS` or `MM:SS`).
 */
object TimeUtils {

    /**
     * Formats duration in milliseconds into a standard player timestamp format.
     * Minutes are padded to 2 digits (e.g., "00:05", "01:30", "1:05:30").
     *
     * @param millis Total duration in milliseconds. Negative values are treated as 0.
     * @return Formatted time string, e.g., "1:05:30" or "04:15".
     */
    fun formatDurationMs(millis: Long): String {
        val totalSeconds = (millis / 1000).coerceAtLeast(0L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val remainingSeconds = totalSeconds % 60

        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, remainingSeconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, remainingSeconds)
        }
    }

    /**
     * Formats duration in seconds into a standard video badge timestamp format.
     * Minutes are not zero-padded when under 10 (e.g., "0:05", "1:05", "1:05:30").
     *
     * @param seconds Total duration in seconds. Negative values are treated as 0.
     * @return Formatted time string, e.g., "1:05:30" or "4:15".
     */
    fun formatDurationSeconds(seconds: Int): String {
        val totalSeconds = seconds.toLong().coerceAtLeast(0L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val remainingSeconds = totalSeconds % 60

        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, remainingSeconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, remainingSeconds)
        }
    }
}
