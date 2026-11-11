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

package proton.android.pass.features.credentials.shared.services

import android.os.Build
import android.os.CancellationSignal
import android.os.OutcomeReceiver
import androidx.annotation.RequiresApi
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.ClearCredentialUnknownException
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.CreateCredentialUnknownException
import androidx.credentials.exceptions.CreateCredentialUnsupportedException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.provider.Action
import androidx.credentials.provider.BeginCreateCredentialRequest
import androidx.credentials.provider.BeginCreateCredentialResponse
import androidx.credentials.provider.BeginCreatePasswordCredentialRequest
import androidx.credentials.provider.BeginCreatePublicKeyCredentialRequest
import androidx.credentials.provider.BeginGetCredentialOption
import androidx.credentials.provider.BeginGetCredentialRequest
import androidx.credentials.provider.BeginGetCredentialResponse
import androidx.credentials.provider.BeginGetPasswordOption
import androidx.credentials.provider.BeginGetPublicKeyCredentialOption
import androidx.credentials.provider.CredentialEntry
import androidx.credentials.provider.CredentialProviderService
import androidx.credentials.provider.ProviderClearCredentialStateRequest
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import proton.android.pass.common.api.AppDispatchers
import proton.android.pass.features.credentials.shared.passkeys.create.PasskeyCredentialsCreator
import proton.android.pass.features.credentials.shared.passkeys.search.PasskeyCredentialsSearcher
import proton.android.pass.features.credentials.shared.passkeys.search.PasskeySearchResult
import proton.android.pass.features.credentials.shared.passkeys.search.toOptionResult
import proton.android.pass.features.credentials.shared.telemetry.CredentialOperation
import proton.android.pass.features.credentials.shared.telemetry.CredentialOutcome
import proton.android.pass.features.credentials.shared.telemetry.CredentialRequestMetrics
import proton.android.pass.features.credentials.shared.telemetry.CredentialRequestMetricsFactory
import proton.android.pass.features.credentials.shared.telemetry.CredentialStage
import proton.android.pass.features.credentials.shared.telemetry.CredentialTypes
import proton.android.pass.features.credentials.shared.passwords.create.PasswordCredentialsCreator
import proton.android.pass.features.credentials.shared.passwords.search.PasswordCredentialsSearcher
import proton.android.pass.log.api.PassLogger
import javax.inject.Inject

@[AndroidEntryPoint RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)]
class PassCredentialProviderService : CredentialProviderService() {

    @Inject
    internal lateinit var appDispatchers: AppDispatchers

    @Inject
    internal lateinit var passwordCredentialsCreator: PasswordCredentialsCreator

    @Inject
    internal lateinit var passkeyCredentialsCreator: PasskeyCredentialsCreator

    @Inject
    internal lateinit var passwordCredentialsSearcher: PasswordCredentialsSearcher

    @Inject
    internal lateinit var passkeyCredentialsSearcher: PasskeyCredentialsSearcher

    @Inject
    internal lateinit var credentialRequestMetricsFactory: CredentialRequestMetricsFactory

    override fun onBeginCreateCredentialRequest(
        request: BeginCreateCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginCreateCredentialResponse, CreateCredentialException>
    ) {
        PassLogger.i(TAG, "onBeginCreateCredentialRequest invoked")

        val handler = CoroutineExceptionHandler { _, exception ->
            PassLogger.w(TAG, "Error handling creating credential request")
            PassLogger.w(TAG, "Create request failed type=${exception::class.java.simpleName}")

            (exception as? CreateCredentialException ?: CreateCredentialUnknownException())
                .also(callback::onError)
        }

        val metrics = credentialRequestMetricsFactory.start(CredentialOperation.BeginCreate)
        metrics.recordRequest(
            types = createCredentialTypesOf(request),
            passkeyOptionCount = 0,
            packageName = request.callingAppInfo?.packageName,
            originPopulated = request.callingAppInfo?.isOriginPopulated()
        )

        val job = CoroutineScope(appDispatchers.io).launch(handler) {
            var outcome: CredentialOutcome? = null
            try {
                val createEntries = when (request) {
                    is BeginCreatePasswordCredentialRequest -> {
                        passwordCredentialsCreator.create(applicationContext)
                    }

                    is BeginCreatePublicKeyCredentialRequest -> {
                        passkeyCredentialsCreator.create(applicationContext)
                    }

                    else -> {
                        outcome = CredentialOutcome.Unsupported
                        throw CreateCredentialUnsupportedException()
                    }
                }

                PassLogger.i(TAG, "Returning ${createEntries.size} create entries")
                metrics.reachedStage(CredentialStage.Response)
                metrics.finish(
                    if (createEntries.isEmpty()) CredentialOutcome.Empty else CredentialOutcome.CreateOptionsReturned
                )

                createEntries
                    .let(::BeginCreateCredentialResponse)
                    .also(callback::onResult)
            } finally {
                metrics.finish(outcome ?: interruptedOutcome())
            }
        }

        cancellationSignal.setOnCancelListener {
            PassLogger.w(TAG, "CancellationSignal received on create credential request")

            job.cancel()
        }
    }

    private fun recordGetRequest(metrics: CredentialRequestMetrics, request: BeginGetCredentialRequest) {
        val options = request.beginGetCredentialOptions
        metrics.recordRequest(
            types = getCredentialTypesOf(options),
            passkeyOptionCount = options.count { it is BeginGetPublicKeyCredentialOption },
            packageName = request.callingAppInfo?.packageName,
            originPopulated = request.callingAppInfo?.isOriginPopulated()
        )
    }

    private fun getOutcomeOf(credentialEntries: List<CredentialEntry>, actions: List<Action>): CredentialOutcome =
        when {
            credentialEntries.isNotEmpty() -> CredentialOutcome.EntriesReturned
            actions.isNotEmpty() -> CredentialOutcome.ActionsOnly
            else -> CredentialOutcome.Empty
        }

    override fun onBeginGetCredentialRequest(
        request: BeginGetCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginGetCredentialResponse, GetCredentialException>
    ) {
        PassLogger.i(TAG, "onBeginGetCredentialRequest invoked")

        val handler = CoroutineExceptionHandler { _, exception ->
            PassLogger.w(TAG, "Error handling getting credential request")
            PassLogger.w(TAG, exception)

            (exception as? GetCredentialException ?: GetCredentialUnknownException())
                .also(callback::onError)
        }

        val options = request.beginGetCredentialOptions
        val metrics = credentialRequestMetricsFactory.start(CredentialOperation.BeginGet)
        recordGetRequest(metrics, request)

        val job = CoroutineScope(appDispatchers.io).launch(handler) {
            var outcome: CredentialOutcome? = null
            try {
                val credentialEntries = mutableListOf<CredentialEntry>()
                val actions = mutableListOf<Action>()

                for (option in options) {
                    when (option) {
                        is BeginGetPasswordOption -> {
                            passwordCredentialsSearcher.search(
                                context = applicationContext,
                                callingAppInfo = request.callingAppInfo,
                                option = option
                            )
                        }

                        is BeginGetPublicKeyCredentialOption -> {
                            passkeyCredentialsSearcher.search(
                                context = applicationContext,
                                callingAppInfo = request.callingAppInfo,
                                option = option
                            ).also { result -> recordPasskeyOption(metrics, result) }
                                .let { result -> result as? PasskeySearchResult.Found }
                                ?.let { found -> found.entries to found.action }
                        }

                        else -> {
                            outcome = CredentialOutcome.Unsupported
                            throw GetCredentialUnsupportedException()
                        }
                    }?.also { (newCredentialEntries, newAction) ->
                        credentialEntries.addAll(newCredentialEntries)
                        actions.add(newAction)
                    }
                }

                metrics.reachedStage(CredentialStage.OptionsProcessed)
                metrics.reachedStage(CredentialStage.Response)
                metrics.finish(getOutcomeOf(credentialEntries, actions))

                BeginGetCredentialResponse(
                    credentialEntries = credentialEntries,
                    actions = actions
                ).also(callback::onResult)
            } finally {
                metrics.finish(outcome ?: interruptedOutcome())
            }
        }

        cancellationSignal.setOnCancelListener {
            PassLogger.w(TAG, "CancellationSignal received on get credential request")

            job.cancel()
        }
    }

    override fun onClearCredentialStateRequest(
        request: ProviderClearCredentialStateRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<Void?, ClearCredentialException>
    ) {
        PassLogger.i(TAG, "onClearCredentialStateRequest invoked")

        callback.onError(ClearCredentialUnknownException())
    }

    private fun recordPasskeyOption(metrics: CredentialRequestMetrics, result: PasskeySearchResult) {
        val entryCount = (result as? PasskeySearchResult.Found)?.entries?.size ?: 0
        metrics.recordPasskeyOption(result.toOptionResult(), entryCount = entryCount)
    }

    private fun createCredentialTypesOf(request: BeginCreateCredentialRequest): CredentialTypes = when (request) {
        is BeginCreatePublicKeyCredentialRequest -> CredentialTypes.Passkey
        is BeginCreatePasswordCredentialRequest -> CredentialTypes.Password
        else -> CredentialTypes.None
    }

    private fun getCredentialTypesOf(options: List<BeginGetCredentialOption>): CredentialTypes {
        val hasPasskey = options.any { it is BeginGetPublicKeyCredentialOption }
        val hasPassword = options.any { it is BeginGetPasswordOption }
        return when {
            hasPasskey && hasPassword -> CredentialTypes.PasskeyAndPassword
            hasPasskey -> CredentialTypes.Passkey
            hasPassword -> CredentialTypes.Password
            else -> CredentialTypes.None
        }
    }

    /** A coroutine that ends without a recorded outcome was either cancelled by the framework or failed internally. */
    private fun CoroutineScope.interruptedOutcome(): CredentialOutcome =
        if (isActive) CredentialOutcome.InternalError else CredentialOutcome.Cancelled

    private companion object {

        private const val TAG = "PassCredentialProviderService"

    }

}
