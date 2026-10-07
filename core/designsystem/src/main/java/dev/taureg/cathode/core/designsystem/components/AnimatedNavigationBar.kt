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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Data item representing a navigation tab in [AnimatedNavigationBar].
 */
data class AnimatedNavTabItem(
    val icon: ImageVector,
    val title: String,
    val contentDescription: String? = title,
    val testTag: String? = null,
)

/**
 * Geometric shape rendering a rounded rectangle with a cubic Bezier indent (cutout)
 * following the selected tab position, inspired by the Exyte Animated Navigation Bar architecture.
 */
class IndentShape(
    private val xIndentPx: Float,
    private val indentWidthPx: Float,
    private val indentHeightPx: Float,
    private val cornerRadiusPx: Float = 48f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path =
            Path().apply {
                val width = size.width
                val height = size.height

                if (width <= 0f || height <= 0f) return@apply

                val r = cornerRadiusPx.coerceAtMost(height / 2f)

                // Top-left corner
                moveTo(0f, r)
                quadraticTo(0f, 0f, r, 0f)

                val minX = r + indentWidthPx / 2f
                val maxX = width - r - indentWidthPx / 2f

                if (minX <= maxX) {
                    val clampedX = xIndentPx.coerceIn(minX, maxX)
                    val startX = (clampedX - indentWidthPx / 2f).coerceAtLeast(r)
                    val endX = (clampedX + indentWidthPx / 2f).coerceAtMost(width - r)

                    // Line to start of indent
                    lineTo(startX, 0f)

                    // Cubic Bezier curve for descending into the indent
                    val c1X = startX + indentWidthPx * 0.20f
                    val c1Y = 0f
                    val c2X = clampedX - indentWidthPx * 0.18f
                    val c2Y = indentHeightPx
                    val midX = clampedX
                    val midY = indentHeightPx

                    cubicTo(c1X, c1Y, c2X, c2Y, midX, midY)

                    // Cubic Bezier curve for ascending out of the indent
                    val c3X = clampedX + indentWidthPx * 0.18f
                    val c3Y = indentHeightPx
                    val c4X = endX - indentWidthPx * 0.20f
                    val c4Y = 0f

                    cubicTo(c3X, c3Y, c4X, c4Y, endX, 0f)
                }

                // Top-right corner
                lineTo(width - r, 0f)
                quadraticTo(width, 0f, width, r)

                // Bottom-right corner
                lineTo(width, height - r)
                quadraticTo(width, height, width - r, height)

                // Bottom-left corner
                lineTo(r, height)
                quadraticTo(0f, height, 0f, height - r)

                close()
            }
        return Outline.Generic(path)
    }
}

/**
 * Supported ball indicator animation styles for [AnimatedNavigationBar].
 */
enum class BallAnimationType {
    /**
     * Signature Exyte parabolic arc jump across tabs with flight stretch and impact bounce physics.
     */
    PARABOLIC,

    /**
     * Liquid horizontal sliding droplet with stretch dynamics.
     */
    DROPLET,
}

/**
 * Calculates the exact quadratic Bezier parabolic arc position for the jumping ball indicator.
 *
 * @param from Starting (x, y) offset.
 * @param to Destination (x, y) offset.
 * @param progress Normalized trajectory progress [0.0 .. 1.0].
 * @param jumpHeightPx Peak elevation (arc height) above the baseline.
 */
fun calculateParabolicPosition(
    from: Offset,
    to: Offset,
    progress: Float,
    jumpHeightPx: Float,
): Offset {
    val t = progress.coerceIn(0f, 1f)
    val x = from.x + t * (to.x - from.x)
    val y = (1f - t) * from.y + t * to.y - 4f * jumpHeightPx * t * (1f - t)
    return Offset(x, y)
}

/**
 * Animated navigation bar replicating the Exyte Animated Navigation Bar design:
 * - Dynamic Bezier curve indent that smoothly glides along the bar towards the active tab.
 * - Parabolic ball indicator that jumps through the air in an arc and lands into the cutout indent.
 * - Fluid droplet ball option with liquid stretch dynamics.
 * - Playful wiggle animation on selected tab icons.
 */
@Composable
fun AnimatedNavigationBar(
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    items: List<AnimatedNavTabItem>,
    modifier: Modifier = Modifier,
    barHeight: Dp = 68.dp,
    ballSize: Dp = 9.dp,
    indentWidth: Dp = 64.dp,
    indentHeight: Dp = 14.dp,
    cornerRadius: Dp = 24.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ballColor: Color = MaterialTheme.colorScheme.primary,
    selectedColor: Color = MaterialTheme.colorScheme.primary,
    unselectedColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
    ballAnimationType: BallAnimationType = BallAnimationType.PARABOLIC,
    parabolicJumpHeight: Dp = 26.dp,
) {
    if (items.isEmpty()) return

    val density = LocalDensity.current
    val itemCount = items.size
    val validSelectedIndex = selectedIndex.coerceIn(0, itemCount - 1)

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxWidth()
                .height(barHeight + 14.dp)
                .testTag("animated_navigation_bar"),
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val itemWidthPx = if (itemCount > 0) widthPx / itemCount else 0f
        val indentWidthPx = with(density) { indentWidth.toPx() }
        val indentHeightPx = with(density) { indentHeight.toPx() }
        val cornerRadiusPx = with(density) { cornerRadius.toPx() }
        val ballSizePx = with(density) { ballSize.toPx() }
        val jumpHeightPx = with(density) { parabolicJumpHeight.toPx() }

        val targetXPx = itemWidthPx * (validSelectedIndex + 0.5f)
        val yBasePx = with(density) { 6.dp.toPx() + indentHeightPx * 0.45f }

        // Smooth spring movement of the bar cutout indent
        val animatedIndentXPx by animateFloatAsState(
            targetValue = targetXPx,
            animationSpec =
                spring(
                    dampingRatio = 0.78f,
                    stiffness = 320f,
                ),
            label = "animated_indent_x",
        )

        // Droplet sliding animation state (when DROPLET mode is chosen)
        val animatedDropletBallXPx by animateFloatAsState(
            targetValue = targetXPx,
            animationSpec =
                spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = 300f,
                ),
            label = "animated_droplet_ball_x",
        )

        // Parabolic jump state (default signature Exyte animation)
        var startOffset by remember { mutableStateOf<Offset?>(null) }
        var targetOffset by remember { mutableStateOf(Offset(targetXPx, yBasePx)) }
        var activeJumpHeightPx by remember { mutableFloatStateOf(jumpHeightPx) }
        val jumpProgress = remember { Animatable(1f) }
        val landingSquash = remember { Animatable(1f) }

        LaunchedEffect(validSelectedIndex, targetXPx) {
            val destination = Offset(targetXPx, yBasePx)
            val currentStart = startOffset
            if (currentStart == null) {
                // Initial placement
                startOffset = destination
                targetOffset = destination
                activeJumpHeightPx = jumpHeightPx
                jumpProgress.snapTo(1f)
            } else if (targetOffset.x != destination.x) {
                val currentX: Float
                val currentY: Float
                if (jumpProgress.value < 1f) {
                    val currentPos =
                        calculateParabolicPosition(
                            from = currentStart,
                            to = targetOffset,
                            progress = jumpProgress.value,
                            jumpHeightPx = activeJumpHeightPx,
                        )
                    currentX = currentPos.x
                    currentY = currentPos.y
                } else {
                    currentX = targetOffset.x
                    currentY = targetOffset.y
                }

                val distanceFactor =
                    (abs(destination.x - currentX) / itemWidthPx.coerceAtLeast(1f)).coerceIn(1f, 3.5f)
                activeJumpHeightPx = jumpHeightPx * (0.85f + 0.15f * distanceFactor)

                startOffset = Offset(currentX, currentY)
                targetOffset = destination

                // Execute the parabolic jump
                jumpProgress.snapTo(0f)
                jumpProgress.animateTo(
                    targetValue = 1f,
                    animationSpec =
                        tween(
                            durationMillis = 360,
                            easing = FastOutSlowInEasing,
                        ),
                )

                // Impact squash bounce upon landing into indent
                landingSquash.snapTo(1.28f)
                landingSquash.animateTo(
                    targetValue = 1f,
                    animationSpec =
                        spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = 450f,
                        ),
                )
            }
        }

        val indentShape =
            remember(animatedIndentXPx, indentWidthPx, indentHeightPx, cornerRadiusPx) {
                IndentShape(
                    xIndentPx = animatedIndentXPx,
                    indentWidthPx = indentWidthPx,
                    indentHeightPx = indentHeightPx,
                    cornerRadiusPx = cornerRadiusPx,
                )
            }

        // Main Bar Container with Indent
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .align(Alignment.BottomCenter)
                    .shadow(elevation = 10.dp, shape = indentShape, clip = false)
                    .background(containerColor, indentShape),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = (index == validSelectedIndex)

                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .then(
                                    if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier,
                                ).clickable(
                                    interactionSource = remember(index) { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSelectIndex(index) },
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedNavTabItemView(
                            item = item,
                            isSelected = isSelected,
                            selectedColor = selectedColor,
                            unselectedColor = unselectedColor,
                        )
                    }
                }
            }
        }

        // Calculate Ball Position & Scale Dynamics
        val currentBallX: Float
        val currentBallY: Float
        val ballScaleX: Float
        val ballScaleY: Float

        if (ballAnimationType == BallAnimationType.PARABOLIC) {
            val t = jumpProgress.value
            val from = startOffset ?: Offset(targetXPx, yBasePx)
            val to = targetOffset

            if (t >= 1f) {
                currentBallX = to.x
                currentBallY = to.y
                ballScaleX = landingSquash.value
                ballScaleY = 2f - landingSquash.value
            } else {
                val pos =
                    calculateParabolicPosition(
                        from = from,
                        to = to,
                        progress = t,
                        jumpHeightPx = activeJumpHeightPx,
                    )
                currentBallX = pos.x
                currentBallY = pos.y

                // Flight squash & stretch based on parabolic vertical velocity
                val flightStretch = (abs(1f - 2f * t) * 0.28f).coerceIn(0f, 0.35f)
                ballScaleX = (1f - flightStretch * 0.7f).coerceAtLeast(0.7f)
                ballScaleY = 1f + flightStretch
            }
        } else {
            val deltaX = targetXPx - animatedDropletBallXPx
            val stretchFactor = (abs(deltaX) / (itemWidthPx.coerceAtLeast(1f))).coerceIn(0f, 1f)
            currentBallX = animatedDropletBallXPx
            currentBallY = yBasePx + indentHeightPx * 0.45f * (1f - stretchFactor)
            ballScaleX = 1f + 0.45f * stretchFactor
            ballScaleY = (1f - 0.28f * stretchFactor).coerceAtLeast(0.6f)
        }

        // Render Jumping / Droplet Ball Indicator
        Canvas(
            modifier =
                Modifier
                    .size(ballSize)
                    .offset {
                        IntOffset(
                            x = (currentBallX - ballSizePx / 2f).roundToInt(),
                            y = (currentBallY - ballSizePx / 2f).roundToInt(),
                        )
                    }.graphicsLayer {
                        scaleX = ballScaleX
                        scaleY = ballScaleY
                    },
        ) {
            drawCircle(color = ballColor)
        }
    }
}

/**
 * Tab item displaying the icon with playful Wiggle rotation and bounce scale upon selection.
 */
@Composable
private fun AnimatedNavTabItemView(
    item: AnimatedNavTabItem,
    isSelected: Boolean,
    selectedColor: Color,
    unselectedColor: Color,
    modifier: Modifier = Modifier,
) {
    val rotationAnim = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(1f) }

    // Trigger Wiggle and Bounce when tab becomes selected
    LaunchedEffect(isSelected) {
        if (isSelected) {
            // Wiggle rotation animation
            rotationAnim.animateElevationWiggle()
        } else {
            rotationAnim.snapTo(0f)
            scaleAnim.snapTo(1f)
        }
    }

    val currentColor = if (isSelected) selectedColor else unselectedColor

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier =
            modifier
                .padding(top = 8.dp)
                .graphicsLayer {
                    rotationZ = rotationAnim.value
                    scaleX = if (isSelected) 1.08f else 1.0f
                    scaleY = if (isSelected) 1.08f else 1.0f
                },
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.contentDescription,
            tint = currentColor,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.labelSmall,
            color = currentColor,
            maxLines = 1,
        )
    }
}

/**
 * Extension to animate playful wiggle rotation swing.
 */
private suspend fun Animatable<Float, *>.animateElevationWiggle() {
    animateTo(
        targetValue = 0f,
        animationSpec =
            keyframes {
                durationMillis = 480
                0f at 0
                (-13f) at 100
                11f at 220
                (-7f) at 330
                3f at 410
                0f at 480
            },
    )
}
