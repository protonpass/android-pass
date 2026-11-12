/*
 * Copyright (c) 2024-2026 Proton AG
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

package proton.android.pass.features.home.drawer.ui

import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.SharePermissionFlag
import proton.android.pass.domain.Vault
import proton.android.pass.domain.hasFlag
import proton.android.pass.domain.toPermissions

sealed interface HomeDrawerUiEvent {

    data object OnAllVaultsClick : HomeDrawerUiEvent

    @JvmInline
    value class OnVaultClick(internal val shareId: ShareId) : HomeDrawerUiEvent

    @JvmInline
    value class OnShareVaultClick(internal val shareId: ShareId) : HomeDrawerUiEvent

    @JvmInline
    value class OnManageVaultClick(internal val shareId: ShareId) : HomeDrawerUiEvent

    @JvmInline
    value class OnVaultOptionsClick(internal val shareId: ShareId) : HomeDrawerUiEvent

    data object OnSharedWithMeClick : HomeDrawerUiEvent

    data object OnSharedByMeClick : HomeDrawerUiEvent

    data object OnTrashClick : HomeDrawerUiEvent

    data object OnCreateVaultClick : HomeDrawerUiEvent

    data object OnOrganiseVaultsClick : HomeDrawerUiEvent

    data object OnUpgradeClick : HomeDrawerUiEvent

    data class OnFolderClick(
        internal val shareId: ShareId,
        internal val folderId: FolderId
    ) : HomeDrawerUiEvent

    data class OnFolderOptionsClick(
        internal val shareId: ShareId,
        internal val folderId: FolderId
    ) : HomeDrawerUiEvent

    @JvmInline
    value class OnCreateFolderClick(internal val shareId: ShareId) : HomeDrawerUiEvent
}

internal fun Vault.shareClickEvent(): HomeDrawerUiEvent {
    val canInvite = role.toPermissions().hasFlag(SharePermissionFlag.Admin)
    return if (shared || !canInvite) {
        HomeDrawerUiEvent.OnManageVaultClick(shareId = shareId)
    } else {
        HomeDrawerUiEvent.OnShareVaultClick(shareId = shareId)
    }
}
