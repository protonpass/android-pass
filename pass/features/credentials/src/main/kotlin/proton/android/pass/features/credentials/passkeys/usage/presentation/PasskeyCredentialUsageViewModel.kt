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

package proton.android.pass.features.credentials.passkeys.usage.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import proton.android.pass.common.api.None
import proton.android.pass.common.api.Option
import proton.android.pass.common.api.Some
import proton.android.pass.common.api.safeRunCatching
import proton.android.pass.common.api.toOption
import proton.android.pass.data.api.usecases.HasActiveAccount
import proton.android.pass.data.api.usecases.passkeys.GetPasskeyById
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyCredentialsTelemetryEvent
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyEntryRoute
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyLastStage
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperation
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationMetrics
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationMetricsFactory
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationOutcome
import proton.android.pass.log.api.PassLogger
import proton.android.pass.passkeys.api.AuthenticateWithPasskey
import proton.android.pass.preferences.HasAuthenticated
import proton.android.pass.preferences.UserPreferencesRepository
import proton.android.pass.telemetry.api.TelemetryManager
import javax.inject.Inject

@HiltViewModel
internal class PasskeyCredentialUsageViewModel @Inject constructor(
    private val authenticateWithPasskey: AuthenticateWithPasskey,
    private val getPasskeyById: GetPasskeyById,
    private val hasActiveAccount: HasActiveAccount,
    private val preferenceRepository: UserPreferencesRepository,
    private val telemetryManager: TelemetryManager,
    private val passkeyOperationMetricsFactory: PasskeyOperationMetricsFactory
) : ViewModel() {

    @Volatile private var operationMetrics: PasskeyOperationMetrics? = null

    private val requestOptionFlow = MutableStateFlow<Option<PasskeyCredentialUsageRequest>?>(
        value = null
    )

    internal val stateFlow: StateFlow<PasskeyCredentialUsageState> = requestOptionFlow.mapLatest { requestOption ->
        if (requestOption == null) {
            // Request is still being resolved asynchronously (origin validation performs a
            // network call): do not cancel, wait for onUpdateRequest to deliver the real value.
            return@mapLatest PasskeyCredentialUsageState.NotReady
        }

        val request = requestOption.value() ?: run {
            PassLogger.w(TAG, "Received Passkey request is null")
            onOperationFinished(PasskeyOperationOutcome.InvalidRequest, PasskeyLastStage.RequestResolution)
            return@mapLatest PasskeyCredentialUsageState.Cancel
        }

        val response = resolveChallenge(request).getOrElse { error ->
            PassLogger.w(TAG, "Error resolving Passkey challenge")
            PassLogger.w(TAG, error)
            // No-op when account or passkey resolution already recorded the terminal outcome.
            onOperationFinished(PasskeyOperationOutcome.AssertionFailed, PasskeyLastStage.Assertion)
            return@mapLatest PasskeyCredentialUsageState.Cancel
        }

        PasskeyCredentialUsageState.Ready(authResponseJson = response)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PasskeyCredentialUsageState.NotReady
    )

    private suspend fun resolveChallenge(request: PasskeyCredentialUsageRequest): Result<String> = safeRunCatching {
        if (!hasActiveAccount(request.userId)) {
            PassLogger.w(TAG, "Denying stale passkey credential usage request: no active account for userId")
            onOperationFinished(PasskeyOperationOutcome.AccountUnavailable, PasskeyLastStage.RequestResolution)
            throw IllegalStateException("No active account for userId")
        }

        getPasskeyById(
            shareId = request.shareId,
            itemId = request.itemId,
            passkeyId = request.passkeyId
        ).let { passkey ->
            when (passkey) {
                None -> {
                    onOperationFinished(
                        outcome = PasskeyOperationOutcome.CredentialUnavailable,
                        lastStage = PasskeyLastStage.RequestResolution
                    )
                    throw IllegalStateException("Passkey not found")
                }
                is Some -> {
                    authenticateWithPasskey(
                        passkey = passkey.value,
                        origin = request.requestOrigin,
                        requestJson = request.requestJson,
                        clientDataHash = request.clientDataHash
                    ).response
                }
            }
        }
    }.onSuccess {
        telemetryManager.sendEvent(PasskeyCredentialsTelemetryEvent.AuthDone)
    }

    /** Starts the operation once. Recreated activities call it again and get the existing accumulator. */
    internal fun onOperationStarted(packageName: String? = null, originPopulated: Boolean? = null) {
        if (operationMetrics != null) return
        operationMetrics = passkeyOperationMetricsFactory.start(
            operation = PasskeyOperation.Use,
            entryRoute = PasskeyEntryRoute.DirectEntry,
            packageName = packageName,
            originPopulated = originPopulated
        )
    }

    internal fun onOperationFinished(outcome: PasskeyOperationOutcome, lastStage: PasskeyLastStage) {
        operationMetrics?.finish(outcome = outcome, lastStage = lastStage)
    }

    internal fun onResultHandedToFramework() {
        onOperationFinished(PasskeyOperationOutcome.ResultHandedToFramework, PasskeyLastStage.Response)
    }

    internal fun onUserCancelled() {
        onOperationFinished(PasskeyOperationOutcome.UserCancelled, PasskeyLastStage.Assertion)
    }

    internal fun onUpdateRequest(newRequest: PasskeyCredentialUsageRequest?) {
        requestOptionFlow.update { newRequest.toOption() }
    }

    internal fun onStop() {
        preferenceRepository.setHasAuthenticated(HasAuthenticated.NotAuthenticated)
    }

    private companion object {

        private const val TAG = "PasskeyCredentialUsageViewModel"

    }

}
