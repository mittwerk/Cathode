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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.taureg.cathode.core.designsystem.R

/**
 * Data model for actions displayed in [AnimatedActionPanel].
 */
data class ActionPanelItem(
    val icon: ImageVector,
    val title: String,
    val onClick: () -> Unit,
    val tint: Color = Color.Unspecified,
    val testTag: String? = null,
)

/**
 * Animated Action Panel inspired by Exyte's "Replicating Dribbble Audio App Part 2: Action Panel".
 *
 * Features:
 * - Smooth [updateTransition] between Collapsed and Expanded states.
 * - Coordinated corner radius, width, and alpha animations.
 * - Staggered keyframe/spring physics for icon pop-in animation.
 * - Quick collapse trigger with close button or tap outside.
 */
@Composable
fun AnimatedActionPanel(
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    items: List<ActionPanelItem>,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    toggleButtonTag: String = "action_panel_toggle",
    panelTag: String = "action_panel_container",
) {
    val transition = updateTransition(targetState = isExpanded, label = "action_panel_transition")

    val cornerRadius by transition.animateDp(
        transitionSpec = {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            )
        },
        label = "panel_corner_radius",
    ) { expanded ->
        if (expanded) 18.dp else 14.dp
    }

    val panelAlpha by transition.animateFloat(
        transitionSpec = {
            tween(durationMillis = 220, easing = FastOutSlowInEasing)
        },
        label = "panel_alpha",
    ) { expanded ->
        if (expanded) 1f else 0.85f
    }

    Surface(
        modifier =
            modifier
                .testTag(panelTag)
                .graphicsLayer {
                    alpha = panelAlpha
                },
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        shadowElevation = if (isExpanded) 4.dp else 0.dp,
        tonalElevation = if (isExpanded) 6.dp else 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            // Expanded action items with staggered spring pop-in
            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn(tween(180)) + scaleIn(spring(stiffness = 600f)),
                exit = fadeOut(tween(120)) + scaleOut(spring(stiffness = 800f)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(end = 4.dp),
                ) {
                    items.forEachIndexed { index, item ->
                        val itemScale by animateFloatAsState(
                            targetValue = if (isExpanded) 1f else 0.7f,
                            animationSpec =
                                spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = 500f + (index * 80f),
                                ),
                            label = "action_item_scale_$index",
                        )

                        val effectiveTint =
                            if (item.tint != Color.Unspecified) item.tint else contentColor

                        IconButton(
                            onClick = {
                                item.onClick()
                                onToggleExpand()
                            },
                            modifier =
                                Modifier
                                    .size(32.dp)
                                    .scale(itemScale)
                                    .clip(CircleShape)
                                    .then(
                                        if (item.testTag != null) Modifier.testTag(item.testTag) else Modifier,
                                    ),
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = effectiveTint,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Main toggle button (More / Close)
            val toggleScale by animateFloatAsState(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "toggle_scale",
            )

            IconButton(
                onClick = onToggleExpand,
                modifier =
                    Modifier
                        .size(30.dp)
                        .scale(toggleScale)
                        .clip(CircleShape)
                        .testTag(toggleButtonTag),
            ) {
                Icon(
                    imageVector = if (isExpanded) Icons.Default.Close else Icons.Default.MoreVert,
                    contentDescription = if (isExpanded) {
                        stringResource(R.string.action_close_options)
                    } else {
                        stringResource(R.string.action_more_options)
                    },
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
