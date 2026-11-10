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

package proton.android.pass.signingcertificates

import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.SigningInfo
import android.os.Build
import proton.android.pass.log.api.PassLogger
import java.security.MessageDigest

object SigningCertificateFingerprints {

    private const val TAG = "SigningCertificateFingerprints"

    fun of(context: Context, packageName: String): Set<String> = runCatching {
        val certificateBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            context.packageManager
                .getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo
                ?.let(::certificateBytesOf)
                .orEmpty()
        } else {
            @Suppress("DEPRECATION")
            context.packageManager
                .getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
                .signatures
                ?.map { it.toByteArray() }
                .orEmpty()
        }

        fingerprintsOf(certificateBytes).also { fingerprints ->
            if (fingerprints.isEmpty()) {
                PassLogger.w(TAG, "No signing certificates found for the package")
            }
        }
    }.onFailure { error ->
        PassLogger.w(TAG, "Failed to read signing certificates: ${error::class.java.simpleName}")
    }.getOrDefault(emptySet())

    fun of(signingInfo: SigningInfo): Set<String> = fingerprintsOf(certificateBytesOf(signingInfo))

    fun fingerprintsOf(certificateBytes: List<ByteArray>): Set<String> {
        val messageDigest = MessageDigest.getInstance("SHA-256")
        return certificateBytes.map { certificate ->
            messageDigest.reset()
            messageDigest.digest(certificate).joinToString(":") { byte -> "%02X".format(byte) }
        }.toSet()
    }

    fun hasSingleSigner(signingInfo: SigningInfo): Boolean =
        hasSingleSigner(signingInfo.apkContentsSigners.map { it.toByteArray() }, signingInfo.hasMultipleSigners())

    fun hasSingleSigner(signingCertificateBytes: List<ByteArray>, hasMultipleSigners: Boolean): Boolean =
        !hasMultipleSigners && signingCertificateBytes.size == 1

    fun singleSignerSha256(signingInfo: SigningInfo): ByteArray? =
        singleSignerSha256(signingInfo.apkContentsSigners.map { it.toByteArray() }, signingInfo.hasMultipleSigners())

    fun singleSignerSha256(signingCertificateBytes: List<ByteArray>, hasMultipleSigners: Boolean): ByteArray? =
        signingCertificateBytes
            .takeIf { hasSingleSigner(it, hasMultipleSigners) }
            ?.single()
            ?.let { MessageDigest.getInstance("SHA-256").digest(it) }

    private fun certificateBytesOf(signingInfo: SigningInfo): List<ByteArray> = if (signingInfo.hasMultipleSigners()) {
        signingInfo.apkContentsSigners.map { it.toByteArray() }
    } else {
        (signingInfo.signingCertificateHistory ?: signingInfo.apkContentsSigners)
            .map { it.toByteArray() }
    }
}
