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

class AutofillSelectionMetricsTest {

    private val telemetry = FakeTelemetryManager()

    private var now = 0L

    private fun metrics(sampled: Boolean = true, packageName: String = "com.example.app") =
        AutofillSelectionMetrics.start(
            telemetryManager = telemetry,
            packageName = packageName,
            sampler = { sampled },
            clockNanos = { now }
        )

    private fun visitDuration() = telemetry.getMemory().map { it.dimensions()["visit_duration"] }.single()

    private fun copies() = telemetry.getMemory().map { (it as AutofillSelectionFinished).dimensions()["fallback_copy"] }

    @Test
    fun `reports none when nothing was copied`() {
        metrics().finish()

        assertThat(copies()).containsExactly("none")
    }

    @Test
    fun `password wins over username and email regardless of order`() {
        val metrics = metrics()
        metrics.recordCopy(FallbackCopy.Password)
        metrics.recordCopy(FallbackCopy.Username)
        metrics.recordCopy(FallbackCopy.Email)
        metrics.finish()

        assertThat(copies()).containsExactly("password")
    }

    @Test
    fun `username wins over email`() {
        val metrics = metrics()
        metrics.recordCopy(FallbackCopy.Email)
        metrics.recordCopy(FallbackCopy.Username)
        metrics.finish()

        assertThat(copies()).containsExactly("username")
    }

    @Test
    fun `emits exactly once when several terminal paths fire`() {
        val metrics = metrics()
        metrics.recordCopy(FallbackCopy.Email)
        metrics.finish()
        metrics.finish()
        metrics.recordCopy(FallbackCopy.Password)
        metrics.finish()

        assertThat(copies()).containsExactly("email")
    }

    @Test
    fun `emits nothing when not sampled`() {
        val metrics = metrics(sampled = false)
        metrics.recordCopy(FallbackCopy.Password)
        metrics.finish()

        assertThat(telemetry.getMemory()).isEmpty()
    }

    @Test
    fun `reports app caller without the package name`() {
        metrics().finish()
        val dims = telemetry.getMemory().map { (it as AutofillSelectionFinished).dimensions() }.single()

        assertThat(dims["caller_context"]).isEqualTo("app")
        assertThat(dims["browser"]).isEqualTo("not_browser")
        assertThat(dims.values).doesNotContain("com.example.app")
    }

    @Test
    fun `reports browser family for a known browser`() {
        metrics(packageName = "org.mozilla.firefox").finish()
        val dims = telemetry.getMemory().map { (it as AutofillSelectionFinished).dimensions() }.single()

        assertThat(dims["caller_context"]).isEqualTo("browser")
        assertThat(dims["browser"]).isEqualTo("firefox")
    }

    @Test
    fun `reports unknown for an empty package name`() {
        metrics(packageName = "").finish()
        val dims = telemetry.getMemory().map { (it as AutofillSelectionFinished).dimensions() }.single()

        assertThat(dims["caller_context"]).isEqualTo("unknown")
        assertThat(dims["browser"]).isEqualTo("unknown")
    }

    @Test
    fun `unspecified terminal outcome is unknown rather than evidence of a fill`() {
        metrics().finish()

        val payload = (telemetry.getMemory().single() as AutofillSelectionFinished).dimensions()
        assertThat(payload["outcome"]).isEqualTo("unknown")
    }

    @Test
    fun `copy followed by fill retains both observations and teardown cannot override the result`() {
        val metrics = metrics()
        metrics.recordCopy(FallbackCopy.Password)
        metrics.finish(AutofillSelectionOutcome.FillReturned)
        metrics.finish(AutofillSelectionOutcome.Closed)

        val payload = (telemetry.getMemory().single() as AutofillSelectionFinished).dimensions()
        assertThat(payload["fallback_copy"]).isEqualTo("password")
        assertThat(payload["outcome"]).isEqualTo("fill_returned")
    }

    @Test
    fun `explicit cancellation and teardown have different outcomes`() {
        metrics().finish(AutofillSelectionOutcome.UserCancelled)
        metrics().finish(AutofillSelectionOutcome.Closed)

        assertThat(telemetry.getMemory().map { it.dimensions()["outcome"] })
            .containsExactly("user_cancelled", "closed")
            .inOrder()
    }

    @Test
    fun `visit duration is measured from start and bucketed`() {
        val metrics = metrics()
        now = 3_000_000_000L
        metrics.finish(AutofillSelectionOutcome.FillReturned)

        assertThat(visitDuration()).isEqualTo("1_4s")
    }

    @Test
    fun `visit duration uses the longest bucket for a long visit`() {
        val metrics = metrics()
        now = 90_000_000_000L
        metrics.finish(AutofillSelectionOutcome.Closed)

        assertThat(visitDuration()).isEqualTo("60s_plus")
    }

    @Test
    fun `visit duration is frozen at the first terminal path`() {
        val metrics = metrics()
        now = 500_000_000L
        metrics.finish(AutofillSelectionOutcome.UserCancelled)
        now = 120_000_000_000L
        metrics.finish(AutofillSelectionOutcome.Closed)

        assertThat(visitDuration()).isEqualTo("lt_1s")
    }
}
