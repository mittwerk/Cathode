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

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import timber.log.Timber

object ShareUtils {

    fun createShareIntent(
        title: String?,
        uuid: String,
        baseUrl: String = AppConstants.BASE_URL,
    ): Intent {
        val normalizedBase = UrlUtils.normalizeInstanceUrl(baseUrl)
            .ifBlank { AppConstants.BASE_URL.trimEnd('/') }

        val videoUrl = "$normalizedBase/w/$uuid"
        val shareText = if (!title.isNullOrBlank()) "$title\n$videoUrl" else videoUrl

        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
            if (!title.isNullOrBlank()) {
                putExtra(Intent.EXTRA_SUBJECT, title)
            }
        }
    }

    fun shareVideo(
        context: Context,
        title: String?,
        uuid: String,
        baseUrl: String = AppConstants.BASE_URL,
    ) {
        val sendIntent = createShareIntent(title, uuid, baseUrl)
        val chooser = Intent.createChooser(sendIntent, title).apply {
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        try {
            context.startActivity(chooser)
        } catch (e: ActivityNotFoundException) {
            Timber.e(e, "No activity available to handle video sharing")
        }
    }
}
