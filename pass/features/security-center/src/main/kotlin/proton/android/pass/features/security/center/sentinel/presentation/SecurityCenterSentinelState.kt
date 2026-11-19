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

import androidx.compose.runtime.Stable
import proton.android.pass.composecomponents.impl.uievents.IsLoadingState
import proton.android.pass.domain.Plan
import proton.android.pass.domain.PlanLimit
import proton.android.pass.domain.PlanType
import proton.android.pass.domain.UserAccessData
import proton.android.pass.domain.features.FeatureAccess
import proton.android.pass.domain.features.PaidFeature
import proton.android.pass.domain.features.resolveFeatureAccess
import proton.android.pass.features.security.center.sentinel.ui.SecurityCenterSentinelUiEvent

@Stable
internal data class SecurityCenterSentinelState(
    internal val isSentinelEnabled: Boolean,
    internal val event: SecurityCenterSentinelEvent,
    internal val isLoadingState: IsLoadingState,
    private val plan: Plan,
    internal val canEnableSentinel: Boolean?,
    private val accessData: UserAccessData? = null
) {

    internal val isFreeUser: Boolean =
        resolveFeatureAccess(PaidFeature.SentinelFree, plan, accessData, isSentinelEnabled) ==
            FeatureAccess.Upsell

    internal val primaryUiEvent: SecurityCenterSentinelUiEvent? = when {
        isFreeUser -> SecurityCenterSentinelUiEvent.OnUpsell(PaidFeature.SentinelFree)
        isSentinelEnabled -> SecurityCenterSentinelUiEvent.OnDisableSentinel
        canEnableSentinel == true -> SecurityCenterSentinelUiEvent.OnEnableSentinel
        canEnableSentinel == false ->
            SecurityCenterSentinelUiEvent.OnUpsell(PaidFeature.SentinelEssential)

        else -> null
    }

    internal companion object {

        internal val Initial: SecurityCenterSentinelState = SecurityCenterSentinelState(
            isSentinelEnabled = false,
            event = SecurityCenterSentinelEvent.Idle,
            isLoadingState = IsLoadingState.NotLoading,
            plan = Plan(
                planType = PlanType.Unknown(),
                hideUpgrade = false,
                vaultLimit = PlanLimit.Unlimited,
                aliasLimit = PlanLimit.Unlimited,
                totpLimit = PlanLimit.Unlimited,
                updatedAt = 0
            ),
            canEnableSentinel = null
        )

    }

}
