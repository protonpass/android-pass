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

package proton.android.pass.telemetry.api.metrics

import proton.android.pass.preferences.FeatureFlag
import proton.android.pass.telemetry.api.TelemetryEvent.DeferredTelemetryEvent

/** Who issued the request. Shared by the autofill and Credential Manager request events. */
enum class CallerContext(val value: String) {
    App("app"),
    Browser("browser"),
    Unknown("unknown")
}

/** Decides at the start of a request/operation whether it is measured. */
fun interface RequestSampler {
    fun sample(): Boolean
}

object DefaultRequestSampler : RequestSampler {
    private const val RATE = 0.10
    override fun sample(): Boolean = kotlin.random.Random.nextDouble() < RATE
}

/**
 * Names of the flag-gated events and the flag that gates each one.
 * Stored entries only keep the name, so the uploader filters on it.
 */
enum class FlagGatedTelemetryEventNames(val eventName: String, val flag: FeatureFlag) {
    AutofillRequestFinished("autofill.request_finished", FeatureFlag.PASS_AUTOFILL_PASSKEY_TELEMETRY),
    AutofillSelectionFinished("autofill.selection_finished", FeatureFlag.PASS_AUTOFILL_PASSKEY_TELEMETRY),
    CredentialManagerRequestFinished(
        "credential_manager.request_finished",
        FeatureFlag.PASS_AUTOFILL_PASSKEY_TELEMETRY
    ),
    PasskeyOperationStarted("passkey.operation_started", FeatureFlag.PASS_AUTOFILL_PASSKEY_TELEMETRY),
    PasskeyOperationFinished("passkey.operation_finished", FeatureFlag.PASS_AUTOFILL_PASSKEY_TELEMETRY)
}

/**
 * Base of the events dropped at upload while their [FlagGatedTelemetryEventNames.flag] is off,
 * so their volume can be cut without a release.
 * The name can only come from [FlagGatedTelemetryEventNames], so the uploader always knows its flag.
 */
open class FlagGatedTelemetryEvent(
    name: FlagGatedTelemetryEventNames
) : DeferredTelemetryEvent(name.eventName)

/** Values shared by every v1 event. `unknown`, `not_reached` and `not_applicable` are distinct, never "0". */
object MetricValues {
    const val UNKNOWN = "unknown"
    const val NOT_REACHED = "not_reached"
    const val NOT_APPLICABLE = "not_applicable"

    /** Booleans use "1"/"0", like the existing web dimensions. */
    fun boolean(value: Boolean) = if (value) "1" else "0"
}

object MetricBuckets {
    private const val MAX_SMALL_COUNT = 5
    private const val DURATION_50_MS = 50L
    private const val DURATION_100_MS = 100L
    private const val DURATION_250_MS = 250L
    private const val DURATION_500_MS = 500L
    private const val DURATION_1_S = 1_000L
    private const val DURATION_2_S = 2_000L
    private const val DURATION_4_S = 4_000L
    private const val DURATION_5_S = 5_000L
    private const val DURATION_15_S = 15_000L
    private const val DURATION_60_S = 60_000L

    fun count(value: Int): String = when {
        value <= 0 -> "0"
        value == 1 -> "1"
        value <= MAX_SMALL_COUNT -> "2_5"
        else -> "6_plus"
    }

    fun durationMillis(ms: Long): String = when {
        ms < 0 -> MetricValues.UNKNOWN
        ms < DURATION_50_MS -> "lt_50"
        ms < DURATION_100_MS -> "50_99"
        ms < DURATION_250_MS -> "100_249"
        ms < DURATION_500_MS -> "250_499"
        ms < DURATION_1_S -> "500_999"
        ms < DURATION_2_S -> "1000_1999"
        ms < DURATION_4_S -> "2000_3999"
        else -> "4000_plus"
    }

    /** Duration of a user-driven interaction (passkey operations). */
    fun interactionDurationMillis(ms: Long): String = when {
        ms < 0 -> MetricValues.UNKNOWN
        ms < DURATION_1_S -> "lt_1s"
        ms < DURATION_5_S -> "1_4s"
        ms < DURATION_15_S -> "5_14s"
        ms < DURATION_60_S -> "15_59s"
        else -> "60s_plus"
    }
}

/** Closed browser family list. Any other package maps to `other_browser`; the package itself is never sent. */
object BrowserFamily {
    const val NOT_BROWSER = "not_browser"
    const val OTHER = "other_browser"

    private val families = listOf(
        "chromium" to setOf("org.chromium.chrome"),
        "chrome" to setOf("com.android.chrome", "com.chrome.beta", "com.google.android.apps.chrome"),
        "firefox" to setOf("org.mozilla.firefox", "org.mozilla.firefox_beta", "org.mozilla.fenix", "org.mozilla.focus"),
        "edge" to setOf("com.microsoft.emmx", "com.microsoft.emmx.beta"),
        "brave" to setOf("com.brave.browser", "com.brave.browser_beta", "com.brave.browser_default"),
        "samsung_internet" to setOf("com.sec.android.app.sbrowser", "com.sec.android.app.sbrowser.beta"),
        "duckduckgo" to setOf("com.duckduckgo.mobile.android")
    )

    /** Family of a package already known to be a browser. */
    fun of(packageName: String): String = families.firstOrNull { packageName in it.second }?.first ?: OTHER

    fun isKnownFamily(packageName: String): Boolean = families.any { packageName in it.second }
}
