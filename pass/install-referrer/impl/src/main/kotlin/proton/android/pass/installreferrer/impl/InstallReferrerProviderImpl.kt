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

package proton.android.pass.installreferrer.impl

import android.content.Context
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import proton.android.pass.log.api.PassLogger
import proton.android.pass.telemetry.api.GooglePlayInstallReferrer
import proton.android.pass.telemetry.api.InstallReferrerProvider
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds

@Singleton
class InstallReferrerProviderImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : InstallReferrerProvider {

    private var cachedReferrer: GooglePlayInstallReferrer? = null

    override suspend fun getInstallReferrer(): GooglePlayInstallReferrer {
        cachedReferrer?.let { return it }
        for (attempt in 1..MAX_ATTEMPTS) {
            val referrer = withTimeoutOrNull(TIMEOUT) { fetchReferrer() }
            if (referrer != null) {
                cachedReferrer = referrer
                return referrer
            }
            PassLogger.w(TAG, "Install referrer unavailable (attempt $attempt of $MAX_ATTEMPTS)")
            if (attempt < MAX_ATTEMPTS) delay(RETRY_DELAY)
        }
        return GooglePlayInstallReferrer()
    }

    private suspend fun fetchReferrer(): GooglePlayInstallReferrer? = suspendCancellableCoroutine { continuation ->
        val client = InstallReferrerClient.newBuilder(context).build()

        continuation.invokeOnCancellation {
            runCatching { client.endConnection() }
        }

        client.startConnection(object : InstallReferrerStateListener {
            override fun onInstallReferrerSetupFinished(responseCode: Int) {
                val referrer = when (responseCode) {
                    InstallReferrerClient.InstallReferrerResponse.OK -> {
                        runCatching {
                            val details = client.installReferrer
                            GooglePlayInstallReferrer(
                                referrer = details.installReferrer,
                                clickTimestampSeconds = details.referrerClickTimestampSeconds
                                    .takeIf { it > 0 },
                                installBeginTimestampSeconds = details.installBeginTimestampSeconds
                                    .takeIf { it > 0 }
                            )
                        }.onFailure {
                            PassLogger.w(TAG, "Error reading install referrer")
                            PassLogger.w(TAG, it)
                        }.getOrNull()
                    }
                    InstallReferrerClient.InstallReferrerResponse.SERVICE_UNAVAILABLE,
                    InstallReferrerClient.InstallReferrerResponse.SERVICE_DISCONNECTED -> null
                    else -> {
                        PassLogger.i(TAG, "Install referrer not available, response code: $responseCode")
                        GooglePlayInstallReferrer()
                    }
                }
                runCatching { client.endConnection() }
                if (continuation.isActive) {
                    continuation.resume(referrer)
                }
            }

            override fun onInstallReferrerServiceDisconnected() {
                PassLogger.w(TAG, "Install referrer service disconnected")
                if (continuation.isActive) {
                    continuation.resume(null)
                }
            }
        })
    }

    private companion object {
        const val TAG = "InstallReferrerProviderImpl"
        const val MAX_ATTEMPTS = 3
        val TIMEOUT = 5.seconds
        val RETRY_DELAY = 2.seconds
    }
}
