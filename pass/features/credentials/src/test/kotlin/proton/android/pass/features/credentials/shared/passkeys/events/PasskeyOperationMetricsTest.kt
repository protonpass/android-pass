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

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.features.credentials.shared.telemetry.FakeNanoClock
import proton.android.pass.features.credentials.shared.telemetry.fakePasskeyOperationMetricsFactory
import proton.android.pass.telemetry.api.metrics.MetricBuckets
import proton.android.pass.telemetry.fakes.FakeTelemetryManager

internal class PasskeyOperationMetricsTest {

    private val telemetryManager = FakeTelemetryManager()
    private val clock = FakeNanoClock()

    private fun factory(sampled: Boolean = true) = fakePasskeyOperationMetricsFactory(telemetryManager, sampled, clock)

    private fun startedEvents() = telemetryManager.getMemory().filterIsInstance<PasskeyOperationStarted>()

    private fun finishedEvents() = telemetryManager.getMemory().filterIsInstance<PasskeyOperationFinished>()

    @Test
    internal fun `WHEN the operation is not sampled THEN start and finish emit nothing`() {
        val metrics = factory(sampled = false).start(PasskeyOperation.Use, PasskeyEntryRoute.DirectEntry)
        metrics.recordStorage(PasskeyStorageState.Stored)
        metrics.finish(PasskeyOperationOutcome.ResultHandedToFramework, PasskeyLastStage.Response)

        assertThat(telemetryManager.getMemory()).isEmpty()
    }

    @Test
    internal fun `WHEN the operation starts THEN exactly one start event is emitted`() {
        factory().start(PasskeyOperation.Select, PasskeyEntryRoute.Picker)

        assertThat(startedEvents()).hasSize(1)
        assertThat(finishedEvents()).isEmpty()
    }

    @Test
    internal fun `WHEN finish is called twice THEN exactly one terminal event is emitted`() {
        val metrics = factory().start(PasskeyOperation.Create, PasskeyEntryRoute.CreateEntry)
        metrics.finish(PasskeyOperationOutcome.UserCancelled, PasskeyLastStage.Selection)
        metrics.finish(PasskeyOperationOutcome.ResultHandedToFramework, PasskeyLastStage.Response)

        assertThat(finishedEvents().map { it.outcome }).containsExactly(PasskeyOperationOutcome.UserCancelled)
    }

    @Test
    internal fun `WHEN the events are emitted THEN the payloads have exactly the agreed keys`() {
        val metrics = factory().start(PasskeyOperation.Use, PasskeyEntryRoute.DirectEntry)
        metrics.finish(PasskeyOperationOutcome.AssertionFailed, PasskeyLastStage.Assertion)

        assertThat(startedEvents().single().dimensions().keys).containsExactly(
            "operation",
            "entry_route",
            "caller_context",
            "browser"
        )
        assertThat(finishedEvents().single().dimensions().keys).containsExactly(
            "operation",
            "entry_route",
            "outcome",
            "last_stage",
            "storage_state",
            "interaction_duration",
            "caller_context",
            "browser"
        )
    }

    @Test
    internal fun `WHEN no storage was recorded THEN storage state is not applicable`() {
        val metrics = factory().start(PasskeyOperation.Select, PasskeyEntryRoute.Picker)
        metrics.finish(PasskeyOperationOutcome.CredentialUnavailable, PasskeyLastStage.Selection)

        assertThat(finishedEvents().single().dimensions()["storage_state"])
            .isEqualTo(PasskeyStorageState.NotApplicable.value)
    }

    @Test
    internal fun `WHEN storage was recorded before the response THEN storage state is reported`() {
        val metrics = factory().start(PasskeyOperation.Create, PasskeyEntryRoute.CreateEntry)
        metrics.recordStorage(PasskeyStorageState.Stored)
        metrics.finish(PasskeyOperationOutcome.ResultHandedToFramework, PasskeyLastStage.Response)

        val payload = finishedEvents().single().dimensions()
        assertThat(payload["storage_state"]).isEqualTo(PasskeyStorageState.Stored.value)
        assertThat(payload["outcome"]).isEqualTo(PasskeyOperationOutcome.ResultHandedToFramework.value)
        assertThat(payload["last_stage"]).isEqualTo(PasskeyLastStage.Response.value)
    }

    @Test
    internal fun `WHEN the operation takes time THEN interaction duration is bucketed from the fake clock`() {
        val metrics = factory().start(PasskeyOperation.Select, PasskeyEntryRoute.Picker)
        clock.nanos += 2_000_000_000L
        metrics.finish(PasskeyOperationOutcome.UserCancelled, PasskeyLastStage.Selection)

        assertThat(finishedEvents().single().dimensions()["interaction_duration"])
            .isEqualTo(MetricBuckets.interactionDurationMillis(2_000))
    }

    @Test
    internal fun `WHEN creation ends before storage THEN storage is not stored`() {
        val metrics = factory().start(PasskeyOperation.Create, PasskeyEntryRoute.CreateEntry)
        metrics.finish(PasskeyOperationOutcome.InvalidRequest, PasskeyLastStage.RequestResolution)

        assertThat(finishedEvents().single().dimensions()["storage_state"]).isEqualTo("not_stored")
    }

    @Test
    internal fun `WHEN caller information is absent THEN both events report unknown context`() {
        val metrics = factory().start(PasskeyOperation.Use, PasskeyEntryRoute.DirectEntry)
        metrics.finish(PasskeyOperationOutcome.InvalidRequest, PasskeyLastStage.RequestResolution)

        for (event in telemetryManager.getMemory()) {
            assertThat(event.dimensions()["caller_context"]).isEqualTo("unknown")
            assertThat(event.dimensions()["browser"]).isEqualTo("unknown")
        }
    }

    @Test
    internal fun `WHEN a browser calls THEN both events contain its family without identifiers`() {
        val metrics = factory().start(
            PasskeyOperation.Use,
            PasskeyEntryRoute.DirectEntry,
            packageName = "org.mozilla.firefox",
            originPopulated = true
        )
        metrics.finish(PasskeyOperationOutcome.OriginRejected, PasskeyLastStage.Origin)

        for (event in telemetryManager.getMemory()) {
            assertThat(event.dimensions()["caller_context"]).isEqualTo("browser")
            assertThat(event.dimensions()["browser"]).isEqualTo("firefox")
            assertThat(event.dimensions().values).doesNotContain("org.mozilla.firefox")
        }
    }

    @Test
    internal fun `WHEN a native app calls THEN both events report app without its package`() {
        val metrics = factory().start(
            PasskeyOperation.Create,
            PasskeyEntryRoute.CreateEntry,
            packageName = "com.example.app",
            originPopulated = false
        )
        metrics.recordStorage(PasskeyStorageState.Unknown)
        metrics.finish(PasskeyOperationOutcome.StorageFailed, PasskeyLastStage.Storage)

        for (event in telemetryManager.getMemory()) {
            assertThat(event.dimensions()["caller_context"]).isEqualTo("app")
            assertThat(event.dimensions()["browser"]).isEqualTo("not_browser")
            assertThat(event.dimensions().values).doesNotContain("com.example.app")
        }
        assertThat(finishedEvents().single().storageState).isEqualTo(PasskeyStorageState.Unknown)
    }

}
