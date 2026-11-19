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

package proton.android.pass.features.security.center.sentinel.presentation

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.data.fakes.repositories.FakeSentinelRepository
import proton.android.pass.data.fakes.usecases.FakeGetUserPlan
import proton.android.pass.data.fakes.usecases.FakeObserveUserAccessData
import proton.android.pass.notifications.fakes.FakeSnackbarDispatcher
import proton.android.pass.securitycenter.fakes.sentinel.FakeDisableSentinel
import proton.android.pass.securitycenter.fakes.sentinel.FakeEnableSentinel
import proton.android.pass.securitycenter.fakes.sentinel.FakeObserveCanEnableSentinel
import proton.android.pass.securitycenter.fakes.sentinel.FakeObserveIsSentinelEnabled
import proton.android.pass.test.MainDispatcherRule
import proton.android.pass.test.domain.UserAccessDataTestFactory
import proton.android.pass.test.domain.plans.PlanTestFactory

internal class SecurityCenterSentinelViewModelTest {

    @get:Rule
    internal val dispatcherRule = MainDispatcherRule()

    private lateinit var observeIsSentinelEnabled: FakeObserveIsSentinelEnabled
    private lateinit var observeCanEnableSentinel: FakeObserveCanEnableSentinel
    private lateinit var getUserPlan: FakeGetUserPlan
    private lateinit var observeUserAccessData: FakeObserveUserAccessData
    private lateinit var sentinelRepository: FakeSentinelRepository
    private lateinit var enableSentinel: FakeEnableSentinel
    private lateinit var disableSentinel: FakeDisableSentinel
    private lateinit var snackbarDispatcher: FakeSnackbarDispatcher

    @Before
    internal fun setUp() {
        sentinelRepository = FakeSentinelRepository()
        observeIsSentinelEnabled = FakeObserveIsSentinelEnabled(sentinelRepository)
        enableSentinel = FakeEnableSentinel(sentinelRepository)
        disableSentinel = FakeDisableSentinel(sentinelRepository)
        getUserPlan = FakeGetUserPlan()
        observeUserAccessData = FakeObserveUserAccessData()
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create())
        observeCanEnableSentinel = FakeObserveCanEnableSentinel(sentinelRepository)
        snackbarDispatcher = FakeSnackbarDispatcher()
    }

    @Test
    internal fun `WHEN view model is initialized THEN emits initial state`() = runTest {
        val expectedState = SecurityCenterSentinelStateTestFactory.create(
            plan = FakeGetUserPlan.DEFAULT_PLAN
        )

        createViewModel().let { viewModel ->
            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(expectedState)
            }
        }
    }

    @Test
    internal fun `WHEN learn more THEN emits OnLearnMore event`() = runTest {
        val plan = PlanTestFactory.create()
        getUserPlan.setResult(Result.success(plan))
        val expectedState = SecurityCenterSentinelStateTestFactory.create(
            event = SecurityCenterSentinelEvent.OnLearnMore,
            plan = plan
        )
        createViewModel().let { viewModel ->
            viewModel.onLearnMore()

            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(expectedState)
            }
        }
    }

    @Test
    internal fun `WHEN enabling sentinel THEN emits OnSentinelEnableSuccess event`() = runTest {
        val plan = PlanTestFactory.create()
        getUserPlan.setResult(Result.success(plan))
        val expectedState = SecurityCenterSentinelStateTestFactory.create(
            isSentinelEnabled = true,
            event = SecurityCenterSentinelEvent.OnSentinelEnableSuccess,
            plan = plan
        )

        createViewModel().let { viewModel ->
            viewModel.onEnableSentinel()

            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(expectedState)
            }
        }
    }

    @Test
    internal fun `WHEN disabling sentinel THEN emits OnSentinelDisableSuccess event`() = runTest {
        val plan = PlanTestFactory.create()
        getUserPlan.setResult(Result.success(plan))
        val expectedState = SecurityCenterSentinelStateTestFactory.create(
            isSentinelEnabled = false,
            event = SecurityCenterSentinelEvent.OnSentinelDisableSuccess,
            plan = plan
        )

        createViewModel().let { viewModel ->
            viewModel.onDisableSentinel()

            viewModel.state.test {
                assertThat(awaitItem()).isEqualTo(expectedState)
            }
        }
    }

    @Test
    internal fun `GIVEN b2b upsell user on a paid plan WHEN observing THEN sentinel is treated as an upsell`() =
        runTest {
            getUserPlan.setResult(Result.success(PlanTestFactory.basic()))
            observeUserAccessData.sendValue(UserAccessDataTestFactory.create(b2bUpsell = true))

            createViewModel().state.test {
                assertThat(expectMostRecentItem().isFreeUser).isTrue()
            }
        }

    @Test
    internal fun `GIVEN b2b upsell user with sentinel enabled WHEN observing THEN sentinel can be disabled`() =
        runTest {
            getUserPlan.setResult(Result.success(PlanTestFactory.basic()))
            observeUserAccessData.sendValue(UserAccessDataTestFactory.create(b2bUpsell = true))
            sentinelRepository.enableSentinel()

            createViewModel().state.test {
                val state = expectMostRecentItem()
                assertThat(state.isSentinelEnabled).isTrue()
                assertThat(state.isFreeUser).isFalse()
            }
        }

    @Test
    internal fun `GIVEN b2b upsell user with sentinel disabled WHEN observing THEN sentinel stays an upsell`() =
        runTest {
            getUserPlan.setResult(Result.success(PlanTestFactory.basic()))
            observeUserAccessData.sendValue(UserAccessDataTestFactory.create(b2bUpsell = true))
            sentinelRepository.disableSentinel()

            createViewModel().state.test {
                val state = expectMostRecentItem()
                assertThat(state.isSentinelEnabled).isFalse()
                assertThat(state.isFreeUser).isTrue()
            }
        }

    @Test
    internal fun `GIVEN paid user without b2b upsell WHEN observing THEN sentinel is not an upsell`() = runTest {
        getUserPlan.setResult(Result.success(PlanTestFactory.basic()))
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(b2bUpsell = false))

        createViewModel().state.test {
            assertThat(expectMostRecentItem().isFreeUser).isFalse()
        }
    }

    private fun createViewModel() = SecurityCenterSentinelViewModel(
        observeIsSentinelEnabled = observeIsSentinelEnabled,
        enableSentinel = enableSentinel,
        disableSentinel = disableSentinel,
        snackbarDispatcher = snackbarDispatcher,
        observeUserPlan = getUserPlan,
        observeUserAccessData = observeUserAccessData,
        observeCanEnableSentinel = observeCanEnableSentinel
    )

}
