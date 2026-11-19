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

package proton.android.pass.features.security.center.sentinel.presentation

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.domain.features.PaidFeature
import proton.android.pass.features.security.center.sentinel.ui.SecurityCenterSentinelUiEvent
import proton.android.pass.test.domain.UserAccessDataTestFactory
import proton.android.pass.test.domain.plans.PlanTestFactory

internal class SecurityCenterSentinelStateTest {

    private val paidPlan = PlanTestFactory.basic()

    @Test
    internal fun `enabled sentinel on a b2b upsell user is disabled instead of upsold`() {
        val state = SecurityCenterSentinelStateTestFactory.create(
            isSentinelEnabled = true,
            plan = paidPlan,
            canEnableSentinel = false,
            accessData = UserAccessDataTestFactory.create(b2bUpsell = true)
        )

        assertThat(state.primaryUiEvent).isEqualTo(SecurityCenterSentinelUiEvent.OnDisableSentinel)
    }

    @Test
    internal fun `disabled sentinel on a b2b upsell user opens the upsell`() {
        val state = SecurityCenterSentinelStateTestFactory.create(
            isSentinelEnabled = false,
            plan = paidPlan,
            canEnableSentinel = true,
            accessData = UserAccessDataTestFactory.create(b2bUpsell = true)
        )

        assertThat(state.primaryUiEvent)
            .isEqualTo(SecurityCenterSentinelUiEvent.OnUpsell(PaidFeature.SentinelFree))
    }

    @Test
    internal fun `enabled sentinel is disabled even when it cannot be enabled`() {
        val state = paidState(
            isSentinelEnabled = true,
            canEnableSentinel = false
        )

        assertThat(state.primaryUiEvent).isEqualTo(SecurityCenterSentinelUiEvent.OnDisableSentinel)
    }

    @Test
    internal fun `disabled sentinel is enabled when the plan allows it`() {
        val state = paidState(isSentinelEnabled = false, canEnableSentinel = true)

        assertThat(state.primaryUiEvent).isEqualTo(SecurityCenterSentinelUiEvent.OnEnableSentinel)
    }

    @Test
    internal fun `disabled sentinel opens the essential upsell when it cannot be enabled`() {
        val state = paidState(isSentinelEnabled = false, canEnableSentinel = false)

        assertThat(state.primaryUiEvent)
            .isEqualTo(SecurityCenterSentinelUiEvent.OnUpsell(PaidFeature.SentinelEssential))
    }

    private fun paidState(isSentinelEnabled: Boolean, canEnableSentinel: Boolean): SecurityCenterSentinelState =
        SecurityCenterSentinelStateTestFactory.create(
            isSentinelEnabled = isSentinelEnabled,
            plan = paidPlan,
            canEnableSentinel = canEnableSentinel
        )

}
