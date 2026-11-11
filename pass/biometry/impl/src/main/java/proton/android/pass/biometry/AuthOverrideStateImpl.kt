/*
 * Copyright (c) 2025-2026 Proton AG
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

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthOverrideStateImpl @Inject constructor(
    private val elapsedTimeProvider: ElapsedTimeProvider
) : AuthOverrideState {

    private var armedAtMillis: Long? = null
    private var expiredAtMillis: Long? = null

    @Synchronized
    override fun setAuthOverride(enabled: Boolean) {
        retireIfExpired()
        armedAtMillis = if (enabled) elapsedTimeProvider.getElapsedTime() else null
    }

    @Synchronized
    override fun isAuthOverrideActive(): Boolean {
        val armedAt = armedAtMillis ?: return false
        return elapsedTimeProvider.getElapsedTime() - armedAt <= OVERRIDE_TTL_MILLIS
    }

    @Synchronized
    override fun consumeExpiredAuthOverride(): Long? {
        retireIfExpired()
        return expiredAtMillis.also { expiredAtMillis = null }
    }

    private fun retireIfExpired() {
        val armedAt = armedAtMillis ?: return
        if (elapsedTimeProvider.getElapsedTime() - armedAt > OVERRIDE_TTL_MILLIS) {
            expiredAtMillis = expiredAtMillis ?: armedAt
            armedAtMillis = null
        }
    }

    private companion object {
        private const val OVERRIDE_TTL_MILLIS = 60_000L
    }
}
