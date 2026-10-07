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

package dev.taureg.cathode.core.designsystem.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.taureg.cathode.core.common.UrlUtils
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.domain.CathodeVideoList

@Composable
fun VideoItem(
    video: CathodeVideoList,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMoreOptionsClick: (() -> Unit)? = null,
    onChannelClick: (() -> Unit)? = null,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(bottom = 16.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp)),
        ) {
            val fullThumbnailUrl =
                remember(video.thumbnailUrl) {
                    UrlUtils.formatMediaUrl(video.thumbnailUrl)
                }
            AsyncImage(
                model = fullThumbnailUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )

            Surface(
                color = Color.Black.copy(alpha = 0.8f),
                shape = RoundedCornerShape(4.dp),
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
            ) {
                Text(
                    text = video.durationText,
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val channelClickModifier = if (onChannelClick != null) {
                Modifier.clickable(onClick = onChannelClick)
            } else {
                Modifier
            }

            val avatarUrl = video.authorAvatarUrl
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .then(channelClickModifier)
            ) {
                if (!avatarUrl.isNullOrEmpty()) {
                    val fullAvatarUrl =
                        remember(avatarUrl) {
                            UrlUtils.formatMediaUrl(avatarUrl)
                        }
                    AsyncImage(
                        model = fullAvatarUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = video.title.ifEmpty { stringResource(R.string.unknown) },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = video.authorName.ifEmpty { stringResource(R.string.unknown) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = channelClickModifier,
                )
                Text(
                    text =
                        stringResource(
                            R.string.video_views_and_date,
                            video.viewsCount,
                            video.publishedAt.ifEmpty { stringResource(R.string.unknown) },
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (onMoreOptionsClick != null) {
                IconButton(onClick = onMoreOptionsClick) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.action_more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Preview(name = "Light Mode", showBackground = true)
@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun VideoItemPreview() {
    MaterialTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            VideoItem(
                video = CathodeVideoList(
                    id = 101,
                    uuid = "preview-uuid-101",
                    title = "Building Decentralized Video Clients on Android with Jetpack Compose",
                    durationText = "14:28",
                    durationMs = 868_000L,
                    viewsCount = "12.4K",
                    publishedAt = "3 days ago",
                    authorName = "PeerTube Foundation",
                    authorAvatarUrl = null,
                    thumbnailUrl = "123",
                    channelHandle = "foundation@peertube.tv",
                ),
                onClick = {},
                onMoreOptionsClick = {},
                onChannelClick = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "Long Title & No Options", showBackground = true)
@Composable
private fun VideoItemMinimalPreview() {
    MaterialTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            VideoItem(
                video = CathodeVideoList(
                    id = 102,
                    uuid = "preview-uuid-102",
                    title = "A very long video title that definitely exceeds the standard single line threshold and wraps gracefully into two complete lines with an ellipsis at the very end",
                    durationText = "1:02:15",
                    durationMs = 3_735_000L,
                    viewsCount = "850",
                    publishedAt = "2 weeks ago",
                    authorName = "mittwerk",
                    authorAvatarUrl = null,
                    thumbnailUrl = "null",
                    channelHandle = "mittwerk@framatube.org",
                ),
                onClick = {},
                onMoreOptionsClick = null,
                onChannelClick = null,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}