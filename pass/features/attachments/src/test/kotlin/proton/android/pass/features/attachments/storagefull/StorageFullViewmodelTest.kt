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

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.data.api.usecases.UpgradeInfo
import proton.android.pass.data.api.usecases.UpsellAudience
import proton.android.pass.data.fakes.usecases.FakeObserveUpgradeInfo
import proton.android.pass.data.fakes.usecases.FakeObserveUserAccessData
import proton.android.pass.domain.Plan
import proton.android.pass.domain.PlanLimit
import proton.android.pass.domain.PlanType
import proton.android.pass.features.attachments.storagefull.presentation.StorageFullState
import proton.android.pass.features.attachments.storagefull.presentation.StorageFullViewmodel
import proton.android.pass.test.MainDispatcherRule
import proton.android.pass.test.domain.UserAccessDataTestFactory

internal class StorageFullViewmodelTest {

    @get:Rule
    val dispatcherRule = MainDispatcherRule()

    private lateinit var observeUserAccessData: FakeObserveUserAccessData
    private lateinit var observeUpgradeInfo: FakeObserveUpgradeInfo
    private lateinit var instance: StorageFullViewmodel

    @Before
    fun setup() {
        observeUserAccessData = FakeObserveUserAccessData()
        observeUpgradeInfo = FakeObserveUpgradeInfo()
        instance = StorageFullViewmodel(observeUserAccessData, observeUpgradeInfo)
    }

    @Test
    fun `admin does not get the in-app consumer upgrade when it is unavailable`() = runTest {
        val state = successFor(UpsellAudience.Admin, isUpgradeAvailable = false)

        assertThat(state.canUpgrade).isFalse()
        assertThat(state.upsellAudience).isEqualTo(UpsellAudience.Admin)
    }

    @Test
    fun `member cannot upgrade and is flagged as member`() = runTest {
        val state = successFor(UpsellAudience.Member, isUpgradeAvailable = false)

        assertThat(state.canUpgrade).isFalse()
        assertThat(state.upsellAudience).isEqualTo(UpsellAudience.Member)
    }

    @Test
    fun `no audience keeps the consumer upgrade behaviour`() = runTest {
        assertThat(successFor(UpsellAudience.None, isUpgradeAvailable = true).canUpgrade).isTrue()
    }

    @Test
    fun `no audience and no upgrade available cannot upgrade`() = runTest {
        assertThat(successFor(UpsellAudience.None, isUpgradeAvailable = false).canUpgrade).isFalse()
    }

    private suspend fun successFor(audience: UpsellAudience, isUpgradeAvailable: Boolean): StorageFullState.Success {
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create())
        observeUpgradeInfo.setResult(upgradeInfo(audience, isUpgradeAvailable))
        var result: StorageFullState.Success? = null
        instance.state.test {
            while (result == null) {
                result = awaitItem() as? StorageFullState.Success
            }
        }
        return requireNotNull(result)
    }

    private fun upgradeInfo(audience: UpsellAudience, isUpgradeAvailable: Boolean) = UpgradeInfo(
        plan = Plan(
            planType = PlanType.Paid.Plus(name = "internal", displayName = "testplan"),
            vaultLimit = PlanLimit.Unlimited,
            aliasLimit = PlanLimit.Unlimited,
            totpLimit = PlanLimit.Unlimited,
            updatedAt = 0,
            hideUpgrade = !isUpgradeAvailable
        ),
        isUpgradeAvailable = isUpgradeAvailable,
        isSubscriptionAvailable = false,
        totalVaults = 0,
        totalAlias = 0,
        totalTotp = 0,
        upsellAudience = audience
    )
}
