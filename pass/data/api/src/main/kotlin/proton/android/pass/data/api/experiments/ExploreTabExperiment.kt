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

package proton.android.pass.data.api.experiments

import proton.android.pass.domain.UserId
import proton.android.pass.telemetry.api.TelemetryEvent.DeferredTelemetryEvent

/**
 * A/B experiment on the Explore tab. The group of an account is the state of the PassExploreTab
 * feature flag, which is assigned per account on the Unleash side. The client only reports it.
 */
enum class ExploreTabExperimentVariant(val telemetryValue: String) {
    Off("off"),
    On("on");

    companion object {
        fun from(flagEnabled: Boolean): ExploreTabExperimentVariant = if (flagEnabled) On else Off
    }
}

data class ExploreTabExperimentAssignment(
    val userId: UserId,
    val variant: ExploreTabExperimentVariant
)

object ExploreTabExperiment {
    const val VARIANT_DIMENSION = "experiment_variant"
    const val ENROLLED_EVENT = "experiment_enrolled"
}

/**
 * Sent once per cold start once the feature flags are resolved, whether the flag is on or off, so
 * that the users without the tab are counted too.
 */
data class ExperimentEnrolled(
    override val userId: UserId,
    private val variant: ExploreTabExperimentVariant
) : DeferredTelemetryEvent(ExploreTabExperiment.ENROLLED_EVENT) {

    override fun dimensions(): Map<String, String> = mapOf(
        ExploreTabExperiment.VARIANT_DIMENSION to variant.telemetryValue
    )
}
