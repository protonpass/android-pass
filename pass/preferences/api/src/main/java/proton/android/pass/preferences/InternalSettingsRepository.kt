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

import kotlinx.coroutines.flow.Flow
import proton.android.pass.common.api.Option
import proton.android.pass.domain.UserId
import java.util.UUID

@Suppress("TooManyFunctions", "ComplexInterface")
interface InternalSettingsRepository {

    fun setLastUnlockedTime(time: Long): Result<Unit>
    fun getLastUnlockedTime(): Flow<Option<Long>>

    fun setBootCount(count: Long): Result<Unit>
    fun getBootCount(): Flow<Option<Long>>

    fun setDeclinedUpdateVersion(versionDeclined: String): Result<Unit>
    fun getDeclinedUpdateVersion(): Flow<String>

    fun setHomeSortingOption(sortingOption: SortingOptionPreference): Result<Unit>
    fun getHomeSortingOption(): Flow<SortingOptionPreference>

    fun setHomeFilterOption(filterOption: FilterOptionPreference): Result<Unit>
    fun getHomeFilterOption(): Flow<FilterOptionPreference>

    fun setAutofillSortingOption(sortingOption: SortingOptionPreference): Result<Unit>
    fun getAutofillSortingOption(): Flow<SortingOptionPreference>

    fun setAutofillFilterOption(filterOption: FilterOptionPreference): Result<Unit>
    fun getAutofillFilterOption(): Flow<FilterOptionPreference>

    fun setSelectedVault(userId: UserId, selectedVault: SelectedVaultPreference): Result<Unit>
    fun getSelectedVault(userId: UserId): Flow<SelectedVaultPreference>

    fun setPinAttemptsCount(count: Int): Result<Unit>
    fun getPinAttemptsCount(): Flow<Int>

    fun setMasterPasswordAttemptsCount(userId: UserId, count: Int): Result<Unit>
    fun getMasterPasswordAttemptsCount(userId: UserId): Flow<Int>
    fun clearMasterPasswordAttemptsCount(): Result<Unit>

    fun setItemCreateCount(count: Int): Result<Unit>
    fun getItemCreateCount(): Flow<Int>

    fun setHasDismissedNotificationRationale(value: Boolean): Result<Unit>
    fun hasDismissedNotificationRationale(): Flow<Boolean>

    fun setInAppReviewTriggered(value: Boolean): Result<Unit>
    fun getInAppReviewTriggered(): Flow<Boolean>

    fun setAppUsage(appUsageConfig: AppUsageConfig): Result<Unit>
    fun getAppUsage(): Flow<AppUsageConfig>

    fun setItemAutofillCount(count: Int): Result<Unit>
    fun getItemAutofillCount(): Flow<Int>

    fun setDarkWebAliasMessageVisibility(visibility: IsDarkWebAliasMessageDismissedPreference): Result<Unit>
    fun getDarkWebAliasMessageVisibility(): Flow<IsDarkWebAliasMessageDismissedPreference>

    fun setLastItemAutofill(lastItemAutofillPreference: LastItemAutofillPreference): Result<Unit>
    fun getLastItemAutofill(): Flow<Option<LastItemAutofillPreference>>

    fun setHasShownAliasContactsOnboarding(value: Boolean): Result<Unit>
    fun hasShownAliasContactsOnboarding(): Flow<Boolean>

    fun setLastTimeUserHasSeenIAM(value: LastTimeUserHasSeenIAMPreference): Result<Unit>
    fun getLastTimeUserHasSeenIAM(userId: UserId): Flow<Option<LastTimeUserHasSeenIAMPreference>>

    fun setDefaultVaultHasBeenCreated(userId: UserId): Result<Unit>
    fun hasDefaultVaultBeenCreated(userId: UserId): Flow<Boolean>

    fun getPersistentUUID(): Flow<UUID>

    fun clearSettings(): Result<Unit>

    fun setHasShownItemInSharedVaultWarning(value: Boolean): Result<Unit>
    fun hasShownItemInSharedVaultWarning(): Flow<Boolean>

    fun setHasShownReloadAppWarning(value: Boolean): Result<Unit>
    fun hasShownReloadAppWarning(): Flow<Boolean>

    fun setTelemetryGrowthInstallEventSent(value: Boolean): Result<Unit>
    fun hasTelemetryGrowthInstallEventBeenSent(): Flow<Boolean>

    fun addTelemetryGrowthSentAction(action: String): Result<Unit>
    fun getTelemetryGrowthSentActions(): Flow<Set<String>>

    fun setLastBackgroundTimestamp(timestampMs: Long): Result<Unit>
    fun getLastBackgroundTimestamp(): Flow<Long>

    suspend fun setSearchIndexRebuildTime(userId: UserId, time: Long)
    suspend fun getSearchIndexRebuildTime(userId: UserId): Long

    /**
     * Atomically reads, transforms and writes the folders repair state for [userId]. Several
     * callers write it, so a read-modify-write over a snapshot would clobber a concurrent `done`.
     */
    suspend fun updateForceSyncFolderPreference(
        userId: UserId,
        transform: (ForceSyncFolderPreference) -> ForceSyncFolderPreference
    )

    suspend fun getForceSyncFolderPreference(userId: UserId): ForceSyncFolderPreference

    fun addTrustedAutofillPackage(packageName: String, fingerprints: Set<String>): Result<Unit>
    fun removeTrustedAutofillPackage(packageName: String): Result<Unit>
    fun getTrustedAutofillPackages(): Flow<Map<String, Set<String>>>
}
