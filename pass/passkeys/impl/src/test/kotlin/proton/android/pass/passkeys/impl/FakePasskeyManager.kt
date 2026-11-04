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

import proton.android.pass.commonrust.AndroidAppOrigin
import proton.android.pass.commonrust.AuthenticateWithPasskeyAndroidAppRequest
import proton.android.pass.commonrust.AuthenticateWithPasskeyAndroidRequest
import proton.android.pass.commonrust.AuthenticateWithPasskeyIosRequest
import proton.android.pass.commonrust.AuthenticateWithPasskeyIosResponse
import proton.android.pass.commonrust.CreatePasskeyData
import proton.android.pass.commonrust.CreatePasskeyIosRequest
import proton.android.pass.commonrust.CreatePasskeyIosResponse
import proton.android.pass.commonrust.CreatePasskeyResponse
import proton.android.pass.commonrust.MobileWebauthnClientFetcher
import proton.android.pass.commonrust.PasskeyManagerInterface

internal class FakePasskeyManager : PasskeyManagerInterface {

    val generatePasskeyUrls = mutableListOf<String>()

    val generatePasskeyForAndroidAppOrigins = mutableListOf<AndroidAppOrigin>()

    val resolveChallengeForAndroidRequests = mutableListOf<AuthenticateWithPasskeyAndroidRequest>()

    val resolveChallengeForAndroidAppRequests = mutableListOf<AuthenticateWithPasskeyAndroidAppRequest>()

    override fun generatePasskey(url: String, request: String): CreatePasskeyResponse {
        generatePasskeyUrls.add(url)
        return createResponse(WEB_RESPONSE)
    }

    override fun generatePasskeyForAndroidApp(app: AndroidAppOrigin, request: String): CreatePasskeyResponse {
        generatePasskeyForAndroidAppOrigins.add(app)
        return createResponse(ANDROID_APP_RESPONSE)
    }

    override fun resolveChallengeForAndroid(request: AuthenticateWithPasskeyAndroidRequest): String {
        resolveChallengeForAndroidRequests.add(request)
        return WEB_RESPONSE
    }

    override fun resolveChallengeForAndroidApp(request: AuthenticateWithPasskeyAndroidAppRequest): String {
        resolveChallengeForAndroidAppRequests.add(request)
        return ANDROID_APP_RESPONSE
    }

    override fun generateIosPasskey(request: CreatePasskeyIosRequest): CreatePasskeyIosResponse =
        throw UnsupportedOperationException()

    override fun parseCreateRequest(request: String): CreatePasskeyData = throw UnsupportedOperationException()

    override fun registerWebauthnFetcher(fetcher: MobileWebauthnClientFetcher) = Unit

    override fun resolveChallengeForIos(
        request: AuthenticateWithPasskeyIosRequest
    ): AuthenticateWithPasskeyIosResponse = throw UnsupportedOperationException()

    private fun createResponse(response: String) = CreatePasskeyResponse(
        response = response,
        keyId = "key-id",
        passkey = byteArrayOf(1),
        domain = "example.com",
        rpId = "example.com",
        rpName = "Example",
        userName = "user",
        userDisplayName = "User",
        userId = byteArrayOf(2),
        credentialId = byteArrayOf(3),
        userHandle = null
    )

    companion object {
        const val WEB_RESPONSE = "web-response"
        const val ANDROID_APP_RESPONSE = "android-app-response"
    }
}
