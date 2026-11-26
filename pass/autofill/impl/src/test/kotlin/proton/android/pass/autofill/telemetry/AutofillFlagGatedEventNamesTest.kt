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

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.telemetry.api.metrics.CallerContext
import proton.android.pass.telemetry.api.metrics.FlagGatedTelemetryEvent
import proton.android.pass.telemetry.api.metrics.FlagGatedTelemetryEventNames

class AutofillFlagGatedEventNamesTest {

    @Test
    fun `autofill events are gated under their listed names`() {
        val events: List<FlagGatedTelemetryEvent> = listOf(
            AutofillRequestFinished(
                callerContext = CallerContext.App,
                browser = "none",
                compatRequest = false,
                manualRequest = false,
                inlineRequestPresent = "0",
                outcome = RequestOutcome.ResponseReady,
                lastStage = RequestStage.Entry,
                focusState = "unknown",
                detectedFieldsBucket = "0",
                clusterCountBucket = "0",
                urlResolution = "unknown",
                offeredItemsBucket = "not_reached",
                totalDuration = "unknown"
            ),
            AutofillSelectionFinished(
                callerContext = CallerContext.App,
                browser = "none",
                fallbackCopy = FallbackCopy.None,
                outcome = AutofillSelectionOutcome.Unknown,
                visitDuration = "unknown"
            )
        )

        assertThat(events.map { it.eventName }).containsExactly(
            FlagGatedTelemetryEventNames.AutofillRequestFinished.eventName,
            FlagGatedTelemetryEventNames.AutofillSelectionFinished.eventName
        )
    }
}
