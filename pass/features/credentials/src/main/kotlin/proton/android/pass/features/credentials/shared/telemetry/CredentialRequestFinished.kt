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

package proton.android.pass.features.credentials.shared.telemetry

import proton.android.pass.telemetry.api.metrics.CallerContext
import proton.android.pass.telemetry.api.metrics.FlagGatedTelemetryEvent
import proton.android.pass.telemetry.api.metrics.FlagGatedTelemetryEventNames

enum class CredentialOperation(val value: String) {
    BeginGet("begin_get"),
    BeginCreate("begin_create")
}

enum class CredentialTypes(val value: String) {
    Passkey("passkey"),
    Password("password"),
    PasskeyAndPassword("passkey_and_password"),
    None("none")
}

enum class CredentialOutcome(val value: String) {
    EntriesReturned("entries_returned"),
    ActionsOnly("actions_only"),
    CreateOptionsReturned("create_options_returned"),
    Empty("empty"),
    Unsupported("unsupported"),
    Cancelled("cancelled"),
    InternalError("internal_error")
}

enum class CredentialStage(val value: String) {
    Entry("entry"),
    OptionsProcessed("options_processed"),
    Response("response")
}

enum class PasskeyOptionResult(val value: String) {
    Candidates("candidates"),
    NoCandidates("no_candidates"),
    InvalidRequestJson("invalid_request_json"),
    OriginRejected("origin_rejected")
}

/**
 * One event per sampled Credential Manager provider invocation. Every dimension is a closed enum or a bucket:
 * it must never carry an RP ID, origin, package name, credential identifier, challenge or free text.
 */
data class CredentialRequestFinished(
    val operation: CredentialOperation,
    val credentialTypes: CredentialTypes,
    val callerContext: CallerContext,
    val browser: String,
    val outcome: CredentialOutcome,
    val passkeyEntriesBucket: String,
    val passkeyOptionResults: String,
    val lastStage: CredentialStage,
    val totalDuration: String
) : FlagGatedTelemetryEvent(FlagGatedTelemetryEventNames.CredentialManagerRequestFinished) {

    override fun dimensions(): Map<String, String> = mapOf(
        "operation" to operation.value,
        "credential_types" to credentialTypes.value,
        "caller_context" to callerContext.value,
        "browser" to browser,
        "outcome" to outcome.value,
        "passkey_entries_bucket" to passkeyEntriesBucket,
        "passkey_option_results" to passkeyOptionResults,
        "last_stage" to lastStage.value,
        "total_duration" to totalDuration
    )

}
