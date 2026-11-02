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

import proton.android.pass.telemetry.api.TelemetryManager
import proton.android.pass.telemetry.api.metrics.BrowserFamily
import proton.android.pass.telemetry.api.metrics.CallerContext
import proton.android.pass.telemetry.api.metrics.DefaultRequestSampler
import proton.android.pass.telemetry.api.metrics.MetricBuckets
import proton.android.pass.telemetry.api.metrics.MetricValues
import proton.android.pass.telemetry.api.metrics.RequestSampler
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/**
 * Per-invocation accumulator for the Credential Manager provider service. The sampling decision and the clock start
 * are fixed when it is created. [finish] emits at most once, so each invocation has a single terminal event whichever
 * path reaches it first. Not sampled invocations do nothing.
 */
class CredentialRequestMetrics internal constructor(
    private val telemetryManager: TelemetryManager,
    private val operation: CredentialOperation,
    private val sampled: Boolean,
    private val clockNanos: () -> Long,
    private val startNanos: Long
) {

    private val finished = AtomicBoolean(false)

    private val passkeyOptions = CopyOnWriteArrayList<PasskeyOptionRecord>()

    @Volatile private var credentialTypes = CredentialTypes.None

    @Volatile private var expectedPasskeyOptions = 0

    @Volatile private var callerContext = CallerContext.Unknown

    @Volatile private var browser = MetricValues.UNKNOWN

    @Volatile private var lastStage = CredentialStage.Entry

    /**
     * [packageName] is only read to derive the browser family, it is never sent. [originPopulated] is the caller
     * information reported by the framework: a populated origin means a browser caller, a missing one a native app.
     */
    fun recordRequest(
        types: CredentialTypes,
        passkeyOptionCount: Int,
        packageName: String?,
        originPopulated: Boolean?
    ) {
        if (!sampled) return
        credentialTypes = types
        expectedPasskeyOptions = passkeyOptionCount
        val (caller, browserValue) = resolveCaller(packageName, originPopulated)
        callerContext = caller
        browser = browserValue
    }

    fun recordPasskeyOption(result: PasskeyOptionResult, entryCount: Int) {
        if (!sampled) return
        passkeyOptions.add(PasskeyOptionRecord(result, entryCount))
    }

    fun reachedStage(stage: CredentialStage) {
        if (!sampled) return
        lastStage = stage
    }

    fun finish(outcome: CredentialOutcome) {
        if (!sampled) return
        if (!finished.compareAndSet(false, true)) return
        val processed = passkeyOptions.toList()
        val complete = processed.size >= expectedPasskeyOptions && !outcome.isInterrupted()
        telemetryManager.sendEvent(
            CredentialRequestFinished(
                operation = operation,
                credentialTypes = credentialTypes,
                callerContext = callerContext,
                browser = browser,
                outcome = outcome,
                passkeyEntriesBucket = passkeyEntriesBucket(processed, complete),
                passkeyOptionResults = passkeyOptionResults(processed, complete),
                lastStage = lastStage,
                totalDuration = MetricBuckets.durationMillis((clockNanos() - startNanos) / NANOS_PER_MILLI)
            )
        )
    }

    private fun passkeyEntriesBucket(processed: List<PasskeyOptionRecord>, complete: Boolean): String = when {
        operation == CredentialOperation.BeginCreate -> MetricValues.NOT_APPLICABLE
        !complete -> MetricValues.UNKNOWN
        else -> MetricBuckets.count(processed.sumOf { it.entryCount })
    }

    private fun passkeyOptionResults(processed: List<PasskeyOptionRecord>, complete: Boolean): String = when {
        operation == CredentialOperation.BeginCreate -> MetricValues.NOT_APPLICABLE
        expectedPasskeyOptions == 0 -> NONE
        !complete -> MetricValues.UNKNOWN
        else -> aggregate(processed.map { it.result }.toSet())
    }

    private fun aggregate(results: Set<PasskeyOptionResult>): String = when (results) {
        setOf(PasskeyOptionResult.Candidates) -> ALL_CANDIDATES
        setOf(PasskeyOptionResult.NoCandidates) -> ALL_NO_CANDIDATES
        setOf(PasskeyOptionResult.InvalidRequestJson) -> ALL_INVALID_REQUEST_JSON
        setOf(PasskeyOptionResult.OriginRejected) -> ALL_ORIGIN_REJECTED
        else -> MIXED
    }

    private fun CredentialOutcome.isInterrupted(): Boolean =
        this == CredentialOutcome.Cancelled || this == CredentialOutcome.InternalError

    private data class PasskeyOptionRecord(val result: PasskeyOptionResult, val entryCount: Int)

    companion object {
        private const val NANOS_PER_MILLI = 1_000_000L
        private const val NONE = "none"
        private const val ALL_CANDIDATES = "all_candidates"
        private const val ALL_NO_CANDIDATES = "all_no_candidates"
        private const val ALL_INVALID_REQUEST_JSON = "all_invalid_request_json"
        private const val ALL_ORIGIN_REJECTED = "all_origin_rejected"
        private const val MIXED = "mixed"

        internal fun resolveCaller(packageName: String?, originPopulated: Boolean?): Pair<CallerContext, String> {
            val knownPackage = !packageName.isNullOrEmpty()
            return when {
                originPopulated == null || !knownPackage -> CallerContext.Unknown to MetricValues.UNKNOWN
                originPopulated -> CallerContext.Browser to browserFamily(requireNotNull(packageName))
                else -> CallerContext.App to BrowserFamily.NOT_BROWSER
            }
        }

        private fun browserFamily(packageName: String): String =
            if (BrowserFamily.isKnownFamily(packageName)) BrowserFamily.of(packageName) else BrowserFamily.OTHER
    }

}

/** Factory bound to the injected [TelemetryManager]. Tests build it with a fake sampler and clock. */
class CredentialRequestMetricsFactory internal constructor(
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

    fun start(operation: CredentialOperation): CredentialRequestMetrics = CredentialRequestMetrics(
        telemetryManager = telemetryManager,
        operation = operation,
        sampled = sampler.sample(),
        clockNanos = clockNanos,
        startNanos = clockNanos()
    )

}
