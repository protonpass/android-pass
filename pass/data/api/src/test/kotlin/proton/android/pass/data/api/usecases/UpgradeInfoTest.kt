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

package proton.android.pass.data.api.usecases

import org.junit.Test
import proton.android.pass.domain.Plan
import proton.android.pass.domain.PlanLimit
import proton.android.pass.domain.PlanType
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpgradeInfoTest {

    @Test
    fun `admin audience wins over in-app upgrade`() {
        assertEquals(UpgradeAction.AdminWeb, info(UpsellAudience.Admin, true).upgradeAction)
    }

    @Test
    fun `member audience asks to contact admin`() {
        assertEquals(UpgradeAction.ContactAdmin, info(UpsellAudience.Member, false).upgradeAction)
    }

    @Test
    fun `no audience with upgrade available is in-app`() {
        assertEquals(UpgradeAction.InApp, info(UpsellAudience.None, true).upgradeAction)
    }

    @Test
    fun `no audience and no upgrade is none`() {
        assertEquals(UpgradeAction.None, info(UpsellAudience.None, false).upgradeAction)
    }

    @Test
    fun `pass basic without audience goes to the web`() {
        assertEquals(
            UpgradeAction.AdminWeb,
            info(UpsellAudience.None, false, planName = PlanType.PLAN_NAME_PASS_BASIC).upgradeAction
        )
    }

    @Test
    fun `pass basic member still asks to contact admin`() {
        assertEquals(
            UpgradeAction.ContactAdmin,
            info(UpsellAudience.Member, false, planName = PlanType.PLAN_NAME_PASS_BASIC).upgradeAction
        )
    }

    @Test
    fun `limits are enforced for b2b audience even when consumer upgrade is hidden`() {
        assertTrue(info(UpsellAudience.Member, false, vaults = 1).hasReachedVaultLimit())
        assertTrue(info(UpsellAudience.Admin, false, alias = 10).hasReachedAliasLimit())
    }

    @Test
    fun `limits are not enforced without upgrade path`() {
        assertFalse(info(UpsellAudience.None, false, vaults = 1).hasReachedVaultLimit())
    }

    private fun info(
        audience: UpsellAudience,
        isUpgradeAvailable: Boolean,
        vaults: Int = 0,
        alias: Int = 0,
        planName: String = "n"
    ) = UpgradeInfo(
        isUpgradeAvailable = isUpgradeAvailable,
        isSubscriptionAvailable = false,
        plan = Plan(
            planType = PlanType.Paid.Plus(name = planName, displayName = "d"),
            vaultLimit = PlanLimit.Limited(1),
            aliasLimit = PlanLimit.Limited(10),
            totpLimit = PlanLimit.Unlimited,
            updatedAt = 0,
            hideUpgrade = !isUpgradeAvailable
        ),
        totalVaults = vaults,
        totalAlias = alias,
        totalTotp = 0,
        upsellAudience = audience
    )
}
