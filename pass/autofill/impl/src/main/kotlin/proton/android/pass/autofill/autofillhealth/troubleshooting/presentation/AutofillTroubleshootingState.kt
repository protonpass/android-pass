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

import androidx.compose.runtime.Immutable
import proton.android.pass.autofill.autofillhealth.troubleshooting.data.BatteryUsage
import proton.android.pass.autofill.autofillhealth.troubleshooting.data.BrowserInfo

enum class AutofillServiceStatus {
    Loading,
    EnabledByOurService,
    NotDefault,
    Unsupported
}

@Immutable
data class AutofillTroubleshootingState(
    val serviceStatus: AutofillServiceStatus = AutofillServiceStatus.Loading,
    val installedBrowsers: List<BrowserInfo> = emptyList(),
    val supportsInlineSuggestions: Boolean = false,
    val isInlineSuggestionsEnabled: Boolean = true,
    val conflictingServiceLabel: String? = null,
    val batteryUsage: BatteryUsage? = null,
    val isBatterySaverOn: Boolean? = null
) {
    companion object {
        val Initial = AutofillTroubleshootingState()
    }
}
