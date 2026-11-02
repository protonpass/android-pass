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

package proton.android.pass.features.credentials.shared.passkeys.search

import kotlinx.coroutines.test.runTest
import proton.android.pass.browserallowlist.api.PrivilegedBrowserAllowlistProvider
import proton.android.pass.common.api.None
import proton.android.pass.common.api.Some
import proton.android.pass.data.api.url.HostInfo
import proton.android.pass.data.api.usecases.DigitalAssetLinksResult
import proton.android.pass.data.api.usecases.VerifyDigitalAssetLinksForCredentialSharing
import proton.android.pass.data.fakes.url.FakeHostParser
import proton.android.pass.passkeys.api.RelatedOriginsResult
import proton.android.pass.passkeys.fakes.FakeFetchWebauthnRelatedOrigins
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PasskeyOriginVerifierTest {

    // --- Helper fakes ---

    private fun fakeDigitalAssetLinksVerifier(): VerifyDigitalAssetLinksForCredentialSharing {
        return object : VerifyDigitalAssetLinksForCredentialSharing {
            override suspend fun verify(
                website: String,
                packageName: String,
                certificateFingerprints: Set<String>
            ): DigitalAssetLinksResult = DigitalAssetLinksResult.Verified
        }
    }

    private fun fakeAllowlistProvider(): PrivilegedBrowserAllowlistProvider {
        return object : PrivilegedBrowserAllowlistProvider {
            override val json: String
                get() = """
                    {
                      "apps": [
                        {
                          "type": "android",
                          "info": {
                            "package_name": "com.android.chrome",
                            "signatures": [
                              {
                                "cert_fingerprint_sha256": "AA:BB:CC:DD"
                              }
                            ]
                          }
                        }
                      ]
                    }
                """.trimIndent()
        }
    }

    private fun fakeHostParser(result: Result<HostInfo>): FakeHostParser = FakeHostParser().apply { setResult(result) }

    // --- extractHost ---

    @Test
    fun `extractHost returns host from https origin`() {
        assertEquals("example.com", PasskeyOriginVerifier.extractHost("https://example.com"))
    }

    @Test
    fun `extractHost returns host from origin with port`() {
        assertEquals("example.com", PasskeyOriginVerifier.extractHost("https://example.com:443"))
    }

    @Test
    fun `extractHost returns host from origin with path`() {
        assertEquals("example.com", PasskeyOriginVerifier.extractHost("https://example.com/path"))
    }

    @Test
    fun `extractHost returns null for invalid URI`() {
        assertNull(PasskeyOriginVerifier.extractHost("not a uri"))
    }

    @Test
    fun `extractHost returns null for empty string`() {
        assertNull(PasskeyOriginVerifier.extractHost(""))
    }

    // --- isDomainMatch ---

    @Test
    fun `isDomainMatch returns true for exact match`() {
        assertTrue(PasskeyOriginVerifier.isDomainMatch("example.com", "example.com"))
    }

    @Test
    fun `isDomainMatch returns true for exact match case insensitive`() {
        assertTrue(PasskeyOriginVerifier.isDomainMatch("Example.COM", "example.com"))
    }

    @Test
    fun `isDomainMatch returns true for subdomain of rpId`() {
        assertTrue(PasskeyOriginVerifier.isDomainMatch("www.example.com", "example.com"))
    }

    @Test
    fun `isDomainMatch returns true for deep subdomain of rpId`() {
        assertTrue(PasskeyOriginVerifier.isDomainMatch("auth.login.example.com", "example.com"))
    }

    @Test
    fun `isDomainMatch returns false for different domain`() {
        assertFalse(PasskeyOriginVerifier.isDomainMatch("evil.com", "example.com"))
    }

    @Test
    fun `isDomainMatch returns false for suffix attack`() {
        assertFalse(PasskeyOriginVerifier.isDomainMatch("notexample.com", "example.com"))
    }

    @Test
    fun `isDomainMatch returns false for prefix attack`() {
        assertFalse(PasskeyOriginVerifier.isDomainMatch("example.com.evil.com", "example.com"))
    }

    @Test
    fun `isDomainMatch returns false when rpId is subdomain of host`() {
        assertFalse(PasskeyOriginVerifier.isDomainMatch("example.com", "www.example.com"))
    }

    // --- verifyOrigin method tests ---

    @Test
    fun `verifyOrigin returns null when callingAppInfo is null`() = runTest {
        val hostInfo = HostInfo.Host(protocol = "https", subdomain = None, domain = "example", tld = Some("com"))
        val verifier = PasskeyOriginVerifier(
            verifyDigitalAssetLinksForCredentialSharing = fakeDigitalAssetLinksVerifier(),
            privilegedBrowserAllowlistProvider = fakeAllowlistProvider(),
            fetchWebauthnRelatedOrigins = FakeFetchWebauthnRelatedOrigins(),
            hostParser = fakeHostParser(Result.success(hostInfo))
        )
        val result = verifier.verifyOrigin(
            callingAppInfo = null,
            requestedRpId = "example.com",
            dalPolicy = NativeAppDalPolicy.DeferUnreachableToActivity
        )
        assertNull(result)
    }

    // --- isDalAuthorized ---

    @Test
    fun `isDalAuthorized accepts verified DAL under both policies`() {
        NativeAppDalPolicy.entries.forEach { policy ->
            assertTrue(PasskeyOriginVerifier.isDalAuthorized(DigitalAssetLinksResult.Verified, policy))
        }
    }

    @Test
    fun `isDalAuthorized rejects not verified DAL under both policies`() {
        NativeAppDalPolicy.entries.forEach { policy ->
            assertFalse(PasskeyOriginVerifier.isDalAuthorized(DigitalAssetLinksResult.NotVerified, policy))
        }
    }

    @Test
    fun `isDalAuthorized rejects unreachable DAL under strict policy`() {
        assertFalse(
            PasskeyOriginVerifier.isDalAuthorized(DigitalAssetLinksResult.Unreachable, NativeAppDalPolicy.Strict)
        )
    }

    @Test
    fun `isDalAuthorized defers unreachable DAL under deferring policy`() {
        assertTrue(
            PasskeyOriginVerifier.isDalAuthorized(
                DigitalAssetLinksResult.Unreachable,
                NativeAppDalPolicy.DeferUnreachableToActivity
            )
        )
    }

    // ------------------------------------------------------------------
    // isValidRpId
    // ------------------------------------------------------------------

    @Test
    fun `isValidRpId accepts simple hostname`() {
        assertTrue(PasskeyOriginVerifier.isValidRpId("example.com"))
    }

    @Test
    fun `isValidRpId accepts subdomain`() {
        assertTrue(PasskeyOriginVerifier.isValidRpId("sub.example.com"))
    }

    @Test
    fun `isValidRpId accepts hostname with hyphen`() {
        assertTrue(PasskeyOriginVerifier.isValidRpId("my-app.example.com"))
    }

    @Test
    fun `isValidRpId rejects empty string`() {
        assertFalse(PasskeyOriginVerifier.isValidRpId(""))
    }

    @Test
    fun `isValidRpId rejects userinfo injection`() {
        assertFalse(PasskeyOriginVerifier.isValidRpId("attacker.com@victim.com"))
    }

    @Test
    fun `isValidRpId rejects rpId with path`() {
        assertFalse(PasskeyOriginVerifier.isValidRpId("example.com/path"))
    }

    @Test
    fun `isValidRpId rejects rpId with port`() {
        assertFalse(PasskeyOriginVerifier.isValidRpId("example.com:8080"))
    }

    @Test
    fun `isValidRpId rejects rpId with scheme`() {
        assertFalse(PasskeyOriginVerifier.isValidRpId("https://example.com"))
    }

    @Test
    fun `isValidRpId rejects rpId with query`() {
        assertFalse(PasskeyOriginVerifier.isValidRpId("example.com?foo=bar"))
    }

    @Test
    fun `isValidRpId rejects rpId with fragment`() {
        assertFalse(PasskeyOriginVerifier.isValidRpId("example.com#section"))
    }

    @Test
    fun `isRegistrableDomain accepts a host with subdomain and tld`() {
        val hostInfo = HostInfo.Host(protocol = "https", subdomain = None, domain = "example", tld = Some("com"))
        assertTrue(PasskeyOriginVerifier.isRegistrableDomain(fakeHostParser(Result.success(hostInfo)), "example.com"))
    }

    @Test
    fun `isRegistrableDomain rejects a bare public suffix`() {
        val parser = fakeHostParser(Result.failure(IllegalArgumentException("host is a TLD")))
        assertFalse(PasskeyOriginVerifier.isRegistrableDomain(parser, "co.uk"))
    }

    @Test
    fun `isRegistrableDomain rejects a single-label host with no tld`() {
        val hostInfo = HostInfo.Host(protocol = "https", subdomain = None, domain = "localhost", tld = None)
        assertFalse(PasskeyOriginVerifier.isRegistrableDomain(fakeHostParser(Result.success(hostInfo)), "localhost"))
    }

    @Test
    fun `isRegistrableDomain rejects an IP address`() {
        val parser = fakeHostParser(Result.success(HostInfo.Ip("1.2.3.4")))
        assertFalse(PasskeyOriginVerifier.isRegistrableDomain(parser, "1.2.3.4"))
    }

    @Test
    fun `isRegistrableDomain rejects an unparseable host`() {
        val parser = fakeHostParser(Result.success(HostInfo.Unparseable(protocol = "https", rawHost = "%")))
        assertFalse(PasskeyOriginVerifier.isRegistrableDomain(parser, "%"))
    }

    // --- isSameOrigin (normalized comparison for related-origins manifests) ---

    @Test
    fun `isSameOrigin accepts identical https origins`() {
        assertTrue(PasskeyOriginVerifier.isSameOrigin("https://m.example.com", "https://m.example.com"))
    }

    @Test
    fun `isSameOrigin ignores trailing slash`() {
        assertTrue(PasskeyOriginVerifier.isSameOrigin("https://m.example.com/", "https://m.example.com"))
    }

    @Test
    fun `isSameOrigin ignores host case`() {
        assertTrue(PasskeyOriginVerifier.isSameOrigin("https://M.Example.Com", "https://m.example.com"))
    }

    @Test
    fun `isSameOrigin treats default https port as 443`() {
        assertTrue(PasskeyOriginVerifier.isSameOrigin("https://m.example.com:443", "https://m.example.com"))
    }

    @Test
    fun `isSameOrigin rejects different hosts`() {
        assertFalse(PasskeyOriginVerifier.isSameOrigin("https://evil.example.com", "https://m.example.com"))
    }

    @Test
    fun `isSameOrigin rejects different schemes`() {
        assertFalse(PasskeyOriginVerifier.isSameOrigin("http://m.example.com", "https://m.example.com"))
    }

    @Test
    fun `isSameOrigin rejects different ports`() {
        assertFalse(PasskeyOriginVerifier.isSameOrigin("https://m.example.com:8443", "https://m.example.com"))
    }

    @Test
    fun `isSameOrigin rejects explicit port 0 against omitted port`() {
        assertFalse(PasskeyOriginVerifier.isSameOrigin("https://m.example.com:0", "https://m.example.com"))
    }

    @Test
    fun `isSameOrigin rejects omitted port against explicit port 0`() {
        assertFalse(PasskeyOriginVerifier.isSameOrigin("https://m.example.com", "https://m.example.com:0"))
    }

    @Test
    fun `isSameOrigin rejects explicit port 0 against port 443`() {
        assertFalse(PasskeyOriginVerifier.isSameOrigin("https://m.example.com:0", "https://m.example.com:443"))
    }

    @Test
    fun `isSameOrigin rejects port 443 against explicit port 0`() {
        assertFalse(PasskeyOriginVerifier.isSameOrigin("https://m.example.com:443", "https://m.example.com:0"))
    }

    @Test
    fun `isSameOrigin rejects invalid first origin`() {
        assertFalse(PasskeyOriginVerifier.isSameOrigin("not a uri", "https://m.example.com"))
    }

    @Test
    fun `isSameOrigin rejects two hostless inputs`() {
        assertFalse(PasskeyOriginVerifier.isSameOrigin("foo", "bar"))
    }

    @Test
    fun `isSameOrigin rejects hostless second origin`() {
        assertFalse(PasskeyOriginVerifier.isSameOrigin("https://m.example.com", "https:///malformed"))
    }

    // --- isRelatedOrigin / related-origins acceptance ---

    @Test
    fun `isRelatedOrigin accepts sibling origin listed in the manifest`() = runTest {
        val relatedOrigins = FakeFetchWebauthnRelatedOrigins().apply {
            setResult(RelatedOriginsResult.Available(listOf("https://m.example.com")))
        }
        val verifier = PasskeyOriginVerifier(
            verifyDigitalAssetLinksForCredentialSharing = fakeDigitalAssetLinksVerifier(),
            privilegedBrowserAllowlistProvider = fakeAllowlistProvider(),
            fetchWebauthnRelatedOrigins = relatedOrigins,
            hostParser = fakeHostParser(validHostInfo())
        )

        assertTrue(verifier.isRelatedOrigin("https://m.example.com", "www.example.com", RP_TOKEN, CALLER_TOKEN))

        assertEquals(listOf("www.example.com"), relatedOrigins.observeInvocations())
    }

    @Test
    fun `isRelatedOrigin rejects sibling origin when the manifest is unavailable`() = runTest {
        val verifier = PasskeyOriginVerifier(
            verifyDigitalAssetLinksForCredentialSharing = fakeDigitalAssetLinksVerifier(),
            privilegedBrowserAllowlistProvider = fakeAllowlistProvider(),
            fetchWebauthnRelatedOrigins = FakeFetchWebauthnRelatedOrigins().apply {
                setResult(RelatedOriginsResult.Unavailable)
            },
            hostParser = fakeHostParser(validHostInfo())
        )

        assertFalse(verifier.isRelatedOrigin("https://m.example.com", "www.example.com", RP_TOKEN, CALLER_TOKEN))
    }

    @Test
    fun `isRelatedOrigin rejects sibling origin absent from the manifest`() = runTest {
        val verifier = PasskeyOriginVerifier(
            verifyDigitalAssetLinksForCredentialSharing = fakeDigitalAssetLinksVerifier(),
            privilegedBrowserAllowlistProvider = fakeAllowlistProvider(),
            fetchWebauthnRelatedOrigins = FakeFetchWebauthnRelatedOrigins().apply {
                setResult(RelatedOriginsResult.Available(listOf("https://other.example.com")))
            },
            hostParser = fakeHostParser(validHostInfo())
        )

        assertFalse(verifier.isRelatedOrigin("https://m.example.com", "www.example.com", RP_TOKEN, CALLER_TOKEN))
    }

    @Test
    fun `isRelatedOrigin rejects invalid browser origin without fetching the manifest`() = runTest {
        val relatedOrigins = FakeFetchWebauthnRelatedOrigins()
        val verifier = PasskeyOriginVerifier(
            verifyDigitalAssetLinksForCredentialSharing = fakeDigitalAssetLinksVerifier(),
            privilegedBrowserAllowlistProvider = fakeAllowlistProvider(),
            fetchWebauthnRelatedOrigins = relatedOrigins,
            hostParser = fakeHostParser(validHostInfo())
        )

        assertFalse(verifier.isRelatedOrigin("https:///malformed", "www.example.com", RP_TOKEN, CALLER_TOKEN))
        assertTrue(relatedOrigins.observeInvocations().isEmpty())
    }

    @Test
    fun `isRelatedOrigin accepts origin listed with normalized trailing slash`() = runTest {
        val verifier = PasskeyOriginVerifier(
            verifyDigitalAssetLinksForCredentialSharing = fakeDigitalAssetLinksVerifier(),
            privilegedBrowserAllowlistProvider = fakeAllowlistProvider(),
            fetchWebauthnRelatedOrigins = FakeFetchWebauthnRelatedOrigins().apply {
                setResult(RelatedOriginsResult.Available(listOf("https://m.example.com/")))
            },
            hostParser = fakeHostParser(validHostInfo())
        )

        assertTrue(verifier.isRelatedOrigin("https://m.example.com", "www.example.com", RP_TOKEN, CALLER_TOKEN))
    }

    @Test
    fun `verifyBrowserOrigin accepts subdomain without consulting manifest`() = runTest {
        val relatedOrigins = FakeFetchWebauthnRelatedOrigins()
        val verifier = PasskeyOriginVerifier(
            verifyDigitalAssetLinksForCredentialSharing = fakeDigitalAssetLinksVerifier(),
            privilegedBrowserAllowlistProvider = fakeAllowlistProvider(),
            fetchWebauthnRelatedOrigins = relatedOrigins,
            hostParser = fakeHostParser(validHostInfo())
        )

        val origin = verifier.acceptBrowserOrigin(
            browserOrigin = "https://login.example.com",
            requestedRpId = "example.com",
            rpToken = RP_TOKEN,
            callerToken = CALLER_TOKEN
        )

        assertEquals("https://login.example.com", origin)
        assertTrue(relatedOrigins.observeInvocations().isEmpty())
    }

    private fun validHostInfo(): Result<HostInfo> = Result.success(
        HostInfo.Host(protocol = "https", subdomain = None, domain = "example", tld = Some("com"))
    )

    private companion object {
        const val RP_TOKEN = "rp-token"
        const val CALLER_TOKEN = "caller-token"
    }
}
