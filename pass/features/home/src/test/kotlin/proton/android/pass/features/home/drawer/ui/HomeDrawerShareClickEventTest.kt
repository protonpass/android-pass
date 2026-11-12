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

package proton.android.pass.features.home.drawer.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.domain.ShareFlags
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.ShareRole
import proton.android.pass.domain.UserId
import proton.android.pass.domain.Vault
import proton.android.pass.domain.VaultId
import java.util.Date

internal class HomeDrawerShareClickEventTest {

    @Test
    fun `viewer on unshared vault goes to manage vault`() {
        val event = vault(role = ShareRole.Read, shared = false).shareClickEvent()

        assertThat(event).isEqualTo(HomeDrawerUiEvent.OnManageVaultClick(SHARE_ID))
    }

    @Test
    fun `viewer on shared vault goes to manage vault`() {
        val event = vault(role = ShareRole.Read, shared = true).shareClickEvent()

        assertThat(event).isEqualTo(HomeDrawerUiEvent.OnManageVaultClick(SHARE_ID))
    }

    @Test
    fun `editor on unshared vault goes to manage vault`() {
        val event = vault(role = ShareRole.Write, shared = false).shareClickEvent()

        assertThat(event).isEqualTo(HomeDrawerUiEvent.OnManageVaultClick(SHARE_ID))
    }

    @Test
    fun `admin on unshared vault goes to share vault`() {
        val event = vault(role = ShareRole.Admin, shared = false).shareClickEvent()

        assertThat(event).isEqualTo(HomeDrawerUiEvent.OnShareVaultClick(SHARE_ID))
    }

    @Test
    fun `admin on shared vault goes to manage vault`() {
        val event = vault(role = ShareRole.Admin, shared = true).shareClickEvent()

        assertThat(event).isEqualTo(HomeDrawerUiEvent.OnManageVaultClick(SHARE_ID))
    }

    private fun vault(role: ShareRole, shared: Boolean) = Vault(
        userId = UserId("user-id"),
        shareId = SHARE_ID,
        vaultId = VaultId("vault-id"),
        name = "vault",
        role = role,
        shared = shared,
        createTime = Date(),
        shareFlags = ShareFlags(0)
    )

    private companion object {
        val SHARE_ID = ShareId("share-id")
    }
}
