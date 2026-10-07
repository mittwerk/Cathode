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

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.taureg.cathode.core.designsystem.R
import dev.taureg.cathode.core.designsystem.theme.CathodeTheme
import kotlinx.coroutines.launch

/**
 * YouTube-style 3-dots actions bottom sheet for video items.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoOptionsBottomSheet(
    onDismissRequest: () -> Unit,
    onSaveToWatchLater: () -> Unit,
    onSaveToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
    videoTitle: String? = null,
    onShare: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    fun dismissWithAction(action: () -> Unit) {
        scope.launch {
            sheetState.hide()
            onDismissRequest()
            action()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = modifier.testTag("VideoOptionsBottomSheet"),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        VideoOptionsContent(
            videoTitle = videoTitle,
            onSaveToWatchLater = { dismissWithAction(onSaveToWatchLater) },
            onSaveToPlaylist = { dismissWithAction(onSaveToPlaylist) },
            onShare = onShare?.let { share -> { dismissWithAction(share) } },
            onRemoveFromPlaylist = onRemoveFromPlaylist?.let { remove -> { dismissWithAction(remove) } },
        )
    }
}

@Composable
fun VideoOptionsContent(
    onSaveToWatchLater: () -> Unit,
    onSaveToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
    videoTitle: String? = null,
    onShare: (() -> Unit)? = null,
    onRemoveFromPlaylist: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
    ) {
        if (!videoTitle.isNullOrBlank()) {
            Text(
                text = videoTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .testTag("VideoOptionsTitle")
            )
            HorizontalDivider(
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
        }

        VideoOptionItem(
            icon = Icons.Outlined.Schedule,
            title = stringResource(R.string.action_save_to_watch_later),
            testTag = "OptionSaveToWatchLater",
            onClick = onSaveToWatchLater,
        )

        VideoOptionItem(
            icon = Icons.AutoMirrored.Outlined.PlaylistAdd,
            title = stringResource(R.string.action_save_to_playlist),
            testTag = "OptionSaveToPlaylist",
            onClick = onSaveToPlaylist,
        )

        if (onShare != null) {
            VideoOptionItem(
                icon = Icons.Outlined.Share,
                title = stringResource(R.string.action_share),
                testTag = "OptionShare",
                onClick = onShare,
            )
        }

        if (onRemoveFromPlaylist != null) {
            VideoOptionItem(
                icon = Icons.Outlined.DeleteOutline,
                title = stringResource(R.string.playlists_remove_video_title),
                testTag = "OptionRemoveFromPlaylist",
                onClick = onRemoveFromPlaylist,
                tint = MaterialTheme.colorScheme.error,
                textColor = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun VideoOptionItem(
    icon: ImageVector,
    title: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor,
        )
    }
}

@Preview(name = "Video Options - All Actions (Light)", showBackground = true)
@Preview(
    name = "Video Options - All Actions (Dark)",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
)
@Composable
private fun VideoOptionsContentFullPreview() {
    CathodeTheme {
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            VideoOptionsContent(
                videoTitle = "Building Cathode: Modern PeerTube Client with Jetpack Compose & Material 3",
                onSaveToWatchLater = {},
                onSaveToPlaylist = {},
                onShare = {},
                onRemoveFromPlaylist = {},
            )
        }
    }
}

@Preview(name = "Video Options - Minimal (Light)", showBackground = true)
@Preview(
    name = "Video Options - Minimal (Dark)",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
)
@Composable
private fun VideoOptionsContentMinimalPreview() {
    CathodeTheme {
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            VideoOptionsContent(
                videoTitle = null,
                onSaveToWatchLater = {},
                onSaveToPlaylist = {},
            )
        }
    }
}

@Preview(name = "Video Options - Long Title (Light)", showBackground = true)
@Composable
private fun VideoOptionsContentLongTitlePreview() {
    CathodeTheme {
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            VideoOptionsContent(
                videoTitle = "Very Long PeerTube Video Title That Definitely Exceeds Two Full Lines In Any Display Mode To Ensure Text Truncation Works Properly",
                onSaveToWatchLater = {},
                onSaveToPlaylist = {},
                onShare = {},
            )
        }
    }
}