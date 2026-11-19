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

package proton.android.pass.features.attachments.storagefull

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.data.api.usecases.UpsellAudience
import proton.android.pass.features.attachments.storagefull.presentation.StorageFullClickAction
import proton.android.pass.features.attachments.storagefull.presentation.StorageFullState
import proton.android.pass.features.attachments.storagefull.presentation.clickAction

class StorageFullClickActionTest {

    @Test
    fun `admin that can upgrade opens the admin web page`() {
        assertThat(success(UpsellAudience.Admin, canUpgrade = true).clickAction())
            .isEqualTo(StorageFullClickAction.AdminWeb)
    }

    @Test
    fun `admin that cannot upgrade opens the admin web page`() {
        assertThat(success(UpsellAudience.Admin, canUpgrade = false).clickAction())
            .isEqualTo(StorageFullClickAction.AdminWeb)
    }

    @Test
    fun `member does nothing even when upgrade is available`() {
        assertThat(success(UpsellAudience.Member, canUpgrade = true).clickAction())
            .isEqualTo(StorageFullClickAction.None)
    }

    @Test
    fun `consumer that can upgrade navigates in-app`() {
        assertThat(success(UpsellAudience.None, canUpgrade = true).clickAction())
            .isEqualTo(StorageFullClickAction.InAppUpgrade)
    }

    @Test
    fun `consumer that cannot upgrade opens the consumer web page`() {
        assertThat(success(UpsellAudience.None, canUpgrade = false).clickAction())
            .isEqualTo(StorageFullClickAction.ConsumerWeb)
    }

    private fun success(audience: UpsellAudience, canUpgrade: Boolean) = StorageFullState.Success(
        used = 1L,
        quota = 1L,
        canUpgrade = canUpgrade,
        upsellAudience = audience
    )
}
