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

package proton.android.pass.ui

import proton.android.pass.crypto.api.context.EncryptionContextProvider
import proton.android.pass.data.api.usecases.GetPrimaryUserId
import proton.android.pass.data.api.usecases.extrapassword.AuthWithExtraPassword
import proton.android.pass.data.api.usecases.extrapassword.RemoveExtraPassword
import proton.android.pass.data.api.usecases.extrapassword.SetupExtraPassword
import proton.android.pass.log.api.PassLogger
import javax.inject.Inject

class InternalDrawerExtraPasswordActions @Inject constructor(
    private val setupExtraPassword: SetupExtraPassword,
    private val authWithExtraPassword: AuthWithExtraPassword,
    private val removeExtraPassword: RemoveExtraPassword,
    private val encryptionContextProvider: EncryptionContextProvider,
    private val getPrimaryUserId: GetPrimaryUserId
) {

    suspend fun setAccessKey() {
        val encrypted = encryptionContextProvider.withEncryptionContext { encrypt(PASSWORD) }
        runCatching {
            setupExtraPassword(encrypted)
        }.onSuccess {
            PassLogger.i(TAG, "Access key set successfully")
        }.onFailure {
            PassLogger.w(TAG, "Error setting access key")
            PassLogger.w(TAG, it)
        }
    }

    suspend fun performSrp() {
        val encrypted = encryptionContextProvider.withEncryptionContext { encrypt(PASSWORD) }
        val userId = getPrimaryUserId() ?: run {
            PassLogger.w(TAG, "No primary user id")
            return
        }
        runCatching {
            authWithExtraPassword(userId, encrypted)
        }.onSuccess {
            PassLogger.i(TAG, "SRP performed successfully. Result: $it")
        }.onFailure {
            PassLogger.w(TAG, "Error performing SRP key")
            PassLogger.w(TAG, it)
        }
    }

    suspend fun removeAccessKey() {
        runCatching {
            removeExtraPassword.invoke()
        }.onSuccess {
            PassLogger.i(TAG, "Access key removed successfully")
        }.onFailure {
            PassLogger.w(TAG, "Error removing access key")
            PassLogger.w(TAG, it)
        }
    }

    private companion object {

        private const val TAG = "InternalDrawerExtraPasswordActions"
        private const val PASSWORD = "MyPassword"

    }
}
