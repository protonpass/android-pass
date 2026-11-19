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

package proton.android.pass.domain.features

import proton.android.pass.domain.Plan
import proton.android.pass.domain.PlanType
import proton.android.pass.domain.UserAccessData

sealed interface FeatureAccess {
    data object Allowed : FeatureAccess
    data object Upsell : FeatureAccess
    data object Hidden : FeatureAccess
}

fun resolveFeatureAccess(
    feature: PaidFeature,
    plan: Plan,
    accessData: UserAccessData?,
    isSentinelEnabled: Boolean = false
): FeatureAccess = when (feature) {
    PaidFeature.CompromisedPasswords ->
        upsellUnless(plan.isPaidPlan && accessData?.monitorCompromisedPasswords == true)

    PaidFeature.ReusedPasswords ->
        upsellUnless(accessData?.monitorReusedPasswords != false)

    PaidFeature.DarkWebMonitoring ->
        upsellUnless(plan.isPaidPlan && accessData?.monitorDarkWeb == true)

    PaidFeature.ViewMissing2fa ->
        upsellUnless(!plan.isPaidPlan || accessData?.monitorInactive2FA == true)

    PaidFeature.SentinelFree -> {
        val b2bLocked = accessData?.b2bUpsell == true && !isSentinelEnabled
        val planLocked = plan.planType is PlanType.Free || plan.planType is PlanType.Unknown
        upsellUnless(!b2bLocked && !planLocked)
    }

    PaidFeature.FileAttachments -> resolveAttachments(plan, accessData)

    PaidFeature.AdvanceAliasManagement,
    PaidFeature.ItemSharing,
    PaidFeature.SecureLinks,
    PaidFeature.SentinelEssential -> error("Entitlement for $feature is not resolved here")
}

private fun upsellUnless(allowed: Boolean): FeatureAccess = if (allowed) {
    FeatureAccess.Allowed
} else {
    FeatureAccess.Upsell
}

private fun resolveAttachments(plan: Plan, accessData: UserAccessData?): FeatureAccess {
    val needsUpgrade = accessData?.storageAllowed == false
    val canUpgrade = !plan.hideUpgrade || accessData?.b2bUpsell == true && needsUpgrade
    return when {
        canUpgrade && needsUpgrade -> FeatureAccess.Upsell
        !canUpgrade && !needsUpgrade -> FeatureAccess.Allowed
        else -> FeatureAccess.Hidden
    }
}
