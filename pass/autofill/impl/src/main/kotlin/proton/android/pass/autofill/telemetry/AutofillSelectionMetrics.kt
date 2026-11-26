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

import proton.android.pass.telemetry.api.TelemetryManager
import proton.android.pass.telemetry.api.metrics.DefaultRequestSampler
import proton.android.pass.telemetry.api.metrics.MetricBuckets
import proton.android.pass.telemetry.api.metrics.RequestSampler
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Per-selection accumulator. The sampling decision is fixed when it is created. [finish] emits at most once, so
 * the fill, cancel and teardown paths can all call it. When several things are copied in one selection, the most
 * sensitive one wins (password, then username, then email), regardless of the order they were copied in.
 */
class AutofillSelectionMetrics private constructor(
    private val telemetryManager: TelemetryManager,
    private val sampled: Boolean,
    private val caller: AutofillCaller,
    private val clockNanos: () -> Long,
    private val startNanos: Long
) {
    private val finished = AtomicBoolean(false)

    @Volatile private var fallbackCopy = FallbackCopy.None

    fun recordCopy(copy: FallbackCopy) {
        if (!sampled) return
        if (copy.rank > fallbackCopy.rank) fallbackCopy = copy
    }

    fun finish(outcome: AutofillSelectionOutcome = AutofillSelectionOutcome.Unknown) {
        if (!sampled) return
        if (!finished.compareAndSet(false, true)) return
        telemetryManager.sendEvent(
            AutofillSelectionFinished(
                callerContext = caller.context,
                browser = caller.browser,
                fallbackCopy = fallbackCopy,
                outcome = outcome,
                visitDuration = MetricBuckets.interactionDurationMillis(
                    (clockNanos() - startNanos) / NANOS_PER_MILLI
                )
            )
        )
    }

    companion object {
        private const val NANOS_PER_MILLI = 1_000_000L

        fun start(
            telemetryManager: TelemetryManager,
            packageName: String,
            sampler: RequestSampler = DefaultRequestSampler,
            clockNanos: () -> Long = System::nanoTime
        ): AutofillSelectionMetrics = AutofillSelectionMetrics(
            telemetryManager = telemetryManager,
            sampled = sampler.sample(),
            caller = AutofillCaller.of(packageName),
            clockNanos = clockNanos,
            startNanos = clockNanos()
        )
    }
}
