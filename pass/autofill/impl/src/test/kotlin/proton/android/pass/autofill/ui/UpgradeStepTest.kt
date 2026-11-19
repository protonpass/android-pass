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

package proton.android.pass.autofill.ui

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Test
import proton.android.pass.data.api.usecases.ObserveUpgradeInfo
import proton.android.pass.data.api.usecases.UpgradeAction
import proton.android.pass.data.api.usecases.UpgradeInfo
import proton.android.pass.data.api.usecases.UpsellAudience
import proton.android.pass.data.fakes.usecases.FakeObserveUpgradeInfo
import proton.android.pass.domain.UserId

class UpgradeStepTest {

    @Test
    fun `admin opens admin web regardless of payment support or warning`() {
        listOf(true, false).forEach { payment ->
            listOf(true, false).forEach { warning ->
                assertThat(resolveUpgradeStep(UpgradeAction.AdminWeb, payment, warning))
                    .isEqualTo(UpgradeStep.AdminWeb)
            }
        }
    }

    @Test
    fun `member is asked to contact admin regardless of payment support or warning`() {
        listOf(true, false).forEach { payment ->
            listOf(true, false).forEach { warning ->
                assertThat(resolveUpgradeStep(UpgradeAction.ContactAdmin, payment, warning))
                    .isEqualTo(UpgradeStep.ContactAdmin)
            }
        }
    }

    @Test
    fun `consumer flow uses in-app upsell when payments are supported`() {
        assertThat(resolveUpgradeStep(UpgradeAction.InApp, true, true))
            .isEqualTo(UpgradeStep.InAppUpsell)
    }

    @Test
    fun `consumer flow shows reload warning first when payments are not supported`() {
        assertThat(resolveUpgradeStep(UpgradeAction.InApp, false, true))
            .isEqualTo(UpgradeStep.ReloadWarning)
    }

    @Test
    fun `consumer flow opens consumer web once warning was shown`() {
        assertThat(resolveUpgradeStep(UpgradeAction.None, false, false))
            .isEqualTo(UpgradeStep.ConsumerWeb)
    }

    @Test
    fun `observed upgrade action follows the audience`() = runTest {
        val fake = FakeObserveUpgradeInfo()
        fake.setResult(FakeObserveUpgradeInfo.DEFAULT.copy(upsellAudience = UpsellAudience.Admin))
        assertThat(fake.observeUpgradeAction().first()).isEqualTo(UpgradeAction.AdminWeb)

        fake.setResult(FakeObserveUpgradeInfo.DEFAULT.copy(upsellAudience = UpsellAudience.Member))
        assertThat(fake.observeUpgradeAction().first()).isEqualTo(UpgradeAction.ContactAdmin)
    }

    @Test
    fun `observed upgrade action falls back to in-app when upgrade info fails`() = runTest {
        val failing = object : ObserveUpgradeInfo {
            override fun invoke(userId: UserId?): Flow<UpgradeInfo> = flow {
                throw IllegalStateException("upgrade info unavailable")
            }
        }

        assertThat(failing.observeUpgradeAction().toList()).containsExactly(UpgradeAction.InApp)
    }
}
