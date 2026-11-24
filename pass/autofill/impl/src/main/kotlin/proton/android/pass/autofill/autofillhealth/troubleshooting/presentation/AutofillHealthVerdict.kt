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

package proton.android.pass.autofill.autofillhealth.troubleshooting.presentation

import proton.android.pass.autofill.autofillhealth.troubleshooting.data.BatteryUsage

enum class AutofillHealthVerdict {
    Loading,
    AllGood,
    NeedsAttention,
    Unsupported
}

internal fun batteryNeedsAttention(batteryUsage: BatteryUsage?, isBatterySaverOn: Boolean?): Boolean =
    batteryUsage == BatteryUsage.Restricted ||
        batteryUsage == BatteryUsage.Optimized && isBatterySaverOn == true

object AutofillHealthVerdictResolver {

    fun resolve(state: AutofillTroubleshootingState): AutofillHealthVerdict = when {
        state.serviceStatus == AutofillServiceStatus.Loading ->
            AutofillHealthVerdict.Loading

        state.serviceStatus == AutofillServiceStatus.Unsupported ->
            AutofillHealthVerdict.Unsupported

        state.serviceStatus != AutofillServiceStatus.EnabledByOurService ->
            AutofillHealthVerdict.NeedsAttention

        state.installedBrowsers.any { it.needsAutofillSetup } ->
            AutofillHealthVerdict.NeedsAttention

        batteryNeedsAttention(state.batteryUsage, state.isBatterySaverOn) ->
            AutofillHealthVerdict.NeedsAttention

        else -> AutofillHealthVerdict.AllGood
    }
}
