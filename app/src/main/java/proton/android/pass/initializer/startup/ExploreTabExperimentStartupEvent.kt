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

package proton.android.pass.initializer.startup

import proton.android.pass.data.api.experiments.ExperimentEnrolled
import proton.android.pass.data.api.usecases.GetExploreTabExperimentVariant
import proton.android.pass.telemetry.api.TelemetryEvent
import javax.inject.Inject

/**
 * Reports the state of the Explore tab flag. Returns nothing when there is no variant, such as on
 * Quest or when the flag could not be fetched.
 */
class ExploreTabExperimentStartupEvent @Inject constructor(
    private val getExploreTabExperimentVariant: GetExploreTabExperimentVariant
) : StartupTelemetryEventProvider {

    override suspend fun provide(): TelemetryEvent? = getExploreTabExperimentVariant()
        ?.let { ExperimentEnrolled(userId = it.userId, variant = it.variant) }
}
