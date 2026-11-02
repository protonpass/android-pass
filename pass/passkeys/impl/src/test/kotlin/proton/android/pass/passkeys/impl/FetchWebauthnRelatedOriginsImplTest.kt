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

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import org.junit.Test
import proton.android.pass.common.api.some
import proton.android.pass.common.api.toOption
import proton.android.pass.data.api.url.HostInfo
import proton.android.pass.data.api.url.HostParser
import proton.android.pass.commonrust.MobileFetchException
import proton.android.pass.commonrust.MobileWebauthnClientFetcher
import proton.android.pass.commonrust.MobileWebauthnDomainsResponse
import proton.android.pass.passkeys.api.RelatedOriginsResult

class FetchWebauthnRelatedOriginsImplTest {

    private class StubFetcher(private val response: MobileWebauthnDomainsResponse) : MobileWebauthnClientFetcher {
        var fetchCount: Int = 0
        var requestedUrl: String? = null
        override suspend fun fetch(url: String): MobileWebauthnDomainsResponse {
            fetchCount += 1
            requestedUrl = url
            return response
        }
    }

    private class ThrowingFetcher : MobileWebauthnClientFetcher {
        override suspend fun fetch(url: String): MobileWebauthnDomainsResponse =
            throw MobileFetchException.CannotFetch("offline")
    }

    // Treats "co.uk" as a two-label public suffix and every other host as a one-label one.
    private class FakeSuffixHostParser : HostParser {
        override fun parse(url: String): Result<HostInfo> {
            val host = runCatching { java.net.URI(url).host }.getOrNull()
                ?: return Result.failure(IllegalArgumentException("no host"))
            if (host.all { it.isDigit() || it == '.' }) return Result.success(HostInfo.Ip(host))
            val parts = host.split('.')
            val suffixSize = if (host.endsWith(".co.uk")) 2 else 1
            if (parts.size <= suffixSize) return Result.failure(IllegalArgumentException("host is a TLD"))
            val domainIndex = parts.size - suffixSize - 1
            return Result.success(
                HostInfo.Host(
                    protocol = "https",
                    subdomain = parts.take(domainIndex).joinToString(".").takeIf { it.isNotEmpty() }.toOption(),
                    domain = parts[domainIndex],
                    tld = parts.drop(domainIndex + 1).joinToString(".").some()
                )
            )
        }
    }

    private fun fixedClock(epochMs: Long) = object : kotlinx.datetime.Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(epochMs)
    }

    private suspend fun fetchOrigins(origins: List<String>): RelatedOriginsResult {
        val finalUrl = "https://www.example.com/.well-known/webauthn"
        val fetcher = StubFetcher(MobileWebauthnDomainsResponse(origins, finalUrl))
        return FetchWebauthnRelatedOriginsImpl(fetcher, fixedClock(0L), FakeSuffixHostParser())("www.example.com")
    }

    @Test
    fun `keeps origins of the first five distinct registrable labels and drops the rest`() = runTest {
        val result = fetchOrigins(
            listOf(
                "https://a.com",
                "https://b.com",
                "https://c.com",
                "https://d.com",
                "https://e.com",
                "https://f.com"
            )
        )

        assertThat(result).isEqualTo(
            RelatedOriginsResult.Available(
                listOf("https://a.com", "https://b.com", "https://c.com", "https://d.com", "https://e.com")
            )
        )
    }

    @Test
    fun `origins sharing a registrable label count once, also past the cap`() = runTest {
        val result = fetchOrigins(
            listOf(
                "https://a.com",
                "https://m.a.com",
                "https://a.co.uk",
                "https://B.com",
                "https://c.com",
                "https://d.com",
                "https://e.com",
                "https://f.com",
                "https://app.f.com",
                "https://b.org"
            )
        )

        assertThat(result).isEqualTo(
            RelatedOriginsResult.Available(
                listOf(
                    "https://a.com",
                    "https://m.a.com",
                    "https://a.co.uk",
                    "https://B.com",
                    "https://c.com",
                    "https://d.com",
                    "https://e.com",
                    "https://b.org"
                )
            )
        )
    }

    @Test
    fun `ignores origins without a registrable domain and does not count them`() = runTest {
        val result = fetchOrigins(
            listOf("https://10.0.0.1", "not an origin", "https://com", "https://a.com")
        )

        assertThat(result).isEqualTo(RelatedOriginsResult.Available(listOf("https://a.com")))
    }

    @Test
    fun `returns origins when final url stays on the rpId host`() = runTest {
        val fetcher = StubFetcher(
            MobileWebauthnDomainsResponse(
                listOf("https://m.example.com"),
                "https://www.example.com/.well-known/webauthn"
            )
        )
        val useCase = FetchWebauthnRelatedOriginsImpl(fetcher, fixedClock(0L), FakeSuffixHostParser())

        val result = useCase("www.example.com")

        assertThat(result).isEqualTo(RelatedOriginsResult.Available(listOf("https://m.example.com")))
        assertThat(fetcher.requestedUrl).isEqualTo("https://www.example.com/.well-known/webauthn")
    }

    @Test
    fun `rejects manifest when the fetch redirected to another host`() = runTest {
        val fetcher = StubFetcher(
            MobileWebauthnDomainsResponse(
                listOf("https://attacker.example"),
                "https://cdn-misconfig.example/net/.well-known/webauthn"
            )
        )
        val useCase = FetchWebauthnRelatedOriginsImpl(fetcher, fixedClock(0L), FakeSuffixHostParser())

        val result = useCase("www.example.com")

        assertThat(result).isEqualTo(RelatedOriginsResult.Unavailable)
    }

    @Test
    fun `rejects manifest when the final url is missing`() = runTest {
        val fetcher = StubFetcher(MobileWebauthnDomainsResponse(listOf("https://m.example.com"), null))
        val useCase = FetchWebauthnRelatedOriginsImpl(fetcher, fixedClock(0L), FakeSuffixHostParser())

        val result = useCase("www.example.com")

        assertThat(result).isEqualTo(RelatedOriginsResult.Unavailable)
    }

    @Test
    fun `rejects when the fetch fails`() = runTest {
        val useCase = FetchWebauthnRelatedOriginsImpl(ThrowingFetcher(), fixedClock(0L), FakeSuffixHostParser())

        val result = useCase("www.example.com")

        assertThat(result).isEqualTo(RelatedOriginsResult.Unavailable)
    }

    @Test
    fun `serves a second call from cache without refetching`() = runTest {
        val fetcher = StubFetcher(
            MobileWebauthnDomainsResponse(
                listOf("https://m.example.com"),
                "https://www.example.com/.well-known/webauthn"
            )
        )
        val useCase = FetchWebauthnRelatedOriginsImpl(fetcher, fixedClock(0L), FakeSuffixHostParser())

        val first = useCase("www.example.com")
        val second = useCase("www.example.com")

        assertThat(second).isEqualTo(first)
        assertThat(fetcher.fetchCount).isEqualTo(1)
    }

    @Test
    fun `refetches once the cache ttl expires`() = runTest {
        val fetcher = StubFetcher(
            MobileWebauthnDomainsResponse(
                listOf("https://m.example.com"),
                "https://www.example.com/.well-known/webauthn"
            )
        )
        var nowMs = 0L
        val clock = object : kotlinx.datetime.Clock {
            override fun now(): Instant = Instant.fromEpochMilliseconds(nowMs)
        }
        val useCase = FetchWebauthnRelatedOriginsImpl(fetcher, clock, FakeSuffixHostParser())

        useCase("www.example.com")
        nowMs = 6L * 60_000L
        val result = useCase("www.example.com")

        assertThat(result).isEqualTo(RelatedOriginsResult.Available(listOf("https://m.example.com")))
        assertThat(fetcher.fetchCount).isEqualTo(2)
    }
}
