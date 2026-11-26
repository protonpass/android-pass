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
import proton.android.pass.telemetry.api.metrics.MetricValues

enum class RequestOutcome(val value: String) {
    ResponseReady("response_ready"),
    NoStructure("no_structure"),
    NoFields("no_fields"),
    NoFocusedCluster("no_focused_cluster"),
    NoMatchingItems("no_matching_items"),
    PolicyBlocked("policy_blocked"),
    AccountUnavailable("account_unavailable"),
    Cancelled("cancelled"),
    InternalError("internal_error")
}

enum class RequestStage(val value: String) {
    Entry("entry"),
    Extraction("extraction"),
    Clustering("clustering"),
    Matching("matching"),
    Response("response"),
    Callback("callback")
}

/**
 * One event per sampled fill request. Every dimension is a closed enum or a bucket: it must never carry
 * a URL, domain, package name, identifier or free text.
 */
data class AutofillRequestFinished(
    val callerContext: CallerContext,
    val browser: String,
    val compatRequest: Boolean,
    val manualRequest: Boolean,
    val inlineRequestPresent: String,
    val outcome: RequestOutcome,
    val lastStage: RequestStage,
    val focusState: String,
    val detectedFieldsBucket: String,
    val clusterCountBucket: String,
    val urlResolution: String,
    val offeredItemsBucket: String,
    val totalDuration: String
) : FlagGatedTelemetryEvent(FlagGatedTelemetryEventNames.AutofillRequestFinished) {

    override fun dimensions(): Map<String, String> = mapOf(
        "caller_context" to callerContext.value,
        "browser" to browser,
        "compat_request" to MetricValues.boolean(compatRequest),
        "manual_request" to MetricValues.boolean(manualRequest),
        "inline_request_present" to inlineRequestPresent,
        "outcome" to outcome.value,
        "last_stage" to lastStage.value,
        "focus_state" to focusState,
        "detected_fields_bucket" to detectedFieldsBucket,
        "cluster_count_bucket" to clusterCountBucket,
        "url_resolution" to urlResolution,
        "offered_items_bucket" to offeredItemsBucket,
        "total_duration" to totalDuration
    )

}
