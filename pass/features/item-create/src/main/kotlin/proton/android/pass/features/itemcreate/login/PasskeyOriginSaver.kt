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

package proton.android.pass.features.itemcreate.login

import proton.android.pass.domain.ByteArrayWrapper
import proton.android.pass.passkeys.api.PasskeyOrigin

internal object PasskeyOriginSaver {

    private const val APP_PACKAGE_NAME_SUFFIX = "AppPackageName"
    private const val APP_SIGNING_CERTIFICATE_SUFFIX = "AppSigningCertificateSha256"
    private const val APP_RP_ID_SUFFIX = "AppRpId"

    internal fun save(key: String, origin: PasskeyOrigin?): Map<String, Any?> = when (origin) {
        null -> emptyMap()
        is PasskeyOrigin.Web -> mapOf(key to origin.url)
        is PasskeyOrigin.AndroidApp -> mapOf(
            key + APP_PACKAGE_NAME_SUFFIX to origin.packageName,
            key + APP_SIGNING_CERTIFICATE_SUFFIX to origin.signingCertificateSha256.data,
            key + APP_RP_ID_SUFFIX to origin.rpId
        )
    }

    internal fun restore(key: String, values: Map<String, Any?>): PasskeyOrigin? {
        val packageName = values[key + APP_PACKAGE_NAME_SUFFIX] as? String
        val signingCertificateSha256 = values[key + APP_SIGNING_CERTIFICATE_SUFFIX] as? ByteArray
        val rpId = values[key + APP_RP_ID_SUFFIX] as? String
        val isAndroidApp = packageName != null || signingCertificateSha256 != null || rpId != null
        return when {
            !isAndroidApp -> (values[key] as? String)?.let(PasskeyOrigin::Web)
            packageName == null || signingCertificateSha256 == null || rpId == null -> null
            else -> PasskeyOrigin.AndroidApp(
                packageName = packageName,
                signingCertificateSha256 = ByteArrayWrapper(signingCertificateSha256),
                rpId = rpId
            )
        }
    }
}
