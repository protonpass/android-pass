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

package proton.android.pass.commonui.api

import proton.android.pass.commonuimodels.api.FolderRowUiModel
import proton.android.pass.commonuimodels.api.ItemUiModel

sealed class HomeListItem {
    abstract val key: String

    data class Header(
        val groupingKey: GroupingKeys
    ) : HomeListItem() {
        override val key: String = when (groupingKey) {
            is GroupingKeys.AlphabeticalKey -> "header_alpha_${groupingKey.character}"
            is GroupingKeys.MonthlyKey ->
                "header_month_${groupingKey.monthKey}_${groupingKey.instant.toEpochMilliseconds()}"
            is GroupingKeys.MostRecentKey ->
                "header_recent_${groupingKey.formatResultKey.ordinal}_${groupingKey.instant.toEpochMilliseconds()}"
            GroupingKeys.NoGrouping -> "header_no_grouping"
        }
    }

    data class Item(
        val itemUiModel: ItemUiModel
    ) : HomeListItem() {
        override val key: String = "${itemUiModel.shareId.id}_${itemUiModel.id.id}"
    }

    data class Folder(
        val folder: FolderRowUiModel
    ) : HomeListItem() {
        override val key: String = "folder_${folder.shareId.id}_${folder.folderId.id}"
    }
}
