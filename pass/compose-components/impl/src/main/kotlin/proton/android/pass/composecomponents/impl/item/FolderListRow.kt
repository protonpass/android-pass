/*
 * Copyright (c) 2026 Proton AG
 * This file is part of Proton AG and Proton Pass.
 *
 * Proton Pass is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Proton Pass is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Proton Pass.  If not, see <https://www.gnu.org/licenses/>.
 */

package proton.android.pass.composecomponents.impl.item

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Icon
import androidx.compose.material.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import proton.android.pass.common.api.None
import proton.android.pass.commonui.api.PassPalette
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.commonui.api.Spacing
import proton.android.pass.commonui.api.ThemePreviewProvider
import proton.android.pass.commonuimodels.api.FolderRowUiModel
import proton.android.pass.composecomponents.impl.R
import proton.android.pass.composecomponents.impl.container.BoxedIcon
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ShareId
import me.proton.core.presentation.R as CoreR

@Composable
fun FolderListRow(
    modifier: Modifier = Modifier,
    folder: FolderRowUiModel,
    onFolderClick: (FolderRowUiModel) -> Unit
) {
    val count = folder.itemCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    val subtitle = pluralStringResource(R.plurals.folder_row_item_count, count, count)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onFolderClick(folder) }
            .padding(start = Spacing.medium, end = Spacing.medium, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ItemRow(
            icon = { FolderIcon() },
            title = AnnotatedString(folder.name),
            subtitles = persistentListOf(AnnotatedString(subtitle)),
            vaultIcon = null,
            enabled = true,
            titleSuffix = None,
            isShared = false
        )
    }
}

@Composable
private fun FolderIcon(modifier: Modifier = Modifier) {
    BoxedIcon(
        modifier = modifier.padding(top = 6.dp, bottom = 6.dp, end = 6.dp),
        backgroundColor = PassTheme.colors.backgroundMedium
    ) {
        Icon(
            modifier = Modifier.padding(Spacing.extraSmall),
            painter = painterResource(CoreR.drawable.ic_proton_folder_filled),
            contentDescription = null,
            tint = PassPalette.FolderYellow
        )
    }
}

@[Preview Composable]
internal fun FolderListRowPreview(@PreviewParameter(ThemePreviewProvider::class) isDark: Boolean) {
    PassTheme(isDark = isDark) {
        Surface {
            FolderListRow(
                folder = FolderRowUiModel(
                    shareId = ShareId("share"),
                    folderId = FolderId("folder"),
                    name = "Work",
                    itemCount = 12,
                    lastActivity = null
                ),
                onFolderClick = {}
            )
        }
    }
}
