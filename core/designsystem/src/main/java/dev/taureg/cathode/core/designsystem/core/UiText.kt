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

package dev.taureg.cathode.core.designsystem.core

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.taureg.cathode.core.designsystem.theme.CathodeTheme

@Immutable
sealed class UiText {

    data object Empty : UiText()

    data class DynamicString(
        val value: String,
    ) : UiText()

    class StringResource(
        @StringRes val resId: Int,
        vararg val args: Any,
    ) : UiText() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is StringResource) return false
            if (resId != other.resId) return false
            if (!args.contentEquals(other.args)) return false
            return true
        }

        override fun hashCode(): Int {
            var result = resId
            result = 31 * result + args.contentHashCode()
            return result
        }
    }

    class PluralResource(
        @PluralsRes val resId: Int,
        val count: Int,
        vararg val args: Any,
    ) : UiText() {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is PluralResource) return false
            if (resId != other.resId) return false
            if (count != other.count) return false
            if (!args.contentEquals(other.args)) return false
            return true
        }

        override fun hashCode(): Int {
            var result = resId
            result = 31 * result + count
            result = 31 * result + args.contentHashCode()
            return result
        }
    }

    @Composable
    fun asString(): String = when (this) {
        is Empty -> ""
        is DynamicString -> value
        is StringResource -> {
            val resolvedArgs = args.map { if (it is UiText) it.asString() else it }.toTypedArray()
            stringResource(resId, *resolvedArgs)
        }

        is PluralResource -> {
            val resolvedArgs = args.map { if (it is UiText) it.asString() else it }.toTypedArray()
            pluralStringResource(resId, count, *resolvedArgs)
        }
    }

    fun asString(context: Context): String = when (this) {
        is Empty -> ""
        is DynamicString -> value
        is StringResource -> {
            val resolvedArgs =
                args.map { if (it is UiText) it.asString(context) else it }.toTypedArray()
            context.getString(resId, *resolvedArgs)
        }

        is PluralResource -> {
            val resolvedArgs =
                args.map { if (it is UiText) it.asString(context) else it }.toTypedArray()
            context.resources.getQuantityString(resId, count, *resolvedArgs)
        }
    }
}

@Composable
private fun UiTextRow(label: String, uiText: UiText) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = uiText.asString().ifEmpty { "<Empty string>" },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Preview(name = "UiText Showcase - Light", showBackground = true)
@Preview(
    name = "UiText Showcase - Dark",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showBackground = true
)
@Composable
private fun UiTextShowcasePreview() {
    CathodeTheme {
        Surface {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                UiTextRow(
                    label = "Dynamic String",
                    uiText = UiText.DynamicString("Cathode PeerTube Client"),
                )

                HorizontalDivider()

                UiTextRow(
                    label = "Empty Text",
                    uiText = UiText.Empty,
                )

                HorizontalDivider()

                UiTextRow(
                    label = "String Resource (Plain)",
                    uiText = UiText.StringResource(android.R.string.ok),
                )

                HorizontalDivider()

                UiTextRow(
                    label = "String Resource with Nested UiText Argument",
                    uiText = UiText.StringResource(
                        android.R.string.copyUrl,
                        UiText.DynamicString("https://peertube.example.com"),
                    ),
                )

                HorizontalDivider()

                UiTextRow(
                    label = "Plural Resource (1 item)",
                    uiText = UiText.DynamicString("1 video"),
                )
                UiTextRow(
                    label = "Plural Resource (many items)",
                    uiText = UiText.DynamicString("42 videos"),
                )
            }
        }
    }
}