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

package proton.android.pass.data.impl.usecases

import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import proton.android.pass.appconfig.api.AppConfig
import proton.android.pass.appconfig.api.BuildFlavor
import proton.android.pass.common.api.safeRunCatching
import proton.android.pass.data.api.experiments.ExploreTabExperimentAssignment
import proton.android.pass.data.api.experiments.ExploreTabExperimentVariant
import proton.android.pass.data.api.usecases.GetExploreTabExperimentVariant
import proton.android.pass.data.api.usecases.ObservePrimaryUserId
import proton.android.pass.domain.UserId
import proton.android.pass.preferences.FeatureFlag
import proton.android.pass.preferences.FeatureFlagsPreferencesRepository
import javax.inject.Inject

class GetExploreTabExperimentVariantImpl @Inject constructor(
    private val featureFlagsRepository: FeatureFlagsPreferencesRepository,
    private val observePrimaryUserId: ObservePrimaryUserId,
    private val appConfig: AppConfig
) : GetExploreTabExperimentVariant {

    override suspend fun invoke(): ExploreTabExperimentAssignment? {
        if (appConfig.flavor is BuildFlavor.Quest) return null

        val userId = observePrimaryUserId().filterNotNull().first()
        val enabled = readCached(userId)
            ?: run {
                safeRunCatching { featureFlagsRepository.refreshRemote(userId) }
                readCached(userId)
            }
            ?: return null
        return ExploreTabExperimentAssignment(userId, ExploreTabExperimentVariant.from(enabled))
    }

    private suspend fun readCached(userId: UserId): Boolean? =
        featureFlagsRepository.getCachedOrNull(FeatureFlag.PASS_EXPLORE_TAB, userId)
}
