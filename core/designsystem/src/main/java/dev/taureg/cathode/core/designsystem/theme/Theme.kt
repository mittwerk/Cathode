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

package dev.taureg.cathode.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalContext
import dev.taureg.cathode.core.domain.TorState

private val DarkColorScheme =
    darkColorScheme(
        primary = CathodeDarkPrimary,
        onPrimary = CathodeDarkOnPrimary,
        primaryContainer = CathodeDarkPrimaryContainer,
        onPrimaryContainer = CathodeDarkOnPrimaryContainer,
        secondary = CathodeDarkSecondary,
        onSecondary = CathodeDarkOnSecondary,
        tertiary = CathodeDarkTertiary,
        onTertiary = CathodeDarkOnTertiary,
        background = CathodeDarkBackground,
        onBackground = CathodeDarkOnBackground,
        surface = CathodeDarkSurface,
        onSurface = CathodeDarkOnSurface,
        surfaceVariant = CathodeDarkSurfaceVariant,
        onSurfaceVariant = CathodeDarkOnSurfaceVariant,
        surfaceContainerLowest = CathodeDarkSurfaceContainerLowest,
        surfaceContainerLow = CathodeDarkSurfaceContainerLow,
        surfaceContainer = CathodeDarkSurfaceContainer,
        surfaceContainerHigh = CathodeDarkSurfaceContainerHigh,
        surfaceContainerHighest = CathodeDarkSurfaceContainerHighest,
        outline = CathodeDarkOutline,
        outlineVariant = CathodeDarkOutlineVariant,
        error = CathodeDarkError,
        onError = CathodeDarkOnError,
        errorContainer = CathodeDarkErrorContainer,
        onErrorContainer = CathodeDarkOnErrorContainer,
    )

private val LightColorScheme =
    lightColorScheme(
        primary = CathodeLightPrimary,
        onPrimary = CathodeLightOnPrimary,
        primaryContainer = CathodeLightPrimaryContainer,
        onPrimaryContainer = CathodeLightOnPrimaryContainer,
        secondary = CathodeLightSecondary,
        onSecondary = CathodeLightOnSecondary,
        tertiary = CathodeLightTertiary,
        onTertiary = CathodeLightOnTertiary,
        background = CathodeLightBackground,
        onBackground = CathodeLightOnBackground,
        surface = CathodeLightSurface,
        onSurface = CathodeLightOnSurface,
        surfaceVariant = CathodeLightSurfaceVariant,
        onSurfaceVariant = CathodeLightOnSurfaceVariant,
        surfaceContainerLowest = CathodeLightSurfaceContainerLowest,
        surfaceContainerLow = CathodeLightSurfaceContainerLow,
        surfaceContainer = CathodeLightSurfaceContainer,
        surfaceContainerHigh = CathodeLightSurfaceContainerHigh,
        surfaceContainerHighest = CathodeLightSurfaceContainerHighest,
        outline = CathodeLightOutline,
        outlineVariant = CathodeLightOutlineVariant,
        error = CathodeLightError,
        onError = CathodeLightOnError,
        errorContainer = CathodeLightErrorContainer,
        onErrorContainer = CathodeLightOnErrorContainer,
    )

val LocalTorState = compositionLocalOf { TorState.DISABLED }

@Composable
fun CathodeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            darkTheme -> {
                DarkColorScheme
            }

            else -> {
                LightColorScheme
            }
        }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
