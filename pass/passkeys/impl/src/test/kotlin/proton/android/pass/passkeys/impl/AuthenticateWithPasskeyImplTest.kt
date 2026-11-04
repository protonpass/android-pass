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
import org.junit.Before
import org.junit.Test
import kotlinx.datetime.Instant
import proton.android.pass.domain.ByteArrayWrapper
import proton.android.pass.domain.Passkey
import proton.android.pass.domain.PasskeyId
import proton.android.pass.passkeys.api.PasskeyOrigin

internal class AuthenticateWithPasskeyImplTest {

    private lateinit var passkeyManager: FakePasskeyManager
    private lateinit var instance: AuthenticateWithPasskeyImpl

    private val passkey = Passkey(
        id = PasskeyId("passkey-id"),
        domain = "example.com",
        rpId = "example.com",
        rpName = "Example",
        userName = "user",
        userDisplayName = "User",
        userId = ByteArrayWrapper(byteArrayOf(2)),
        note = "",
        createTime = Instant.fromEpochSeconds(0),
        contents = ByteArrayWrapper(PASSKEY_CONTENTS),
        userHandle = null,
        credentialId = ByteArrayWrapper(byteArrayOf(3)),
        creationData = null
    )

    @Before
    internal fun setup() {
        passkeyManager = FakePasskeyManager()
        instance = AuthenticateWithPasskeyImpl(passkeyManager)
    }

    @Test
    internal fun `web origin resolves the challenge with its url and client data hash`() {
        val clientDataHash = byteArrayOf(9, 9)

        val result = instance(
            origin = PasskeyOrigin.Web("https://example.com"),
            passkey = passkey,
            requestJson = REQUEST,
            clientDataHash = clientDataHash
        )

        assertThat(passkeyManager.resolveChallengeForAndroidAppRequests).isEmpty()
        val request = passkeyManager.resolveChallengeForAndroidRequests.single()
        assertThat(request.origin).isEqualTo("https://example.com")
        assertThat(request.clientDataHash).isEqualTo(clientDataHash)
        assertThat(request.passkey).isEqualTo(PASSKEY_CONTENTS)
        assertThat(result.response).isEqualTo(FakePasskeyManager.WEB_RESPONSE)
    }

    @Test
    internal fun `android app origin resolves the challenge for the calling app`() {
        val fingerprint = ByteArray(32) { it.toByte() }
        val origin = PasskeyOrigin.AndroidApp(
            packageName = "com.example.app",
            signingCertificateSha256 = ByteArrayWrapper(fingerprint),
            rpId = "example.com"
        )

        val result = instance(
            origin = origin,
            passkey = passkey,
            requestJson = REQUEST,
            clientDataHash = byteArrayOf(9, 9)
        )

        assertThat(passkeyManager.resolveChallengeForAndroidRequests).isEmpty()
        val request = passkeyManager.resolveChallengeForAndroidAppRequests.single()
        assertThat(request.app.packageName).isEqualTo("com.example.app")
        assertThat(request.app.sha256CertFingerprint).isEqualTo(fingerprint)
        assertThat(request.app.rpId).isEqualTo("example.com")
        assertThat(request.passkey).isEqualTo(PASSKEY_CONTENTS)
        assertThat(result.response).isEqualTo(FakePasskeyManager.ANDROID_APP_RESPONSE)
    }

    private companion object {
        private const val REQUEST = """{"challenge":"abc"}"""
        private val PASSKEY_CONTENTS = byteArrayOf(7, 7, 7)
    }
}
