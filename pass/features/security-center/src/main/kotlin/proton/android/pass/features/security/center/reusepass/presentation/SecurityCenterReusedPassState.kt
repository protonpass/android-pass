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

package proton.android.pass.features.security.center.reusepass.presentation

import androidx.compose.runtime.Stable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import me.proton.core.crypto.common.keystore.EncryptedString
import proton.android.pass.commonuimodels.api.ItemUiModel
import proton.android.pass.domain.ShareIcon
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.Vault

internal sealed interface SecurityCenterReusedPassEvent {
    data object Idle : SecurityCenterReusedPassEvent

    data object OnUpsell : SecurityCenterReusedPassEvent
}

@Stable
internal data class SecurityCenterReusedPassState(
    internal val reusedPasswords: ImmutableList<SecurityCenterReusedPassGroup>,
    internal val isLoading: Boolean,
    internal val canLoadExternalImages: Boolean,
    private val groupedVaults: Map<ShareId, Vault>,
    internal val event: SecurityCenterReusedPassEvent
) {

    internal val shouldNavigateBack =
        !isLoading && reusedPasswords.sumOf { it.itemUiModels.size } == 0

    internal fun getShareIcon(shareId: ShareId): ShareIcon? = groupedVaults[shareId]?.icon

    internal companion object {

        internal val Initial: SecurityCenterReusedPassState = SecurityCenterReusedPassState(
            reusedPasswords = persistentListOf(),
            isLoading = true,
            canLoadExternalImages = false,
            groupedVaults = emptyMap(),
            event = SecurityCenterReusedPassEvent.Idle
        )

    }

}

@Stable
internal data class SecurityCenterReusedPassGroup(
    internal val key: EncryptedString,
    internal val reusedPasswordsCount: Int,
    internal val itemUiModels: ImmutableList<ItemUiModel>
)
