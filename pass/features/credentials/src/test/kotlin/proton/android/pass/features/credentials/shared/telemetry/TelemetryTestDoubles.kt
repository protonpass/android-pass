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

import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationMetricsFactory
import proton.android.pass.telemetry.api.TelemetryManager
import proton.android.pass.telemetry.api.metrics.RequestSampler

/** Sampler whose decision is fixed by the test. `false` means the invocation is not sampled. */
internal class FakeRequestSampler(private val sampled: Boolean) : RequestSampler {
    override fun sample(): Boolean = sampled
}

/** Clock that only moves when the test advances it. */
internal class FakeNanoClock {
    var nanos: Long = 0L
}

internal fun fakeCredentialRequestMetricsFactory(
    telemetryManager: TelemetryManager,
    sampled: Boolean = true,
    clock: FakeNanoClock = FakeNanoClock()
) = CredentialRequestMetricsFactory(
    telemetryManager = telemetryManager,
    sampler = FakeRequestSampler(sampled),
    clockNanos = { clock.nanos }
)

internal fun fakePasskeyOperationMetricsFactory(
    telemetryManager: TelemetryManager,
    sampled: Boolean = true,
    clock: FakeNanoClock = FakeNanoClock()
) = PasskeyOperationMetricsFactory(
    telemetryManager = telemetryManager,
    sampler = FakeRequestSampler(sampled),
    clockNanos = { clock.nanos }
)
