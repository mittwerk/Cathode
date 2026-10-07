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

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.Player
import dev.taureg.cathode.core.common.PipHandler

fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

/**
 * Manages PiP callbacks, window brightness restore, and player pause on lifecycle disposal.
 */
@Composable
fun VideoDetailPipAndLifecycleEffect(
    player: Player?,
    isPlaying: Boolean,
    onPipModeChanged: (Boolean) -> Unit,
    onSavePlaybackPosition: () -> Unit,
    isBackgroundPlaybackEnabled: Boolean = false,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = remember(context) { context.findActivity() as? ComponentActivity }
    val mainActivity = activity as? PipHandler
    val supportsPip = remember(activity) {
        activity != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    LaunchedEffect(isPlaying, activity, supportsPip) {
        if (supportsPip && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activity != null) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .setAutoEnterEnabled(isPlaying)
                .build()
            activity.runCatching { setPictureInPictureParams(params) }
        }
    }

    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentIsBackgroundPlaybackEnabled by rememberUpdatedState(isBackgroundPlaybackEnabled)
    val currentOnSavePlaybackPosition by rememberUpdatedState(onSavePlaybackPosition)
    val currentOnPipModeChanged by rememberUpdatedState(onPipModeChanged)
    val currentPlayer by rememberUpdatedState(player)

    DisposableEffect(mainActivity, activity, supportsPip) {
        mainActivity?.onUserLeaveHintCallback = {
            if (
                supportsPip &&
                currentIsPlaying &&
                Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S
            ) {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                activity.runCatching { enterPictureInPictureMode(params) }
            }
        }
        val pipListener = Consumer<PictureInPictureModeChangedInfo> { info ->
            currentOnPipModeChanged(info.isInPictureInPictureMode)
        }
        activity?.addOnPictureInPictureModeChangedListener(pipListener)

        onDispose {
            mainActivity?.onUserLeaveHintCallback = null
            activity?.removeOnPictureInPictureModeChangedListener(pipListener)
            if (supportsPip && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && activity != null) {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .setAutoEnterEnabled(false)
                    .build()
                activity.runCatching { setPictureInPictureParams(params) }
            }
            activity?.window?.let { window ->
                window.attributes = window.attributes.apply {
                    screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                currentOnSavePlaybackPosition()
                val inPip = activity?.isInPictureInPictureMode == true
                val changingConfigs = activity?.isChangingConfigurations == true
                if (!currentIsBackgroundPlaybackEnabled && !inPip && !changingConfigs) {
                    currentPlayer?.pause()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            currentOnSavePlaybackPosition()
            if (!currentIsBackgroundPlaybackEnabled) {
                currentPlayer?.pause()
            }
        }
    }
}
