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


package proton.android.pass.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ShareId
import proton.android.pass.searchoptions.api.VaultSelectionOption

class HomeTabResetTest {

    private val shareId = ShareId("share-id")
    private val folder = VaultSelectionOption.Folder(shareId, FolderId("folder-id"))

    @Test
    fun `resets to the vault when home is tapped while already on home`() {
        val result = homeTabResetSelection(
            isFolderNavigationEnabled = true,
            wasHomeAlreadySelected = true,
            currentSelection = folder
        )

        assertThat(result).isEqualTo(VaultSelectionOption.Vault(shareId))
    }

    @Test
    fun `does not reset when coming from another tab`() {
        val result = homeTabResetSelection(
            isFolderNavigationEnabled = true,
            wasHomeAlreadySelected = false,
            currentSelection = folder
        )

        assertThat(result).isNull()
    }

    @Test
    fun `does not reset when the flag is off`() {
        val result = homeTabResetSelection(
            isFolderNavigationEnabled = false,
            wasHomeAlreadySelected = true,
            currentSelection = folder
        )

        assertThat(result).isNull()
    }

    @Test
    fun `does not reset when the selection is not a folder`() {
        val result = homeTabResetSelection(
            isFolderNavigationEnabled = true,
            wasHomeAlreadySelected = true,
            currentSelection = VaultSelectionOption.AllVaults
        )

        assertThat(result).isNull()
    }
}
