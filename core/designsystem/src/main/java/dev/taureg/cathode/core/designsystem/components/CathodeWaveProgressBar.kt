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

package dev.taureg.cathode.core.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Liquid Waves Progress Bar inspired by Exyte's wave progress bar and Apple Watch depth gauge tutorials.
 *
 * Features:
 * - Fluid sinusoidal wave crest moving continuously along the progress fill.
 * - Smooth wave animation synchronized with playback status.
 * - Buffered progress indicator layer.
 * - Interactive tap and drag seeking with haptic-ready callbacks.
 * - Liquid droplet thumb indicator at the wave crest.
 */
@Composable
fun CathodeWaveProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    bufferedProgress: Float = 0f,
    isPlaying: Boolean = true,
    onSeek: ((Float) -> Unit)? = null,
    waveAmplitude: Dp = 2.5.dp,
    waveLength: Dp = 48.dp,
    height: Dp = 12.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
    bufferedColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
    waveColors: List<Color> =
        listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary,
        ),
    thumbColor: Color = MaterialTheme.colorScheme.primary,
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }

    val effectiveProgress = (if (isDragging) dragProgress else progress).coerceIn(0f, 1f)

    val animatedProgress by animateFloatAsState(
        targetValue = effectiveProgress,
        animationSpec = spring(stiffness = 800f),
        label = "wave_progress_anim",
    )

    val wavePhase = if (isPlaying || isDragging) {
        val infiniteTransition = rememberInfiniteTransition(label = "wave_progress_transition")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec =
                infiniteRepeatable(
                    animation = tween(durationMillis = 1400, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            label = "wave_phase_anim",
        )
        phase
    } else {
        0f
    }

    val currentOnSeek by rememberUpdatedState(onSeek)
    val wavePath = remember { Path() }

    val dragModifier =
        if (onSeek != null) {
            Modifier.pointerInput(Unit) {
                detectTapGestures { offset ->
                    val width = size.width.toFloat()
                    if (width <= 0f) return@detectTapGestures
                    val newProgress = (offset.x / width).coerceIn(0f, 1f)
                    currentOnSeek?.invoke(newProgress)
                }
            }.pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val width = size.width.toFloat()
                        if (width <= 0f) return@detectDragGestures
                        isDragging = true
                        dragProgress = (offset.x / width).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        if (isDragging) {
                            isDragging = false
                            currentOnSeek?.invoke(dragProgress)
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                    onDrag = { change, _ ->
                        val width = size.width.toFloat()
                        if (width <= 0f) return@detectDragGestures
                        change.consume()
                        val newProgress = (change.position.x / width).coerceIn(0f, 1f)
                        dragProgress = newProgress
                    },
                )
            }
        } else {
            Modifier
        }

    Canvas(
        modifier =
            modifier
                .fillMaxWidth()
                .height(height)
                .testTag("cathode_wave_progress_bar")
                .then(dragModifier),
    ) {
        val totalWidth = size.width
        val totalHeight = size.height
        if (totalWidth <= 0f || totalHeight <= 0f) return@Canvas

        val cornerRadius = CornerRadius(totalHeight / 2f, totalHeight / 2f)

        // 1. Draw base track
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, 0f),
            size = Size(totalWidth, totalHeight),
            cornerRadius = cornerRadius,
        )

        // 2. Draw buffered layer
        val clampedBuffered = bufferedProgress.coerceIn(0f, 1f)
        if (clampedBuffered > 0f) {
            val bufferedWidth = totalWidth * clampedBuffered
            drawRoundRect(
                color = bufferedColor,
                topLeft = Offset(0f, 0f),
                size = Size(bufferedWidth, totalHeight),
                cornerRadius = cornerRadius,
            )
        }

        // 3. Draw animated wave progress fill
        val activeWidth = totalWidth * animatedProgress
        if (activeWidth > 1f) {
            val amplitudePx = if (isPlaying || isDragging) waveAmplitude.toPx() else 0f
            val waveLengthPx = waveLength.toPx().coerceAtLeast(10f)
            val waveBrush =
                Brush.horizontalGradient(
                    colors = waveColors,
                    startX = 0f,
                    endX = totalWidth.coerceAtLeast(1f),
                )

            wavePath.reset()
            wavePath.apply {
                moveTo(0f, totalHeight)
                lineTo(0f, totalHeight / 2f)

                // Build top edge with fluid sinusoidal wave
                val stepPx = 3f
                var x = 0f
                while (x <= activeWidth) {
                    val relativeX = x / waveLengthPx
                    val progressRatio = (x / activeWidth).coerceIn(0f, 1f)
                    // Dampen wave amplitude near start and near current progress end
                    val edgeDamping = (sin(progressRatio * PI.toFloat())).coerceIn(0.1f, 1f)
                    val waveOffset = amplitudePx * sin(2f * PI.toFloat() * relativeX + wavePhase) * edgeDamping
                    val y = (totalHeight / 2f + waveOffset).coerceIn(0f, totalHeight)
                    lineTo(x, y)
                    x += stepPx
                }

                lineTo(activeWidth, totalHeight)
                close()
            }

            drawPath(
                path = wavePath,
                brush = waveBrush,
            )

            // Draw droplet thumb at crest of the wave
            val thumbRadius = (totalHeight / 2f).coerceAtLeast(2.dp.toPx())
                .coerceAtMost(minOf(totalWidth, totalHeight) / 2f)
            val rawThumbY = totalHeight / 2f + amplitudePx * sin(2f * PI.toFloat() * (activeWidth / waveLengthPx) + wavePhase) * 0.5f
            val thumbX = if (thumbRadius <= totalWidth - thumbRadius) {
                activeWidth.coerceIn(thumbRadius, totalWidth - thumbRadius)
            } else {
                totalWidth / 2f
            }
            val thumbY = if (thumbRadius <= totalHeight - thumbRadius) {
                rawThumbY.coerceIn(thumbRadius, totalHeight - thumbRadius)
            } else {
                totalHeight / 2f
            }
            drawCircle(
                color = thumbColor,
                radius = thumbRadius,
                center = Offset(thumbX, thumbY),
            )
        }
    }
}
