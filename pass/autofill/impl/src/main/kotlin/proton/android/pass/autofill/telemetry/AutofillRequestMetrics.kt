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
import proton.android.pass.telemetry.api.metrics.CallerContext
import proton.android.pass.telemetry.api.metrics.DefaultRequestSampler
import proton.android.pass.telemetry.api.metrics.MetricBuckets
import proton.android.pass.telemetry.api.metrics.MetricValues
import proton.android.pass.telemetry.api.metrics.MetricValues.NOT_REACHED
import proton.android.pass.telemetry.api.metrics.MetricValues.UNKNOWN
import proton.android.pass.telemetry.api.metrics.RequestSampler
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Per-request accumulator. The sampling decision and the clock start are fixed when it is created, before any
 * blocking work, so the duration covers the whole request. [finish] emits at most once: whichever terminal path
 * (response, error, cancellation) gets there first wins. Not sampled requests do nothing.
 */
class AutofillRequestMetrics private constructor(
    private val telemetryManager: TelemetryManager,
    private val sampled: Boolean,
    private val clockNanos: () -> Long,
    private val startNanos: Long
) {
    private val finished = AtomicBoolean(false)

    @Volatile private var callerContext = CallerContext.Unknown

    @Volatile private var browser = UNKNOWN

    @Volatile private var compat = false

    @Volatile private var manual = false

    @Volatile private var inlinePresent = UNKNOWN

    @Volatile private var stage = RequestStage.Entry

    @Volatile private var focusState = NOT_REACHED

    @Volatile private var fieldsBucket = NOT_REACHED

    @Volatile private var clusterBucket = NOT_REACHED

    @Volatile private var urlResolution = NOT_REACHED

    @Volatile private var offeredItemsBucket = NOT_REACHED

    fun recordRequest(
        packageName: String,
        compatRequest: Boolean,
        manualRequest: Boolean,
        inlinePresent: Boolean?
    ) {
        if (!sampled) return
        val caller = AutofillCaller.of(packageName)
        callerContext = caller.context
        browser = caller.browser
        compat = compatRequest
        manual = manualRequest
        this.inlinePresent = inlinePresent?.let(MetricValues::boolean) ?: UNKNOWN
    }

    fun reachedStage(newStage: RequestStage) {
        stage = newStage
    }

    fun recordFields(count: Int) {
        fieldsBucket = MetricBuckets.count(count)
        stage = RequestStage.Extraction
    }

    fun recordClusters(
        count: Int,
        focused: Boolean,
        urlResolved: Boolean
    ) {
        clusterBucket = MetricBuckets.count(count)
        focusState = if (focused) "focused" else "not_focused"
        urlResolution = if (urlResolved) "resolved" else "empty"
        stage = RequestStage.Clustering
    }

    fun recordOfferedItems(count: Int) {
        offeredItemsBucket = MetricBuckets.count(count)
    }

    fun finish(outcome: RequestOutcome) {
        if (!sampled) return
        if (!finished.compareAndSet(false, true)) return
        telemetryManager.sendEvent(
            AutofillRequestFinished(
                callerContext = callerContext,
                browser = browser,
                compatRequest = compat,
                manualRequest = manual,
                inlineRequestPresent = inlinePresent,
                outcome = outcome,
                lastStage = stage,
                focusState = focusState,
                detectedFieldsBucket = fieldsBucket,
                clusterCountBucket = clusterBucket,
                urlResolution = urlResolution,
                offeredItemsBucket = offeredItemsBucket,
                totalDuration = MetricBuckets.durationMillis((clockNanos() - startNanos) / NANOS_PER_MILLI)
            )
        )
    }

    companion object {
        private const val NANOS_PER_MILLI = 1_000_000L

        fun start(
            telemetryManager: TelemetryManager,
            sampler: RequestSampler = DefaultRequestSampler,
            clockNanos: () -> Long = System::nanoTime
        ) = AutofillRequestMetrics(telemetryManager, sampler.sample(), clockNanos, clockNanos())
    }
}
