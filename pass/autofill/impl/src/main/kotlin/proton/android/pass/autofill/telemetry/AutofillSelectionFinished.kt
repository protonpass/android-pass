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

import proton.android.pass.telemetry.api.metrics.CallerContext
import proton.android.pass.telemetry.api.metrics.FlagGatedTelemetryEvent
import proton.android.pass.telemetry.api.metrics.FlagGatedTelemetryEventNames

/** [rank] orders the values by sensitivity: the highest one is reported when several are copied. */
enum class FallbackCopy(val value: String, val rank: Int) {
    None("none", rank = 0),
    Email("email", rank = 1),
    Username("username", rank = 2),
    Password("password", rank = 3)
}

enum class AutofillSelectionOutcome(val value: String) {
    FillReturned("fill_returned"),
    UserCancelled("user_cancelled"),
    Closed("closed"),
    Unknown("unknown")
}

/**
 * One event per sampled selection session, i.e. per time the user got to the autofill item list.
 * [fallbackCopy] says what, if anything, the user copied from the item options during the visit,
 * independently of its outcome.
 */
data class AutofillSelectionFinished(
    val callerContext: CallerContext,
    val browser: String,
    val fallbackCopy: FallbackCopy,
    val outcome: AutofillSelectionOutcome,
    val visitDuration: String
) : FlagGatedTelemetryEvent(FlagGatedTelemetryEventNames.AutofillSelectionFinished) {

    override fun dimensions(): Map<String, String> = mapOf(
        "caller_context" to callerContext.value,
        "browser" to browser,
        "fallback_copy" to fallbackCopy.value,
        "outcome" to outcome.value,
        "visit_duration" to visitDuration
    )
}
