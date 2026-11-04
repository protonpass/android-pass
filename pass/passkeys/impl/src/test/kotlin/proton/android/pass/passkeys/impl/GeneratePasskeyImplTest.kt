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
import proton.android.pass.domain.ByteArrayWrapper
import proton.android.pass.domain.PasskeyCreationData
import proton.android.pass.passkeys.api.PasskeyOrigin
import proton.android.pass.test.FixedClock

internal class GeneratePasskeyImplTest {

    private lateinit var passkeyManager: FakePasskeyManager
    private lateinit var instance: GeneratePasskeyImpl

    @Before
    internal fun setup() {
        passkeyManager = FakePasskeyManager()
        instance = GeneratePasskeyImpl(
            passkeyManager = passkeyManager,
            getPasskeyCreationData = object : GetPasskeyCreationData {
                override fun invoke() = PasskeyCreationData(
                    osName = "Android",
                    osVersion = "16",
                    deviceName = "Device",
                    appVersion = "1.0.0"
                )
            },
            clock = FixedClock()
        )
    }

    @Test
    internal fun `web origin generates the passkey for its url`() {
        val result = instance(origin = PasskeyOrigin.Web("https://example.com"), request = REQUEST)

        assertThat(passkeyManager.generatePasskeyUrls).containsExactly("https://example.com")
        assertThat(passkeyManager.generatePasskeyForAndroidAppOrigins).isEmpty()
        assertThat(result.response).isEqualTo(FakePasskeyManager.WEB_RESPONSE)
    }

    @Test
    internal fun `android app origin generates the passkey for the calling app`() {
        val fingerprint = ByteArray(32) { it.toByte() }
        val origin = PasskeyOrigin.AndroidApp(
            packageName = "com.example.app",
            signingCertificateSha256 = ByteArrayWrapper(fingerprint),
            rpId = "example.com"
        )

        val result = instance(origin = origin, request = REQUEST)

        assertThat(passkeyManager.generatePasskeyUrls).isEmpty()
        val app = passkeyManager.generatePasskeyForAndroidAppOrigins.single()
        assertThat(app.packageName).isEqualTo("com.example.app")
        assertThat(app.sha256CertFingerprint).isEqualTo(fingerprint)
        assertThat(app.rpId).isEqualTo("example.com")
        assertThat(result.response).isEqualTo(FakePasskeyManager.ANDROID_APP_RESPONSE)
    }

    private companion object {
        private const val REQUEST = """{"challenge":"abc"}"""
    }
}
