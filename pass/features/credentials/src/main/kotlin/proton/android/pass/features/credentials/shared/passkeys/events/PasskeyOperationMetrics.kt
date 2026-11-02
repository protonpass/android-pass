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

import proton.android.pass.features.credentials.shared.telemetry.CredentialRequestMetrics
import proton.android.pass.telemetry.api.TelemetryManager
import proton.android.pass.telemetry.api.metrics.CallerContext
import proton.android.pass.telemetry.api.metrics.DefaultRequestSampler
import proton.android.pass.telemetry.api.metrics.MetricBuckets
import proton.android.pass.telemetry.api.metrics.RequestSampler
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/**
 * Accumulator for one passkey operation (create, select or use). It lives in the ViewModel so it survives activity
 * recreation. The start event is emitted when the operation is created; [finish] emits the terminal event at most
 * once. Not sampled operations emit nothing.
 */
internal class PasskeyOperationMetrics internal constructor(
    private val telemetryManager: TelemetryManager,
    private val operation: PasskeyOperation,
    private val entryRoute: PasskeyEntryRoute,
    private val sampled: Boolean,
    private val clockNanos: () -> Long,
    private val startNanos: Long,
    private val callerContext: CallerContext,
    private val browser: String
) {

    private val finished = AtomicBoolean(false)

    @Volatile private var storageState = if (operation == PasskeyOperation.Create) {
        PasskeyStorageState.NotStored
    } else {
        PasskeyStorageState.NotApplicable
    }

    fun recordStorage(state: PasskeyStorageState) {
        if (!sampled) return
        storageState = state
    }

    fun finish(outcome: PasskeyOperationOutcome, lastStage: PasskeyLastStage) {
        if (!sampled) return
        if (!finished.compareAndSet(false, true)) return
        val elapsedMillis = (clockNanos() - startNanos) / NANOS_PER_MILLI
        telemetryManager.sendEvent(
            PasskeyOperationFinished(
                operation = operation,
                entryRoute = entryRoute,
                outcome = outcome,
                lastStage = lastStage,
                storageState = storageState,
                interactionDuration = MetricBuckets.interactionDurationMillis(elapsedMillis),
                callerContext = callerContext,
                browser = browser
            )
        )
    }

    companion object {
        private const val NANOS_PER_MILLI = 1_000_000L
    }

}

/** Creates operation accumulators and emits the start event for sampled operations. */
internal class PasskeyOperationMetricsFactory internal constructor(
    private val telemetryManager: TelemetryManager,
    private val sampler: RequestSampler,
    private val clockNanos: () -> Long
) {

    @Inject
    constructor(telemetryManager: TelemetryManager) : this(
        telemetryManager = telemetryManager,
        sampler = DefaultRequestSampler,
        clockNanos = System::nanoTime
    )

    fun start(
        operation: PasskeyOperation,
        entryRoute: PasskeyEntryRoute,
        packageName: String? = null,
        originPopulated: Boolean? = null
    ): PasskeyOperationMetrics {
        val (callerContext, browser) = CredentialRequestMetrics.resolveCaller(packageName, originPopulated)
        val sampled = sampler.sample()
        if (sampled) {
            telemetryManager.sendEvent(
                PasskeyOperationStarted(
                    operation = operation,
                    entryRoute = entryRoute,
                    callerContext = callerContext,
                    browser = browser
                )
            )
        }
        return PasskeyOperationMetrics(
            telemetryManager = telemetryManager,
            operation = operation,
            entryRoute = entryRoute,
            sampled = sampled,
            clockNanos = clockNanos,
            startNanos = clockNanos(),
            callerContext = callerContext,
            browser = browser
        )
    }

}
