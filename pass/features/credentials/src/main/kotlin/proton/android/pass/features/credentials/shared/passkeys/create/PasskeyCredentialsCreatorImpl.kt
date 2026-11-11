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

package proton.android.pass.features.credentials.shared.passkeys.create

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.credentials.provider.CreateEntry
import proton.android.pass.data.api.usecases.GetPrimaryAccount
import proton.android.pass.features.credentials.passkeys.creation.ui.PasskeyCredentialCreationActivity
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyCredentialsTelemetryEvent
import proton.android.pass.log.api.PassLogger
import proton.android.pass.telemetry.api.TelemetryManager
import javax.inject.Inject

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
internal class PasskeyCredentialsCreatorImpl @Inject constructor(
    private val getPrimaryAccount: GetPrimaryAccount,
    private val telemetryManager: TelemetryManager
) : PasskeyCredentialsCreator {

    override suspend fun create(context: Context): List<CreateEntry> = getPrimaryAccount()
        .also { account ->
            if (account == null) {
                PassLogger.w(TAG, "No primary account available, no passkey create entry will be offered")
            }
        }
        ?.let { account ->
            CreateEntry(
                accountName = account.username.orEmpty(),
                pendingIntent = createPendingIntent(context)
            )
        }
        ?.let(::listOf)
        ?.also {
            PassLogger.i(TAG, "Passkey create entry built for primary account")
            telemetryManager.sendEvent(PasskeyCredentialsTelemetryEvent.CreatePromptDisplay)
        }
        ?: emptyList()

    private fun createPendingIntent(context: Context): PendingIntent = Intent(
        context,
        PasskeyCredentialCreationActivity::class.java
    ).apply {
        setPackage(context.packageName)
    }.let { intent ->
        PendingIntent.getActivity(
            context,
            PENDING_INTENT_REQUEST_CODE,
            intent,
            PENDING_INTENT_FLAGS
        )
    }

    private companion object {

        private const val TAG = "PasskeyCredentialsCreatorImpl"

        private const val PENDING_INTENT_REQUEST_CODE = 1

        private const val PENDING_INTENT_FLAGS = PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    }

}
