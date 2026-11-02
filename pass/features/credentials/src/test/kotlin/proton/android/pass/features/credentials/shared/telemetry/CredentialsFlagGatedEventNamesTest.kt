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

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyEntryRoute
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyLastStage
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperation
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationFinished
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationOutcome
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationStarted
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyStorageState
import proton.android.pass.telemetry.api.metrics.CallerContext
import proton.android.pass.telemetry.api.metrics.FlagGatedTelemetryEvent
import proton.android.pass.telemetry.api.metrics.FlagGatedTelemetryEventNames

class CredentialsFlagGatedEventNamesTest {

    @Test
    fun `credential and passkey events are gated under their listed names`() {
        val events: List<FlagGatedTelemetryEvent> = listOf(
            CredentialRequestFinished(
                operation = CredentialOperation.BeginGet,
                credentialTypes = CredentialTypes.None,
                callerContext = CallerContext.App,
                browser = "none",
                outcome = CredentialOutcome.Empty,
                passkeyEntriesBucket = "0",
                passkeyOptionResults = "none",
                lastStage = CredentialStage.Entry,
                totalDuration = "unknown"
            ),
            PasskeyOperationStarted(
                operation = PasskeyOperation.Use,
                entryRoute = PasskeyEntryRoute.Picker,
                callerContext = CallerContext.App,
                browser = "none"
            ),
            PasskeyOperationFinished(
                operation = PasskeyOperation.Use,
                entryRoute = PasskeyEntryRoute.Picker,
                outcome = PasskeyOperationOutcome.UserCancelled,
                lastStage = PasskeyLastStage.Selection,
                storageState = PasskeyStorageState.NotApplicable,
                interactionDuration = "unknown",
                callerContext = CallerContext.App,
                browser = "none"
            )
        )

        assertThat(events.map { it.eventName }).containsExactly(
            FlagGatedTelemetryEventNames.CredentialManagerRequestFinished.eventName,
            FlagGatedTelemetryEventNames.PasskeyOperationStarted.eventName,
            FlagGatedTelemetryEventNames.PasskeyOperationFinished.eventName
        )
    }
}
