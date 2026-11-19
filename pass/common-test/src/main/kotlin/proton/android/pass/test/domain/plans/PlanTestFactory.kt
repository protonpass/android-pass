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

package proton.android.pass.test.domain.plans

import kotlinx.datetime.Clock
import proton.android.pass.domain.Plan
import proton.android.pass.domain.PlanLimit
import proton.android.pass.domain.PlanType

object PlanTestFactory {

    const val BASIC_INTERNAL_NAME = "passbasic2026"
    const val BASIC_DISPLAY_NAME = "Pass Basic"

    fun create(
        planType: PlanType = PlanTypeTestFactory.random(),
        hideUpgrade: Boolean = false,
        vaultLimit: PlanLimit = PlanLimitTestFactory.random(),
        aliasLimit: PlanLimit = PlanLimitTestFactory.random(),
        totpLimit: PlanLimit = PlanLimitTestFactory.random(),
        updatedAt: Long = Clock.System.now().epochSeconds
    ): Plan = Plan(
        planType = planType,
        hideUpgrade = hideUpgrade,
        vaultLimit = vaultLimit,
        aliasLimit = aliasLimit,
        totpLimit = totpLimit,
        updatedAt = updatedAt
    )

    fun basic(): Plan = Plan(
        planType = PlanType.Paid.Plus(name = BASIC_INTERNAL_NAME, displayName = BASIC_DISPLAY_NAME),
        hideUpgrade = true,
        vaultLimit = PlanLimit.Limited(1),
        aliasLimit = PlanLimit.Limited(10),
        totpLimit = PlanLimit.Unlimited,
        updatedAt = 0
    )

}
