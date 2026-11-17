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

package proton.android.pass.biometry

import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import proton.android.pass.common.api.some
import proton.android.pass.preferences.HasAuthenticated
import proton.android.pass.preferences.UserPreferencesRepository
import javax.inject.Inject

class ExtendAuthTimeImpl @Inject constructor(
    private val biometryAuthTimeHolder: BiometryAuthTimeHolder,
    private val bootCountRetriever: BootCountRetriever,
    private val elapsedTimeProvider: ElapsedTimeProvider,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val authOverrideState: AuthOverrideState
) : ExtendAuthTime {
    override suspend fun invoke() {
        if (!isAuthenticated() || authOverrideState.isAuthOverrideActive()) return
        lock(authOverrideState.consumeExpiredAuthOverride() ?: elapsedTimeProvider.getElapsedTime())
    }

    override suspend fun applyExpiredAuthOverride() {
        withContext(NonCancellable) {
            val expiredAt = authOverrideState.consumeExpiredAuthOverride() ?: return@withContext
            if (isAuthenticated()) lock(expiredAt)
        }
    }

    private suspend fun isAuthenticated() = userPreferencesRepository.getHasAuthenticated()
        .first() is HasAuthenticated.Authenticated

    private suspend fun lock(authTime: Long) {
        userPreferencesRepository.setHasAuthenticated(HasAuthenticated.NotAuthenticated)
        biometryAuthTimeHolder.storeBiometryAuthData(
            AuthData(
                authTime = authTime.some(),
                bootCount = bootCountRetriever.get().some()
            )
        )
    }
}
