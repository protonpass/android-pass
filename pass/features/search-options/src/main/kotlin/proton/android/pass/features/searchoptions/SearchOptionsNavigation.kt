/*
 * Copyright (c) 2023-2026 Proton AG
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

package proton.android.pass.features.searchoptions

import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ShareId

sealed interface SearchOptionsNavigation {
    data object Sorting : SearchOptionsNavigation
    data object Filter : SearchOptionsNavigation
    data object ResetFilters : SearchOptionsNavigation
    data object SelectSorting : SearchOptionsNavigation
    data object BulkActions : SearchOptionsNavigation
    data class CreateFolder(val shareId: ShareId, val parentFolderId: FolderId?) : SearchOptionsNavigation
    data class RenameFolder(val shareId: ShareId, val folderId: FolderId) : SearchOptionsNavigation
    data class DeleteFolder(val shareId: ShareId, val folderId: FolderId) : SearchOptionsNavigation
}
