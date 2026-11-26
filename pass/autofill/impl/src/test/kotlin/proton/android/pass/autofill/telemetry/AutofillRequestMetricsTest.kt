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
import proton.android.pass.telemetry.fakes.FakeTelemetryManager

class AutofillRequestMetricsTest {

    private val telemetry = FakeTelemetryManager()
    private var now = 0L

    private fun metrics(sampled: Boolean = true) = AutofillRequestMetrics.start(
        telemetryManager = telemetry,
        sampler = { sampled },
        clockNanos = { now }
    )

    private fun events() = telemetry.getMemory().map { (it as AutofillRequestFinished).dimensions() }

    @Test
    fun `emits exactly once when several terminal paths fire`() {
        val metrics = metrics()
        metrics.finish(RequestOutcome.ResponseReady)
        metrics.finish(RequestOutcome.Cancelled)
        metrics.finish(RequestOutcome.InternalError)

        assertThat(events()).hasSize(1)
        assertThat(events().single()["outcome"]).isEqualTo("response_ready")
    }

    @Test
    fun `emits nothing when not sampled`() {
        val metrics = metrics(sampled = false)
        metrics.recordRequest("com.example.app", compatRequest = false, manualRequest = false, inlinePresent = true)
        metrics.finish(RequestOutcome.ResponseReady)

        assertThat(telemetry.getMemory()).isEmpty()
    }

    @Test
    fun `duration is measured from start and bucketed`() {
        val metrics = metrics()
        now = 120_000_000L
        metrics.finish(RequestOutcome.NoFields)

        assertThat(events().single()["total_duration"]).isEqualTo("100_249")
    }

    @Test
    fun `unreached stages stay distinct from zero`() {
        val metrics = metrics()
        metrics.finish(RequestOutcome.NoStructure)
        val dims = events().single()

        assertThat(dims["detected_fields_bucket"]).isEqualTo("not_reached")
        assertThat(dims["cluster_count_bucket"]).isEqualTo("not_reached")
        assertThat(dims["last_stage"]).isEqualTo("entry")
    }

    @Test
    fun `records stage progress and buckets`() {
        val metrics = metrics()
        metrics.recordFields(0)
        metrics.finish(RequestOutcome.NoFields)
        assertThat(events().single()["detected_fields_bucket"]).isEqualTo("0")

        val second = metrics()
        second.recordFields(7)
        second.recordClusters(count = 3, focused = true, urlResolved = false)
        second.finish(RequestOutcome.NoMatchingItems)
        val dims = events().last()
        assertThat(dims["detected_fields_bucket"]).isEqualTo("6_plus")
        assertThat(dims["cluster_count_bucket"]).isEqualTo("2_5")
        assertThat(dims["focus_state"]).isEqualTo("focused")
        assertThat(dims["url_resolution"]).isEqualTo("empty")
        assertThat(dims["last_stage"]).isEqualTo("clustering")
    }

    private fun record(
        packageName: String,
        compat: Boolean,
        manual: Boolean,
        inline: Boolean?
    ) {
        val metrics = metrics()
        metrics.recordRequest(packageName, compatRequest = compat, manualRequest = manual, inlinePresent = inline)
        metrics.finish(RequestOutcome.ResponseReady)
    }

    @Test
    fun `browser package is mapped to a closed family and never leaked`() {
        record("com.android.chrome", compat = true, manual = false, inline = null)
        record("com.kiwibrowser.browser", compat = false, manual = true, inline = false)
        record("com.bank.secret", compat = false, manual = false, inline = true)

        val all = events()
        assertThat(all[0]["browser"]).isEqualTo("chrome")
        assertThat(all[0]["caller_context"]).isEqualTo("browser")
        assertThat(all[0]["compat_request"]).isEqualTo("1")
        assertThat(all[0]["inline_request_present"]).isEqualTo("unknown")
        assertThat(all[0]["manual_request"]).isEqualTo("0")
        assertThat(all[1]["browser"]).isEqualTo("other_browser")
        assertThat(all[1]["compat_request"]).isEqualTo("0")
        assertThat(all[1]["manual_request"]).isEqualTo("1")
        assertThat(all[1]["inline_request_present"]).isEqualTo("0")
        assertThat(all[2]["inline_request_present"]).isEqualTo("1")
        assertThat(all[2]["browser"]).isEqualTo("not_browser")
        assertThat(all[2]["caller_context"]).isEqualTo("app")
        assertThat(all.flatMap { it.values }.none { it.contains("bank") || it.contains("kiwi") }).isTrue()
    }

    @Test
    fun `event dimensions are the exact v1 contract`() {
        metrics().finish(RequestOutcome.ResponseReady)

        assertThat(events().single().keys).containsExactly(
            "caller_context", "browser", "compat_request", "manual_request", "inline_request_present", "outcome",
            "last_stage", "focus_state", "detected_fields_bucket", "cluster_count_bucket",
            "url_resolution", "offered_items_bucket", "total_duration"
        )
    }

    @Test
    fun `offered items stay not reached until recorded`() {
        metrics().finish(RequestOutcome.NoFields)

        assertThat(events().single()["offered_items_bucket"]).isEqualTo("not_reached")
    }

    @Test
    fun `offered items are bucketed`() {
        val counts = listOf(0, 1, 3, 9)
        counts.forEach { count ->
            val metrics = metrics()
            metrics.recordOfferedItems(count)
            metrics.finish(RequestOutcome.ResponseReady)
        }

        assertThat(events().map { it["offered_items_bucket"] })
            .containsExactly("0", "1", "2_5", "6_plus")
            .inOrder()
    }
}
