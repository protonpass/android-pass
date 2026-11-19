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

import proton.android.pass.composecomponents.impl.uievents.IsLoadingState
import proton.android.pass.domain.Plan
import proton.android.pass.domain.PlanType
import proton.android.pass.domain.UserAccessData
import proton.android.pass.test.domain.UserAccessDataTestFactory
import proton.android.pass.test.domain.plans.PlanTestFactory

internal object SecurityCenterSentinelStateTestFactory {

    internal fun create(
        isSentinelEnabled: Boolean = false,
        event: SecurityCenterSentinelEvent = SecurityCenterSentinelEvent.Idle,
        isLoadingState: IsLoadingState = IsLoadingState.NotLoading,
        plan: Plan = PlanTestFactory.create(planType = PlanType.Unknown()),
        canEnableSentinel: Boolean = false,
        accessData: UserAccessData? = UserAccessDataTestFactory.create()
    ): SecurityCenterSentinelState = SecurityCenterSentinelState(
        isSentinelEnabled = isSentinelEnabled,
        event = event,
        isLoadingState = isLoadingState,
        plan = plan,
        canEnableSentinel = canEnableSentinel,
        accessData = accessData
    )

}
