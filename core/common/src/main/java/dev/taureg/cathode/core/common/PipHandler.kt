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

import android.graphics.Rect
import android.util.Rational

interface PipHandler {

    /**
     * Callback triggered when the user navigates away from the Activity
     * (e.g., via the Home gesture/button), signaling that PiP mode can be entered.
     */
    var onUserLeaveHintCallback: (() -> Unit)?

    /**
     * Updates the current [PictureInPictureParams] of the hosting Activity,
     * such as source bounds hints and aspect ratios for smooth transition animations.
     *
     * @param aspectRatio The aspect ratio of the active video frame (e.g., 16:9).
     * @param sourceRectHint The screen bounds of the video surface to animate to/from.
     */
    fun updatePipParams(
        aspectRatio: Rational = Rational(16, 9),
        sourceRectHint: Rect? = null,
    ) = Unit

    /**
     * Programmatically requests entry into Picture-in-Picture mode.
     *
     * @return `true` if PiP mode was successfully entered, `false` otherwise.
     */
    fun enterPipMode(): Boolean = false
}
