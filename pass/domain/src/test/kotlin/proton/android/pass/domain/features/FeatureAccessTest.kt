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

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.domain.Plan
import proton.android.pass.domain.PlanLimit
import proton.android.pass.domain.PlanType
import proton.android.pass.domain.UserAccessData

class FeatureAccessTest {

    private val free = plan(PlanType.Free("free", "Free"), hideUpgrade = false)
    private val unknown = plan(PlanType.Unknown(), hideUpgrade = false)
    private val plus = plan(PlanType.Paid.Plus("plus", "Plus"), hideUpgrade = true)
    private val business = plan(PlanType.Paid.Business("business", "Business"), hideUpgrade = true)
    private val basic = plan(PlanType.Paid.Plus("passbasic2026", "Pass Basic"), hideUpgrade = true)

    @Test
    fun `compromised passwords need a paid plan and the flag`() {
        val feature = PaidFeature.CompromisedPasswords
        assertThat(resolve(feature, plus, access())).isEqualTo(FeatureAccess.Allowed)
        assertThat(resolve(feature, plus, access(monitorCompromisedPasswords = false)))
            .isEqualTo(FeatureAccess.Upsell)
        assertThat(resolve(feature, free, access())).isEqualTo(FeatureAccess.Upsell)
        assertThat(resolve(feature, plus, null)).isEqualTo(FeatureAccess.Upsell)
    }

    @Test
    fun `reused passwords follow the flag regardless of plan`() {
        val feature = PaidFeature.ReusedPasswords
        assertThat(resolve(feature, business, access())).isEqualTo(FeatureAccess.Allowed)
        assertThat(resolve(feature, basic, access())).isEqualTo(FeatureAccess.Allowed)
        assertThat(resolve(feature, free, access())).isEqualTo(FeatureAccess.Allowed)
        assertThat(resolve(feature, basic, access(monitorDeduplication = false)))
            .isEqualTo(FeatureAccess.Allowed)
        assertThat(resolve(feature, plus, access(monitorReusedPasswords = false)))
            .isEqualTo(FeatureAccess.Upsell)
        assertThat(resolve(feature, plus, null)).isEqualTo(FeatureAccess.Allowed)
    }

    @Test
    fun `dark web needs a paid plan and the flag`() {
        val feature = PaidFeature.DarkWebMonitoring
        assertThat(resolve(feature, plus, access())).isEqualTo(FeatureAccess.Allowed)
        assertThat(resolve(feature, basic, access(monitorDarkWeb = false)))
            .isEqualTo(FeatureAccess.Upsell)
        assertThat(resolve(feature, free, access())).isEqualTo(FeatureAccess.Upsell)
        assertThat(resolve(feature, plus, null)).isEqualTo(FeatureAccess.Upsell)
    }

    @Test
    fun `missing 2fa is only gated for paid plans without the flag`() {
        val feature = PaidFeature.ViewMissing2fa
        assertThat(resolve(feature, plus, access())).isEqualTo(FeatureAccess.Allowed)
        assertThat(resolve(feature, basic, access(monitorInactive2FA = false)))
            .isEqualTo(FeatureAccess.Upsell)
        assertThat(resolve(feature, plus, null)).isEqualTo(FeatureAccess.Upsell)
        assertThat(resolve(feature, free, access(monitorInactive2FA = false)))
            .isEqualTo(FeatureAccess.Allowed)
        assertThat(resolve(feature, free, null)).isEqualTo(FeatureAccess.Allowed)
    }

    @Test
    fun `sentinel is locked for free and unknown plans`() {
        val feature = PaidFeature.SentinelFree
        assertThat(resolve(feature, free, access())).isEqualTo(FeatureAccess.Upsell)
        assertThat(resolve(feature, unknown, access())).isEqualTo(FeatureAccess.Upsell)
        assertThat(resolve(feature, free, access(), isSentinelEnabled = true))
            .isEqualTo(FeatureAccess.Upsell)
        assertThat(resolve(feature, plus, access())).isEqualTo(FeatureAccess.Allowed)
        assertThat(resolve(feature, business, null)).isEqualTo(FeatureAccess.Allowed)
    }

    @Test
    fun `sentinel is locked for b2b upsell users unless already enabled`() {
        val feature = PaidFeature.SentinelFree
        assertThat(resolve(feature, basic, access(b2bUpsell = true))).isEqualTo(FeatureAccess.Upsell)
        assertThat(resolve(feature, basic, access(b2bUpsell = true), isSentinelEnabled = true))
            .isEqualTo(FeatureAccess.Allowed)
    }

    @Test
    fun `attachments are allowed when storage is allowed on a hidden upgrade plan`() {
        val feature = PaidFeature.FileAttachments
        assertThat(resolve(feature, plus, access(storageAllowed = true))).isEqualTo(FeatureAccess.Allowed)
        assertThat(resolve(feature, business, access(storageAllowed = true))).isEqualTo(FeatureAccess.Allowed)
    }

    @Test
    fun `attachments are an upsell for free users without storage`() {
        val feature = PaidFeature.FileAttachments
        assertThat(resolve(feature, free, access(storageAllowed = false))).isEqualTo(FeatureAccess.Upsell)
    }

    @Test
    fun `attachments are an upsell for b2b upsell users without storage`() {
        val feature = PaidFeature.FileAttachments
        assertThat(resolve(feature, basic, access(storageAllowed = false, b2bUpsell = true)))
            .isEqualTo(FeatureAccess.Upsell)
    }

    @Test
    fun `attachments are hidden when upgrade is hidden and storage is missing without b2b upsell`() {
        val feature = PaidFeature.FileAttachments
        assertThat(resolve(feature, basic, access(storageAllowed = false))).isEqualTo(FeatureAccess.Hidden)
    }

    @Test
    fun `attachments follow the hidden upgrade flag when access data is missing`() {
        val feature = PaidFeature.FileAttachments
        assertThat(resolve(feature, plus, null)).isEqualTo(FeatureAccess.Allowed)
        assertThat(resolve(feature, free, null)).isEqualTo(FeatureAccess.Hidden)
    }

    @Test
    fun `attachments are hidden for a visible upgrade plan with storage allowed`() {
        val feature = PaidFeature.FileAttachments
        assertThat(resolve(feature, free, access(storageAllowed = true))).isEqualTo(FeatureAccess.Hidden)
    }

    private fun resolve(
        feature: PaidFeature,
        plan: Plan,
        accessData: UserAccessData?,
        isSentinelEnabled: Boolean = false
    ) = resolveFeatureAccess(feature, plan, accessData, isSentinelEnabled)

    private fun plan(planType: PlanType, hideUpgrade: Boolean) = Plan(
        planType = planType,
        hideUpgrade = hideUpgrade,
        vaultLimit = PlanLimit.Unlimited,
        aliasLimit = PlanLimit.Unlimited,
        totpLimit = PlanLimit.Unlimited,
        updatedAt = 0
    )

    private fun access(
        storageAllowed: Boolean = false,
        b2bUpsell: Boolean = false,
        monitorInactive2FA: Boolean = true,
        monitorDarkWeb: Boolean = true,
        monitorCompromisedPasswords: Boolean = true,
        monitorDeduplication: Boolean = true,
        monitorReusedPasswords: Boolean = true
    ) = UserAccessData(
        pendingInvites = 0,
        waitingNewUserInvites = 0,
        needsUpdate = false,
        protonMonitorEnabled = false,
        aliasMonitorEnabled = false,
        isSimpleLoginSyncEnabled = false,
        minVersionUpgrade = null,
        simpleLoginSyncDefaultShareId = "",
        simpleLoginSyncPendingAliasCount = 0,
        canManageSimpleLoginAliases = false,
        storageAllowed = storageAllowed,
        storageUsed = 0,
        storageQuota = 0,
        storageMaxFileSize = 0,
        folderAllowed = false,
        folderMaxCount = 0,
        folderMaxChildren = 0,
        folderMaxDepth = 0,
        b2bUpsell = b2bUpsell,
        canManageSubscription = false,
        monitorInactive2FA = monitorInactive2FA,
        monitorDarkWeb = monitorDarkWeb,
        monitorCompromisedPasswords = monitorCompromisedPasswords,
        monitorDeduplication = monitorDeduplication,
        monitorReusedPasswords = monitorReusedPasswords,
        monitorMaxCustomEmails = 10,
        organizationPolicies = false,
        organizationActivityLog = false,
        organizationUserReports = null,
        itemSharing = true,
        publicLinkCreationAllowed = true,
        customFields = true,
        creditCardType = true,
        itemHistory = true,
        folderSharing = true
    )
}
