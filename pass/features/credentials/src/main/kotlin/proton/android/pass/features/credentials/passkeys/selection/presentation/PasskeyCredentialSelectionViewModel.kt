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

package proton.android.pass.features.credentials.passkeys.selection.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import proton.android.pass.appconfig.api.AppConfig
import proton.android.pass.data.api.usecases.DisableAccount
import proton.android.pass.data.api.usecases.GetReadyAccounts
import proton.android.pass.appconfig.api.BuildFlavor.Companion.supportPayment
import proton.android.pass.biometry.NeedsBiometricAuth
import proton.android.pass.common.api.combineN
import proton.android.pass.common.api.None
import proton.android.pass.common.api.Option
import proton.android.pass.common.api.Some
import proton.android.pass.common.api.some
import proton.android.pass.commonuimodels.api.ItemUiModel
import proton.android.pass.composecomponents.impl.uievents.IsLoadingState
import proton.android.pass.data.api.usecases.HasActiveAccount
import proton.android.pass.data.api.usecases.ObserveUpgradeInfo
import proton.android.pass.data.api.usecases.UpgradeAction
import proton.android.pass.data.api.usecases.passkeys.GetPasskeyById
import proton.android.pass.domain.ItemContents
import proton.android.pass.domain.Passkey
import proton.android.pass.domain.UserId
import proton.android.pass.features.credentials.B2B_UPGRADE_ACTIONS
import proton.android.pass.features.credentials.R
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyCredentialsTelemetryEvent
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyEntryRoute
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyLastStage
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperation
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationMetrics
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationMetricsFactory
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationOutcome
import proton.android.pass.log.api.PassLogger
import proton.android.pass.notifications.api.ToastManager
import proton.android.pass.passkeys.api.AuthenticateWithPasskey
import proton.android.pass.passkeys.api.PasskeyOrigin
import proton.android.pass.preferences.InternalSettingsRepository
import proton.android.pass.preferences.ThemePreference
import proton.android.pass.preferences.UserPreferencesRepository
import proton.android.pass.telemetry.api.TelemetryManager
import javax.inject.Inject

@HiltViewModel
internal class PasskeyCredentialSelectionViewModel @Inject constructor(
    userPreferenceRepository: UserPreferencesRepository,
    needsBiometricAuth: NeedsBiometricAuth,
    appConfig: AppConfig,
    private val getReadyAccounts: GetReadyAccounts,
    private val disableAccount: DisableAccount,
    private val toastManager: ToastManager,
    private val internalSettingsRepository: InternalSettingsRepository,
    private val authenticateWithPasskey: AuthenticateWithPasskey,
    private val getPasskeyById: GetPasskeyById,
    private val hasActiveAccount: HasActiveAccount,
    private val telemetryManager: TelemetryManager,
    private val passkeyOperationMetricsFactory: PasskeyOperationMetricsFactory,
    private val observeUpgradeInfo: ObserveUpgradeInfo
) : ViewModel() {

    @Volatile private var operationMetrics: PasskeyOperationMetrics? = null

    @Volatile private var operation: PasskeyOperation? = null

    private val closeScreenFlow = MutableStateFlow<Boolean>(value = false)

    private val requestOptionFlow = MutableStateFlow<Option<PasskeyCredentialSelectionRequest?>>(
        value = None
    )

    private val eventFlow = MutableStateFlow<PasskeyCredentialSelectionStateEvent>(
        value = PasskeyCredentialSelectionStateEvent.Idle
    )

    private val themePreferenceFlow: Flow<ThemePreference> = userPreferenceRepository
        .getThemePreference()
        .distinctUntilChanged()

    private val upgradeActionFlow: Flow<UpgradeAction> = observeUpgradeInfo()
        .map { it.upgradeAction }
        .catch { emit(UpgradeAction.InApp) }
        .distinctUntilChanged()

    private val paymentStateFlow = combine(
        flowOf(appConfig.flavor.supportPayment()),
        internalSettingsRepository.hasShownReloadAppWarning(),
        upgradeActionFlow
    ) { supportsPayment, hasShownWarning, upgradeAction ->
        Triple(supportsPayment, !hasShownWarning, upgradeAction)
    }

    internal val stateFlow: StateFlow<PasskeyCredentialSelectionState> = combineN(
        closeScreenFlow,
        requestOptionFlow,
        themePreferenceFlow,
        needsBiometricAuth(),
        eventFlow,
        paymentStateFlow
    ) { shouldCloseScreen, requestOption, themePreference, isBiometricAuthRequired, event, paymentState ->
        val (supportsPayment, canShowWarningReloadApp, upgradeAction) = paymentState
        if (shouldCloseScreen) {
            return@combineN PasskeyCredentialSelectionState.Close
        }

        when (requestOption) {
            None -> PasskeyCredentialSelectionState.NotReady
            is Some ->
                requestOption.value
                    ?.let { request ->
                        PasskeyCredentialSelectionState.Ready(
                            themePreference = themePreference,
                            isBiometricAuthRequired = isBiometricAuthRequired,
                            request = request,
                            event = event,
                            supportPayment = supportsPayment &&
                                upgradeAction !in B2B_UPGRADE_ACTIONS,
                            canShowWarningReloadApp = canShowWarningReloadApp,
                            upgradeAction = upgradeAction
                        )
                    }
                    ?: PasskeyCredentialSelectionState.Close
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PasskeyCredentialSelectionState.NotReady
    )

    /** Starts the operation once. Recreated activities call it again and get the existing accumulator. */
    internal fun onOperationStarted(
        operation: PasskeyOperation,
        entryRoute: PasskeyEntryRoute,
        packageName: String? = null,
        originPopulated: Boolean? = null
    ) {
        if (operationMetrics != null) return
        this.operation = operation
        operationMetrics = passkeyOperationMetricsFactory.start(
            operation = operation,
            entryRoute = entryRoute,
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
        // A Use request has no picker (the passkey is already known), so the user leaves at the auth step.
        val lastStage = when (operation) {
            PasskeyOperation.Use -> PasskeyLastStage.Assertion
            else -> PasskeyLastStage.Selection
        }
        onOperationFinished(PasskeyOperationOutcome.UserCancelled, lastStage)
    }

    internal fun onConsumeEvent(event: PasskeyCredentialSelectionStateEvent) {
        eventFlow.compareAndSet(event, PasskeyCredentialSelectionStateEvent.Idle)
    }

    internal fun onUpdateRequest(newRequest: PasskeyCredentialSelectionRequest?) {
        requestOptionFlow.update { newRequest.some() }
    }

    internal fun doNotDisplayReloadAppWarningDialog() {
        internalSettingsRepository.setHasShownReloadAppWarning(true)
    }

    internal fun onContactAdmin() {
        toastManager.showToast(R.string.credential_contact_admin_to_upgrade)
    }

    internal fun onAuthPerformed(request: PasskeyCredentialSelectionRequest) {
        if (request !is PasskeyCredentialSelectionRequest.Use) return

        viewModelScope.launch {
            if (!hasActiveAccount(request.userId)) {
                PassLogger.w(TAG, "Denying stale passkey credential selection request: no active account for userId")
                onOperationFinished(PasskeyOperationOutcome.AccountUnavailable, PasskeyLastStage.RequestResolution)
                eventFlow.update { PasskeyCredentialSelectionStateEvent.Cancel }
                return@launch
            }

            when (val passkey = getPasskeyById(request.shareId, request.itemId, request.passkeyId)) {
                None -> {
                    PassLogger.w(TAG, "Passkey not found")
                    onOperationFinished(
                        outcome = PasskeyOperationOutcome.CredentialUnavailable,
                        lastStage = PasskeyLastStage.RequestResolution
                    )
                    eventFlow.update { PasskeyCredentialSelectionStateEvent.Cancel }
                }

                is Some -> {
                    onPasskeySelected(
                        origin = request.requestOrigin,
                        passkey = passkey.value,
                        request = request.requestJson,
                        clientDataHash = request.clientDataHash
                    )
                }
            }
        }
    }

    internal fun onItemSelected(
        itemUiModel: ItemUiModel,
        origin: PasskeyOrigin,
        request: String,
        clientDataHash: ByteArray?
    ) {
        val itemContents = itemUiModel.contents as? ItemContents.Login ?: run {
            PassLogger.w(TAG, "Received ItemContents that are not ItemContents.Login")
            onOperationFinished(PasskeyOperationOutcome.CredentialUnavailable, PasskeyLastStage.Selection)
            eventFlow.update { PasskeyCredentialSelectionStateEvent.Cancel }
            return
        }

        when {
            itemContents.hasSinglePasskey -> {
                onPasskeySelected(
                    passkey = itemContents.passkeys.first(),
                    request = request,
                    origin = origin,
                    clientDataHash = clientDataHash
                )
            }

            itemContents.hasPasskeys -> {
                eventFlow.update {
                    PasskeyCredentialSelectionStateEvent.SelectPasskeyFromItem(
                        item = itemUiModel,
                        isLoadingState = IsLoadingState.NotLoading
                    )
                }
            }

            else -> {
                PassLogger.w(TAG, "Received ItemContents with no passkeys")
                onOperationFinished(PasskeyOperationOutcome.CredentialUnavailable, PasskeyLastStage.Selection)
                eventFlow.update { PasskeyCredentialSelectionStateEvent.Cancel }
            }
        }
    }

    internal fun onPasskeySelected(
        origin: PasskeyOrigin,
        passkey: Passkey,
        request: String,
        clientDataHash: ByteArray?
    ) {
        runCatching {
            authenticateWithPasskey(
                origin = origin,
                passkey = passkey,
                requestJson = request,
                clientDataHash = clientDataHash
            )
        }.onSuccess { response ->
            PassLogger.i(TAG, "Successfully authenticated with passkey")
            eventFlow.update { PasskeyCredentialSelectionStateEvent.SendResponse(response.response) }
        }.onFailure { error ->
            PassLogger.w(TAG, "Error authenticating with passkey")
            PassLogger.w(TAG, error)
            onOperationFinished(PasskeyOperationOutcome.AssertionFailed, PasskeyLastStage.Assertion)
            eventFlow.update { PasskeyCredentialSelectionStateEvent.Cancel }
        }
    }

    internal fun onScreenShown() {
        telemetryManager.sendEvent(PasskeyCredentialsTelemetryEvent.DisplayAllPasskeys)
    }

    internal fun onSignOut(userId: UserId) {
        viewModelScope.launch {
            internalSettingsRepository.setMasterPasswordAttemptsCount(userId, 0)
            disableAccount(userId)
            toastManager.showToast(R.string.passkey_credential_selection_logged_out)

            getReadyAccounts()
                .filterNot { it.userId == userId }
                .isNotEmpty()
                .also { hasAccountsLeft ->
                    if (!hasAccountsLeft) {
                        onOperationFinished(PasskeyOperationOutcome.AccountUnavailable, PasskeyLastStage.Selection)
                        closeScreenFlow.update { true }
                    }
                }
        }
    }

    private companion object {

        private const val TAG = "PasskeyCredentialSelectionViewModel"

    }

}
