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

package proton.android.pass.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import proton.android.pass.data.api.usecases.UpgradeAction

internal enum class UpgradeRoute {
    AdminWeb,
    ContactAdmin,
    InAppUpsell,
    Fallback
}

internal fun resolveUpgradeRoute(action: UpgradeAction, supportPayment: Boolean): UpgradeRoute = when {
    action == UpgradeAction.AdminWeb -> UpgradeRoute.AdminWeb
    action == UpgradeAction.ContactAdmin -> UpgradeRoute.ContactAdmin
    supportPayment -> UpgradeRoute.InAppUpsell
    else -> UpgradeRoute.Fallback
}

internal class UpgradeRouteLauncher {

    private var job: Job? = null

    fun launch(scope: CoroutineScope, block: suspend () -> Unit) {
        if (job?.isActive == true) return
        job = scope.launch { block() }
    }
}
