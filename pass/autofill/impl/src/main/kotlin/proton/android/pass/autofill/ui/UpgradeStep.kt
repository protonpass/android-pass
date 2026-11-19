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

package proton.android.pass.autofill.ui

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import proton.android.pass.data.api.usecases.ObserveUpgradeInfo
import proton.android.pass.data.api.usecases.UpgradeAction

enum class UpgradeStep {
    InAppUpsell,
    ReloadWarning,
    ConsumerWeb,
    AdminWeb,
    ContactAdmin
}

internal fun resolveUpgradeStep(
    upgradeAction: UpgradeAction,
    supportPayment: Boolean,
    canShowWarningReloadApp: Boolean
): UpgradeStep = when (upgradeAction) {
    UpgradeAction.AdminWeb -> UpgradeStep.AdminWeb
    UpgradeAction.ContactAdmin -> UpgradeStep.ContactAdmin
    UpgradeAction.None, UpgradeAction.InApp -> when {
        supportPayment -> UpgradeStep.InAppUpsell
        canShowWarningReloadApp -> UpgradeStep.ReloadWarning
        else -> UpgradeStep.ConsumerWeb
    }
}

internal fun ObserveUpgradeInfo.observeUpgradeAction(): Flow<UpgradeAction> = invoke()
    .map { it.upgradeAction }
    .catch { emit(UpgradeAction.InApp) }
    .distinctUntilChanged()
