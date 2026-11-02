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

package proton.android.pass.autofill.telemetry

import proton.android.pass.autofill.BROWSERS
import proton.android.pass.telemetry.api.metrics.BrowserFamily
import proton.android.pass.telemetry.api.metrics.CallerContext
import proton.android.pass.telemetry.api.metrics.MetricValues.UNKNOWN

/** Coarse caller of an autofill flow. Derived from the package name, which is never sent. */
data class AutofillCaller(
    val context: CallerContext,
    val browser: String
) {
    companion object {
        val Unknown = AutofillCaller(CallerContext.Unknown, UNKNOWN)

        fun of(packageName: String): AutofillCaller {
            if (packageName.isEmpty()) return Unknown
            val isBrowser = packageName in BROWSERS || BrowserFamily.isKnownFamily(packageName)
            return if (isBrowser) {
                AutofillCaller(CallerContext.Browser, BrowserFamily.of(packageName))
            } else {
                AutofillCaller(CallerContext.App, BrowserFamily.NOT_BROWSER)
            }
        }
    }
}
