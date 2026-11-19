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

package proton.android.pass.features.security.center.home.presentation

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.common.api.LoadingResult
import proton.android.pass.data.fakes.repositories.FakeSentinelRepository
import proton.android.pass.data.fakes.usecases.FakeGetUserPlan
import proton.android.pass.data.fakes.usecases.FakeObserveItems
import proton.android.pass.data.fakes.usecases.FakeObserveUserAccessData
import proton.android.pass.data.fakes.usecases.breach.FakeObserveAllBreachByUserId
import proton.android.pass.notifications.fakes.FakeSnackbarDispatcher
import proton.android.pass.preferences.FakeFeatureFlagsPreferenceRepository
import proton.android.pass.securitycenter.api.ObserveSecurityAnalysis
import proton.android.pass.securitycenter.api.SecurityAnalysis
import proton.android.pass.securitycenter.fakes.sentinel.FakeObserveIsSentinelEnabled
import proton.android.pass.telemetry.fakes.FakeTelemetryManager
import proton.android.pass.test.MainDispatcherRule
import proton.android.pass.test.domain.UserAccessDataTestFactory
import proton.android.pass.test.domain.plans.PlanTestFactory

internal class SecurityCenterHomeViewModelTest {

    @get:Rule
    internal val dispatcherRule = MainDispatcherRule()

    private lateinit var observeItems: FakeObserveItems
    private lateinit var observeAllBreachByUserId: FakeObserveAllBreachByUserId
    private lateinit var getUserPlan: FakeGetUserPlan
    private lateinit var observeUserAccessData: FakeObserveUserAccessData

    @Before
    internal fun setUp() {
        observeItems = FakeObserveItems()
        observeAllBreachByUserId = FakeObserveAllBreachByUserId()
        getUserPlan = FakeGetUserPlan()
        observeUserAccessData = FakeObserveUserAccessData()
    }

    @Test
    internal fun `basic user with every monitor flag off sees the monitor upsells`() = runTest {
        getUserPlan.setResult(Result.success(PlanTestFactory.basic()))
        observeUserAccessData.sendValue(basicAccessData())
        val viewModel = viewModel()

        viewModel.state.test {
            observeItems.emitValue(emptyList())
            observeAllBreachByUserId.emitDefault()

            val state = expectMostRecentItem()
            assertThat(state.monitorDarkWeb).isFalse()
            assertThat(state.monitorCompromisedPasswords).isFalse()
            assertThat(state.isCompromisedPasswordsPaidFeature).isTrue()
            assertThat(state.isMissing2faPaidFeature).isTrue()
            assertThat(state.darkWebMonitoring)
                .isEqualTo(SecurityCenterHomeDarkWebMonitoring.FreeNoDataBreaches)
        }
    }

    @Test
    internal fun `basic user with every monitor flag on sees the monitor features`() = runTest {
        getUserPlan.setResult(Result.success(PlanTestFactory.basic()))
        observeUserAccessData.sendValue(
            UserAccessDataTestFactory.create(
                monitorInactive2FA = true,
                monitorDarkWeb = true,
                monitorCompromisedPasswords = true
            )
        )
        val viewModel = viewModel()

        viewModel.state.test {
            observeItems.emitValue(emptyList())
            observeAllBreachByUserId.emitDefault()

            val state = expectMostRecentItem()
            assertThat(state.monitorInactive2FA).isTrue()
            assertThat(state.isCompromisedPasswordsPaidFeature).isFalse()
            assertThat(state.isMissing2faPaidFeature).isFalse()
            assertThat(state.darkWebMonitoring)
                .isEqualTo(SecurityCenterHomeDarkWebMonitoring.PaidNoDataBreaches)
        }
    }

    @Test
    internal fun `user flagged for b2b upsell sees sentinel as a paid feature`() = runTest {
        getUserPlan.setResult(Result.success(PlanTestFactory.basic()))
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(b2bUpsell = true))
        val viewModel = viewModel()

        viewModel.state.test {
            observeItems.emitValue(emptyList())
            observeAllBreachByUserId.emitDefault()

            assertThat(expectMostRecentItem().isSentinelPaidFeature).isTrue()
        }
    }

    @Test
    internal fun `paid user without b2b upsell flag keeps sentinel unlocked`() = runTest {
        getUserPlan.setResult(Result.success(PlanTestFactory.basic()))
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(b2bUpsell = false))
        val viewModel = viewModel()

        viewModel.state.test {
            observeItems.emitValue(emptyList())
            observeAllBreachByUserId.emitDefault()

            assertThat(expectMostRecentItem().isSentinelPaidFeature).isFalse()
        }
    }

    private fun basicAccessData() = UserAccessDataTestFactory.create(
        monitorInactive2FA = false,
        monitorDarkWeb = false,
        monitorCompromisedPasswords = false
    )

    private fun viewModel() = SecurityCenterHomeViewModel(
        observeItems = observeItems,
        observeAllBreachByUserId = observeAllBreachByUserId,
        observeSecurityAnalysis = LoadingSecurityAnalysis,
        observeIsSentinelEnabled = FakeObserveIsSentinelEnabled(FakeSentinelRepository()),
        getUserPlan = getUserPlan,
        observeUserAccessData = observeUserAccessData,
        telemetryManager = FakeTelemetryManager(),
        featureFlagsPreferencesRepository = FakeFeatureFlagsPreferenceRepository(),
        snackbarDispatcher = FakeSnackbarDispatcher()
    )

    private object LoadingSecurityAnalysis : ObserveSecurityAnalysis {
        override fun invoke(): Flow<SecurityAnalysis> = flowOf(
            SecurityAnalysis(
                breachedData = LoadingResult.Loading,
                reusedPasswords = LoadingResult.Loading,
                insecurePasswords = LoadingResult.Loading,
                missing2fa = LoadingResult.Loading,
                compromisedPasswords = LoadingResult.Loading
            )
        )
    }
}
