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

package dev.taureg.cathode.feature.videodetails.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.taureg.cathode.feature.videodetails.PlayerSeekHud
import dev.taureg.cathode.feature.videodetails.PlayerValueHud
import kotlin.math.roundToInt

/**
 * Overlay rendering seek HUD, brightness HUD, and volume HUD gestures over the player.
 */
@Composable
fun BoxScope.PlayerGestureHudOverlay(
    seekHudState: Boolean?,
    brightnessHudValue: Float?,
    volumeHudValue: Float?,
) {
    seekHudState?.let { isForward ->
        PlayerSeekHud(
            visible = true,
            isForward = isForward,
            modifier = Modifier
                .testTag(if (isForward) "player_forward_hud" else "player_rewind_hud")
                .align(if (isForward) Alignment.CenterEnd else Alignment.CenterStart)
                .padding(horizontal = 32.dp)
        )
    }

    brightnessHudValue?.let { value ->
        val icon = when {
            value > 0.6f -> Icons.Default.BrightnessHigh
            value > 0.3f -> Icons.Default.BrightnessMedium
            else -> Icons.Default.BrightnessLow
        }
        PlayerValueHud(
            visible = true,
            icon = icon,
            percent = (value * 100).roundToInt().coerceIn(0, 100),
            progress = value,
            modifier = Modifier
                .testTag("player_brightness_hud")
                .align(Alignment.Center)
        )
    }

    volumeHudValue?.let { value ->
        val percent = (value * 100).roundToInt().coerceIn(0, 100)
        val icon = when {
            percent == 0 -> Icons.AutoMirrored.Filled.VolumeMute
            percent > 50 -> Icons.AutoMirrored.Filled.VolumeUp
            else -> Icons.AutoMirrored.Filled.VolumeDown
        }
        PlayerValueHud(
            visible = true,
            icon = icon,
            percent = percent,
            progress = value,
            modifier = Modifier
                .testTag("player_volume_hud")
                .align(Alignment.Center)
        )
    }
}
