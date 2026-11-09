/*
 * Copyright (c) 2023-2026 Proton AG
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

package proton.android.pass.preferences

import proton.android.pass.domain.UserId
import kotlinx.coroutines.flow.Flow

interface FeatureFlagsPreferencesRepository {

    operator fun <T> get(featureFlag: FeatureFlag): Flow<T>

    operator fun <T> get(featureFlag: FeatureFlag, userId: UserId): Flow<T>

    /**
     * Resolves a feature flag for a decision that must not use an unresolved default value.
     * An explicit local override takes precedence over the remote value.
     */
    suspend fun awaitResolved(featureFlag: FeatureFlag, userId: UserId): Boolean

    /**
     * Reads a feature flag without any network call: the local override, else the cached
     * remote value, else the default.
     */
    suspend fun getCached(featureFlag: FeatureFlag, userId: UserId): Boolean

    /**
     * Like [getCached], but returns null instead of the default when there is neither a local
     * override nor a cached remote value and no refresh has succeeded for the user yet, so callers
     * can tell "not fetched yet" from "off". Once a refresh has succeeded, a flag missing from the
     * remote value resolves to its default.
     */
    suspend fun getCachedOrNull(featureFlag: FeatureFlag, userId: UserId): Boolean?

    suspend fun refreshRemote(userId: UserId)

    fun <T> set(featureFlag: FeatureFlag, value: T? = null): Result<Unit>

    fun observeForAllUsers(featureFlag: FeatureFlag): Flow<Boolean>

}
