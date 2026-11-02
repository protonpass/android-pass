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
package proton.android.pass.features.credentials.shared.passkeys.events

import proton.android.pass.telemetry.api.metrics.CallerContext
import proton.android.pass.telemetry.api.metrics.FlagGatedTelemetryEvent
import proton.android.pass.telemetry.api.metrics.FlagGatedTelemetryEventNames
import proton.android.pass.telemetry.api.metrics.MetricValues

internal enum class PasskeyOperation(val value: String) {
    Create("create"),
    Select("select"),
    Use("use")
}

internal enum class PasskeyEntryRoute(val value: String) {
    CreateEntry("create_entry"),
    Picker("picker"),
    DirectEntry("direct_entry")
}

internal enum class PasskeyOperationOutcome(val value: String) {
    ResultHandedToFramework("result_handed_to_framework"),
    UserCancelled("user_cancelled"),
    OriginRejected("origin_rejected"),
    InvalidRequest("invalid_request"),
    AccountUnavailable("account_unavailable"),
    CredentialUnavailable("credential_unavailable"),
    GenerationFailed("generation_failed"),
    StorageFailed("storage_failed"),
    AssertionFailed("assertion_failed"),
    InternalError("internal_error")
}

internal enum class PasskeyLastStage(val value: String) {
    RequestResolution("request_resolution"),
    Origin("origin"),
    Selection("selection"),
    Generation("generation"),
    Storage("storage"),
    Assertion("assertion"),
    Response("response")
}

internal enum class PasskeyStorageState(val value: String) {
    Stored("stored"),
    NotStored("not_stored"),
    NotApplicable(MetricValues.NOT_APPLICABLE),
    Unknown(MetricValues.UNKNOWN)
}

/** Emitted once when a sampled passkey operation starts. Closed enums only, no identifiers. */
internal data class PasskeyOperationStarted(
    val operation: PasskeyOperation,
    val entryRoute: PasskeyEntryRoute,
    val callerContext: CallerContext,
    val browser: String
) : FlagGatedTelemetryEvent(FlagGatedTelemetryEventNames.PasskeyOperationStarted) {

    override fun dimensions(): Map<String, String> = mapOf(
        "operation" to operation.value,
        "caller_context" to callerContext.value,
        "browser" to browser,
        "entry_route" to entryRoute.value
    )

}

/** Emitted once per sampled passkey operation, at its terminal outcome. Closed enums and buckets only. */
internal data class PasskeyOperationFinished(
    val operation: PasskeyOperation,
    val entryRoute: PasskeyEntryRoute,
    val outcome: PasskeyOperationOutcome,
    val lastStage: PasskeyLastStage,
    val storageState: PasskeyStorageState,
    val interactionDuration: String,
    val callerContext: CallerContext,
    val browser: String
) : FlagGatedTelemetryEvent(FlagGatedTelemetryEventNames.PasskeyOperationFinished) {

    override fun dimensions(): Map<String, String> = mapOf(
        "operation" to operation.value,
        "caller_context" to callerContext.value,
        "browser" to browser,
        "entry_route" to entryRoute.value,
        "outcome" to outcome.value,
        "last_stage" to lastStage.value,
        "storage_state" to storageState.value,
        "interaction_duration" to interactionDuration
    )

}
