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

package proton.android.pass.features.credentials

import proton.android.pass.data.api.usecases.UpgradeAction
import proton.android.pass.data.api.usecases.UpgradeInfo
import proton.android.pass.data.api.usecases.UpsellAudience
import proton.android.pass.data.fakes.usecases.FakeObserveUpgradeInfo

internal fun upgradeInfoFor(action: UpgradeAction): UpgradeInfo = when (action) {
    UpgradeAction.AdminWeb -> FakeObserveUpgradeInfo.DEFAULT.copy(upsellAudience = UpsellAudience.Admin)
    UpgradeAction.ContactAdmin -> FakeObserveUpgradeInfo.DEFAULT.copy(upsellAudience = UpsellAudience.Member)
    UpgradeAction.InApp -> FakeObserveUpgradeInfo.DEFAULT.copy(
        upsellAudience = UpsellAudience.None,
        isUpgradeAvailable = true
    )
    UpgradeAction.None -> FakeObserveUpgradeInfo.DEFAULT.copy(
        upsellAudience = UpsellAudience.None,
        isUpgradeAvailable = false
    )
}

internal fun upgradeInfoObserver(action: UpgradeAction): FakeObserveUpgradeInfo =
    FakeObserveUpgradeInfo().apply { setResult(upgradeInfoFor(action)) }
