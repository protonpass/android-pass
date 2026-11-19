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

package proton.android.pass.features.security.center.home.presentation

import androidx.compose.runtime.Stable
import proton.android.pass.common.api.LoadingResult
import proton.android.pass.domain.Item
import proton.android.pass.domain.Plan
import proton.android.pass.domain.PlanLimit
import proton.android.pass.domain.PlanType
import proton.android.pass.domain.UserAccessData
import proton.android.pass.domain.breach.Breach
import proton.android.pass.domain.breach.BreachDomainPeek
import proton.android.pass.domain.features.FeatureAccess
import proton.android.pass.domain.features.PaidFeature
import proton.android.pass.domain.features.resolveFeatureAccess
import proton.android.pass.securitycenter.api.CompromisedPasswordsResult
import proton.android.pass.securitycenter.api.InsecurePasswordsResult
import proton.android.pass.securitycenter.api.Missing2faResult
import proton.android.pass.securitycenter.api.ReusedPasswordsResult

@Stable
internal data class SecurityCenterHomeState(
    internal val isSentinelEnabled: Boolean,
    private val breachLoadingResult: LoadingResult<Breach>,
    private val insecurePasswordsLoadingResult: LoadingResult<InsecurePasswordsResult>,
    private val reusedPasswordsLoadingResult: LoadingResult<ReusedPasswordsResult>,
    private val missing2faResult: LoadingResult<Missing2faResult>,
    private val compromisedPasswordsLoadingResult: LoadingResult<CompromisedPasswordsResult>,
    private val excludedLoginItemsLoadingResult: LoadingResult<List<Item>>,
    private val plan: Plan,
    private val accessData: UserAccessData?
) {

    internal val monitorDarkWeb: Boolean = accessData?.monitorDarkWeb ?: false

    internal val monitorInactive2FA: Boolean = accessData?.monitorInactive2FA ?: false

    internal val monitorCompromisedPasswords: Boolean = accessData?.monitorCompromisedPasswords ?: false

    private val dataBreachesCount: Int = when (breachLoadingResult) {
        is LoadingResult.Error,
        LoadingResult.Loading -> 0

        is LoadingResult.Success -> breachLoadingResult.data.breachedEmailCount
    }

    private val hasDataBreaches: Boolean = dataBreachesCount > 0

    private val breachDomainPeek: BreachDomainPeek by lazy {
        if (hasBreachDomainPeeks) {
            breachDomainPeeks.first()
        } else {
            BreachDomainPeek(
                breachDomain = DATA_BREACHED_DOMAIN_DEFAULT,
                breachTime = DATA_BREACHED_TIME_DEFAULT
            )
        }
    }

    private val hasBreachDomainPeeks: Boolean by lazy { breachDomainPeeks.isNotEmpty() }

    private val breachDomainPeeks: List<BreachDomainPeek> by lazy {
        when (breachLoadingResult) {
            is LoadingResult.Error,
            LoadingResult.Loading -> emptyList()

            is LoadingResult.Success -> breachLoadingResult.data.domainPeeks
        }
    }

    internal val insecurePasswordsCount: Int? = when (insecurePasswordsLoadingResult) {
        is LoadingResult.Error,
        LoadingResult.Loading -> null

        is LoadingResult.Success -> insecurePasswordsLoadingResult.data.insecurePasswordsCount
    }

    internal val reusedPasswordsCount: Int? = when (reusedPasswordsLoadingResult) {
        is LoadingResult.Error,
        LoadingResult.Loading -> null

        is LoadingResult.Success -> reusedPasswordsLoadingResult.data.reusedPasswordsCount
    }

    internal val missing2faCount: Int? = when (missing2faResult) {
        is LoadingResult.Error,
        LoadingResult.Loading -> null

        is LoadingResult.Success -> missing2faResult.data.missing2faCount
    }

    internal val compromisedPasswordsCount: Int? = when (compromisedPasswordsLoadingResult) {
        is LoadingResult.Error,
        LoadingResult.Loading -> null

        is LoadingResult.Success -> compromisedPasswordsLoadingResult.data.compromisedPasswordsCount
    }

    internal val isCompromisedPasswordsPaidFeature: Boolean =
        isUpsell(PaidFeature.CompromisedPasswords)

    internal val isReusedPasswordsPaidFeature: Boolean = isUpsell(PaidFeature.ReusedPasswords)

    internal val isMissing2faPaidFeature: Boolean = isUpsell(PaidFeature.ViewMissing2fa)

    internal val excludedItemsCount: Int? = when (excludedLoginItemsLoadingResult) {
        is LoadingResult.Error,
        LoadingResult.Loading -> null

        is LoadingResult.Success -> excludedLoginItemsLoadingResult.data.size
    }

    internal val isSentinelPaidFeature: Boolean = isUpsell(PaidFeature.SentinelFree)

    internal val isSentinelUpsellDirect: Boolean =
        isSentinelPaidFeature && (plan.isPassBasic || accessData?.b2bUpsell == true)

    internal val isExcludedItemsPaidFeature: Boolean = false

    internal val darkWebMonitoring: SecurityCenterHomeDarkWebMonitoring = if (
        !isUpsell(PaidFeature.DarkWebMonitoring)
    ) {
        when {
            breachLoadingResult is LoadingResult.Loading ->
                SecurityCenterHomeDarkWebMonitoring.PaidLoading
            hasDataBreaches -> SecurityCenterHomeDarkWebMonitoring.PaidDataBreaches(dataBreachesCount)
            else -> SecurityCenterHomeDarkWebMonitoring.PaidNoDataBreaches
        }
    } else {
        when {
            breachLoadingResult is LoadingResult.Loading ->
                SecurityCenterHomeDarkWebMonitoring.FreeLoading
            hasDataBreaches -> SecurityCenterHomeDarkWebMonitoring.FreeDataBreaches(
                dataBreachedSite = breachDomainPeek.breachDomain,
                dataBreachedTime = breachDomainPeek.breachTime,
                dateBreachedEmail = DATA_BREACHED_EMAIL_DEFAULT,
                dataBreachedPassword = DATA_BREACHED_PASSWORD_DEFAULT
            )

            else -> SecurityCenterHomeDarkWebMonitoring.FreeNoDataBreaches
        }
    }

    private fun isUpsell(feature: PaidFeature): Boolean =
        resolveFeatureAccess(feature, plan, accessData, isSentinelEnabled) == FeatureAccess.Upsell

    internal companion object {

        internal val Initial: SecurityCenterHomeState = SecurityCenterHomeState(
            isSentinelEnabled = false,
            breachLoadingResult = LoadingResult.Loading,
            insecurePasswordsLoadingResult = LoadingResult.Loading,
            reusedPasswordsLoadingResult = LoadingResult.Loading,
            missing2faResult = LoadingResult.Loading,
            compromisedPasswordsLoadingResult = LoadingResult.Loading,
            excludedLoginItemsLoadingResult = LoadingResult.Loading,
            plan = Plan(
                planType = PlanType.Unknown(),
                hideUpgrade = false,
                vaultLimit = PlanLimit.Unlimited,
                aliasLimit = PlanLimit.Unlimited,
                totpLimit = PlanLimit.Unlimited,
                updatedAt = 0
            ),
            accessData = null
        )

        private const val DATA_BREACHED_DOMAIN_DEFAULT = ""
        private val DATA_BREACHED_TIME_DEFAULT = System.currentTimeMillis()

        // This constants are arbitrary values since only will be use for blurry effect on the UI
        private const val DATA_BREACHED_EMAIL_DEFAULT = "breached@email.com"
        private const val DATA_BREACHED_PASSWORD_DEFAULT = "breachedPass"

    }

}
