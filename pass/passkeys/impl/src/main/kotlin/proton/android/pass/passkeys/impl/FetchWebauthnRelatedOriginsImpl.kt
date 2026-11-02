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

package proton.android.pass.passkeys.impl

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import proton.android.pass.common.api.Some
import proton.android.pass.common.api.safeRunCatching
import proton.android.pass.common.api.toLogToken
import proton.android.pass.commonrust.MobileWebauthnClientFetcher
import proton.android.pass.data.api.url.HostInfo
import proton.android.pass.data.api.url.HostParser
import proton.android.pass.log.api.PassLogger
import proton.android.pass.passkeys.api.FetchWebauthnRelatedOrigins
import proton.android.pass.passkeys.api.RelatedOriginsResult
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
internal class FetchWebauthnRelatedOriginsImpl @Inject constructor(
    private val fetcher: MobileWebauthnClientFetcher,
    private val clock: Clock,
    private val hostParser: HostParser
) : FetchWebauthnRelatedOrigins {

    // A passkey flow reads the manifest up to three times within seconds: cache it for one round trip.
    private val cache = mutableMapOf<String, CachedManifest>()
    private val mutex = Mutex()

    private data class CachedManifest(val origins: List<String>, val fetchedAtMs: Long)

    override suspend fun invoke(rpId: String): RelatedOriginsResult {
        mutex.withLock {
            val cached = cache[rpId]
            if (cached != null && isFresh(cached)) return RelatedOriginsResult.Available(cached.origins)
        }
        return when (val origins = fetchManifest(rpId)) {
            null -> RelatedOriginsResult.Unavailable
            else -> {
                mutex.withLock { cache[rpId] = CachedManifest(origins, nowMs()) }
                RelatedOriginsResult.Available(origins)
            }
        }
    }

    private fun isFresh(cached: CachedManifest): Boolean = nowMs() - cached.fetchedAtMs <= CACHE_TTL_MS

    private fun nowMs(): Long = clock.now().toEpochMilliseconds()

    private suspend fun fetchManifest(rpId: String): List<String>? {
        return safeRunCatching {
            val response = fetcher.fetch("https://$rpId/.well-known/webauthn")
            // The client follows redirects: like the Rust core, trust only a manifest served from rpId.
            val finalHost = runCatching { java.net.URI(response.finalUrl).host }.getOrNull()
            require(finalHost.equals(rpId, ignoreCase = true)) { "manifest redirected off rpId" }
            capByRegistrableLabels(response.origins)
        }.getOrElse { error ->
            PassLogger.w(TAG, "related-origins fetch failed for rpId=${rpId.toLogToken()}: ${error.message}")
            null
        }
    }

    // WebAuthn L3 5.11: only the first MAX_REGISTRABLE_LABELS distinct registrable labels count.
    // Origins past that, or without a registrable domain, are ignored.
    private fun capByRegistrableLabels(origins: List<String>): List<String> {
        val labels = mutableSetOf<String>()
        return origins.filter { origin ->
            val label = registrableLabel(origin) ?: return@filter false
            labels.contains(label) || labels.size < MAX_REGISTRABLE_LABELS && labels.add(label)
        }
    }

    private fun registrableLabel(origin: String): String? {
        val host = hostParser.parse(origin).getOrNull() as? HostInfo.Host ?: return null
        return host.domain.lowercase().takeIf { host.tld is Some }
    }

    internal companion object {
        private const val TAG = "FetchWebauthnRelatedOrigins"
        private const val MAX_REGISTRABLE_LABELS = 5
        private val CACHE_TTL_MS = TimeUnit.MINUTES.toMillis(CACHE_TTL_MINUTES)
        private const val CACHE_TTL_MINUTES = 5L
    }
}
