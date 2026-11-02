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
import proton.android.pass.telemetry.api.metrics.BrowserFamily
import proton.android.pass.telemetry.api.metrics.CallerContext
import proton.android.pass.telemetry.api.metrics.MetricBuckets
import proton.android.pass.telemetry.api.metrics.MetricValues
import proton.android.pass.telemetry.fakes.FakeTelemetryManager

internal class CredentialRequestMetricsTest {

    private val telemetryManager = FakeTelemetryManager()
    private val clock = FakeNanoClock()

    private fun factory(sampled: Boolean = true) = fakeCredentialRequestMetricsFactory(telemetryManager, sampled, clock)

    private fun finishedEvents(): List<CredentialRequestFinished> =
        telemetryManager.getMemory().filterIsInstance<CredentialRequestFinished>()

    @Test
    internal fun `WHEN the invocation is not sampled THEN no event is emitted`() {
        val metrics = factory(sampled = false).start(CredentialOperation.BeginGet)
        metrics.recordRequest(CredentialTypes.Passkey, 1, "com.example.app", originPopulated = false)
        metrics.recordPasskeyOption(PasskeyOptionResult.Candidates, entryCount = 1)
        metrics.finish(CredentialOutcome.EntriesReturned)

        assertThat(telemetryManager.getMemory()).isEmpty()
    }

    @Test
    internal fun `WHEN finish is called twice THEN exactly one terminal event is emitted`() {
        val metrics = factory().start(CredentialOperation.BeginGet)
        metrics.finish(CredentialOutcome.EntriesReturned)
        metrics.finish(CredentialOutcome.Cancelled)

        assertThat(finishedEvents().map { it.outcome }).containsExactly(CredentialOutcome.EntriesReturned)
    }

    @Test
    internal fun `WHEN the event is emitted THEN the payload has exactly the agreed keys`() {
        val metrics = factory().start(CredentialOperation.BeginGet)
        metrics.recordRequest(CredentialTypes.Passkey, 1, "com.example.app", originPopulated = false)
        metrics.finish(CredentialOutcome.EntriesReturned)

        assertThat(finishedEvents().single().dimensions().keys).containsExactly(
            "operation",
            "credential_types",
            "caller_context",
            "browser",
            "outcome",
            "passkey_entries_bucket",
            "passkey_option_results",
            "last_stage",
            "total_duration"
        )
    }

    @Test
    internal fun `WHEN a mixed request has candidates and no candidates THEN the aggregate is mixed`() {
        val metrics = factory().start(CredentialOperation.BeginGet)
        metrics.recordRequest(CredentialTypes.PasskeyAndPassword, 2, "com.example.app", originPopulated = false)
        metrics.recordPasskeyOption(PasskeyOptionResult.Candidates, entryCount = 2)
        metrics.recordPasskeyOption(PasskeyOptionResult.NoCandidates, entryCount = 0)
        metrics.reachedStage(CredentialStage.OptionsProcessed)
        metrics.finish(CredentialOutcome.EntriesReturned)

        val payload = finishedEvents().single().dimensions()
        assertThat(payload["passkey_option_results"]).isEqualTo("mixed")
        assertThat(payload["passkey_entries_bucket"]).isEqualTo(MetricBuckets.count(2))
        assertThat(payload["credential_types"]).isEqualTo(CredentialTypes.PasskeyAndPassword.value)
        assertThat(payload["last_stage"]).isEqualTo(CredentialStage.OptionsProcessed.value)
    }

    @Test
    internal fun `WHEN several options have no candidates THEN the aggregate is all_no_candidates`() {
        val metrics = factory().start(CredentialOperation.BeginGet)
        metrics.recordRequest(CredentialTypes.Passkey, 3, "com.example.app", originPopulated = false)
        metrics.recordPasskeyOption(PasskeyOptionResult.NoCandidates, entryCount = 0)
        metrics.recordPasskeyOption(PasskeyOptionResult.NoCandidates, entryCount = 0)
        metrics.recordPasskeyOption(PasskeyOptionResult.NoCandidates, entryCount = 0)
        metrics.finish(CredentialOutcome.Empty)

        val payload = finishedEvents().single().dimensions()
        assertThat(payload["passkey_option_results"]).isEqualTo("all_no_candidates")
        assertThat(payload["passkey_entries_bucket"]).isEqualTo(MetricBuckets.count(0))
    }

    @Test
    internal fun `WHEN the only option has invalid json THEN the aggregate is all_invalid_request_json`() {
        val metrics = factory().start(CredentialOperation.BeginGet)
        metrics.recordRequest(CredentialTypes.Passkey, 1, "com.example.app", originPopulated = true)
        metrics.recordPasskeyOption(PasskeyOptionResult.InvalidRequestJson, entryCount = 0)
        metrics.finish(CredentialOutcome.Empty)

        assertThat(finishedEvents().single().dimensions()["passkey_option_results"])
            .isEqualTo("all_invalid_request_json")
    }

    @Test
    internal fun `WHEN the only passkey option has a rejected origin THEN the aggregate is all_origin_rejected`() {
        val metrics = factory().start(CredentialOperation.BeginGet)
        metrics.recordRequest(CredentialTypes.Passkey, 1, "com.example.app", originPopulated = true)
        metrics.recordPasskeyOption(PasskeyOptionResult.OriginRejected, entryCount = 0)
        metrics.finish(CredentialOutcome.Empty)

        assertThat(finishedEvents().single().dimensions()["passkey_option_results"])
            .isEqualTo("all_origin_rejected")
    }

    @Test
    internal fun `WHEN options fail for different reasons THEN the aggregate is mixed`() {
        val metrics = factory().start(CredentialOperation.BeginGet)
        metrics.recordRequest(CredentialTypes.Passkey, 2, "com.example.app", originPopulated = true)
        metrics.recordPasskeyOption(PasskeyOptionResult.InvalidRequestJson, entryCount = 0)
        metrics.recordPasskeyOption(PasskeyOptionResult.OriginRejected, entryCount = 0)
        metrics.finish(CredentialOutcome.Empty)

        assertThat(finishedEvents().single().dimensions()["passkey_option_results"]).isEqualTo("mixed")
    }

    @Test
    internal fun `WHEN the request has no passkey option THEN passkey fields report none`() {
        val metrics = factory().start(CredentialOperation.BeginGet)
        metrics.recordRequest(CredentialTypes.Password, 0, "com.example.app", originPopulated = false)
        metrics.finish(CredentialOutcome.EntriesReturned)

        val payload = finishedEvents().single().dimensions()
        assertThat(payload["passkey_option_results"]).isEqualTo("none")
        assertThat(payload["credential_types"]).isEqualTo(CredentialTypes.Password.value)
    }

    @Test
    internal fun `WHEN cancelled before every passkey option was processed THEN passkey fields are unknown`() {
        val metrics = factory().start(CredentialOperation.BeginGet)
        metrics.recordRequest(CredentialTypes.Passkey, 2, "com.example.app", originPopulated = false)
        metrics.recordPasskeyOption(PasskeyOptionResult.Candidates, entryCount = 1)
        metrics.finish(CredentialOutcome.Cancelled)

        val payload = finishedEvents().single().dimensions()
        assertThat(payload["passkey_option_results"]).isEqualTo(MetricValues.UNKNOWN)
        assertThat(payload["passkey_entries_bucket"]).isEqualTo(MetricValues.UNKNOWN)
        assertThat(payload["outcome"]).isEqualTo(CredentialOutcome.Cancelled.value)
    }

    @Test
    internal fun `WHEN the operation is a create THEN passkey fields are not applicable`() {
        val metrics = factory().start(CredentialOperation.BeginCreate)
        metrics.recordRequest(CredentialTypes.Passkey, 0, "com.example.app", originPopulated = false)
        metrics.finish(CredentialOutcome.CreateOptionsReturned)

        val payload = finishedEvents().single().dimensions()
        assertThat(payload["operation"]).isEqualTo(CredentialOperation.BeginCreate.value)
        assertThat(payload["passkey_option_results"]).isEqualTo(MetricValues.NOT_APPLICABLE)
        assertThat(payload["passkey_entries_bucket"]).isEqualTo(MetricValues.NOT_APPLICABLE)
    }

    @Test
    internal fun `WHEN the framework reports no caller information THEN caller context is unknown`() {
        val (caller, browser) = CredentialRequestMetrics.resolveCaller(packageName = null, originPopulated = null)

        assertThat(caller).isEqualTo(CallerContext.Unknown)
        assertThat(browser).isEqualTo(MetricValues.UNKNOWN)
    }

    @Test
    internal fun `WHEN the caller has no origin THEN caller context is native app`() {
        val (caller, browser) = CredentialRequestMetrics.resolveCaller(
            packageName = "com.example.app",
            originPopulated = false
        )

        assertThat(caller).isEqualTo(CallerContext.App)
        assertThat(browser).isEqualTo(BrowserFamily.NOT_BROWSER)
    }

    @Test
    internal fun `WHEN the caller has an origin and an unknown package THEN browser is other`() {
        val (caller, browser) = CredentialRequestMetrics.resolveCaller(
            packageName = "com.example.unknownbrowser",
            originPopulated = true
        )

        assertThat(caller).isEqualTo(CallerContext.Browser)
        assertThat(browser).isEqualTo(BrowserFamily.OTHER)
    }

    @Test
    internal fun `WHEN the package name is empty THEN caller context is unknown even with an origin`() {
        val (caller, _) = CredentialRequestMetrics.resolveCaller(packageName = "", originPopulated = true)

        assertThat(caller).isEqualTo(CallerContext.Unknown)
    }

    @Test
    internal fun `WHEN the invocation takes time THEN total duration is bucketed from the fake clock`() {
        val metrics = factory().start(CredentialOperation.BeginGet)
        clock.nanos += 250_000_000L
        metrics.finish(CredentialOutcome.EntriesReturned)

        assertThat(finishedEvents().single().dimensions()["total_duration"])
            .isEqualTo(MetricBuckets.durationMillis(250))
    }

}
