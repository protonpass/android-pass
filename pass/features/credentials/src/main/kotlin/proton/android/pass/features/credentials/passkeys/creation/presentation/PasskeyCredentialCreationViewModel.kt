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

package proton.android.pass.features.credentials.passkeys.creation.presentation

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
import proton.android.pass.data.api.usecases.ObserveUpgradeInfo
import proton.android.pass.data.api.usecases.UpgradeAction
import proton.android.pass.appconfig.api.BuildFlavor.Companion.supportPayment
import proton.android.pass.biometry.NeedsBiometricAuth
import proton.android.pass.common.api.combineN
import proton.android.pass.common.api.None
import proton.android.pass.common.api.Option
import proton.android.pass.common.api.Some
import proton.android.pass.common.api.some
import proton.android.pass.commonuimodels.api.ItemUiModel
import proton.android.pass.composecomponents.impl.uievents.IsLoadingState
import proton.android.pass.data.api.usecases.passkeys.StorePasskey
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
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyStorageState
import proton.android.pass.log.api.PassLogger
import proton.android.pass.notifications.api.SnackbarDispatcher
import proton.android.pass.notifications.api.ToastManager
import proton.android.pass.passkeys.api.GeneratePasskey
import proton.android.pass.passkeys.api.PasskeyOrigin
import proton.android.pass.preferences.InternalSettingsRepository
import proton.android.pass.preferences.UserPreferencesRepository
import proton.android.pass.telemetry.api.TelemetryManager
import javax.inject.Inject

@HiltViewModel
internal class PasskeyCredentialCreationViewModel @Inject constructor(
    needsBiometricAuth: NeedsBiometricAuth,
    userPreferenceRepository: UserPreferencesRepository,
    appConfig: AppConfig,
    private val getReadyAccounts: GetReadyAccounts,
    private val disableAccount: DisableAccount,
    private val generatePasskey: GeneratePasskey,
    private val internalSettingsRepository: InternalSettingsRepository,
    private val snackbarDispatcher: SnackbarDispatcher,
    private val storePasskey: StorePasskey,
    private val telemetryManager: TelemetryManager,
    private val toastManager: ToastManager,
    private val passkeyOperationMetricsFactory: PasskeyOperationMetricsFactory,
    private val observeUpgradeInfo: ObserveUpgradeInfo
) : ViewModel() {

    @Volatile private var operationMetrics: PasskeyOperationMetrics? = null

    /** Last failed attempt. The user can retry on this screen, so it is only reported when the operation ends. */
    @Volatile private var pendingFailure: Pair<PasskeyOperationOutcome, PasskeyLastStage>? = null

    private val closeScreenFlow = MutableStateFlow<Boolean>(value = false)

    private val requestOptionFlow = MutableStateFlow<Option<PasskeyCredentialCreationRequest?>>(
        value = None
    )

    private val themePreferenceFlow = userPreferenceRepository
        .getThemePreference()
        .distinctUntilChanged()

    private val eventFlow = MutableStateFlow<PasskeyCredentialCreationStateEvent>(
        value = PasskeyCredentialCreationStateEvent.Idle
    )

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

    internal val stateFlow: StateFlow<PasskeyCredentialCreationState> = combineN(
        closeScreenFlow,
        requestOptionFlow,
        themePreferenceFlow,
        needsBiometricAuth(),
        eventFlow,
        paymentStateFlow
    ) { shouldCloseScreen, requestOption, themePreference, isBiometricAuthRequired, event, paymentState ->
        val (supportsPayment, canShowWarningReloadApp, upgradeAction) = paymentState
        if (shouldCloseScreen) {
            return@combineN PasskeyCredentialCreationState.Close
        }

        when (requestOption) {
            None -> PasskeyCredentialCreationState.NotReady
            is Some ->
                requestOption.value
                    ?.let { request ->
                        PasskeyCredentialCreationState.Ready(
                            request = request,
                            themePreference = themePreference,
                            isBiometricAuthRequired = isBiometricAuthRequired,
                            event = event,
                            supportPayment = supportsPayment &&
                                upgradeAction !in B2B_UPGRADE_ACTIONS,
                            canShowWarningReloadApp = canShowWarningReloadApp,
                            upgradeAction = upgradeAction
                        )
                    }
                    ?: PasskeyCredentialCreationState.Close
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PasskeyCredentialCreationState.NotReady
    )

    internal fun onConsumeEvent(event: PasskeyCredentialCreationStateEvent) {
        eventFlow.compareAndSet(event, PasskeyCredentialCreationStateEvent.Idle)
    }

    internal fun onItemSelected(itemUiModel: ItemUiModel) {
        eventFlow.update {
            PasskeyCredentialCreationStateEvent.OnAskForConfirmation(
                itemUiModel = itemUiModel,
                isLoadingState = IsLoadingState.NotLoading
            )
        }
    }

    internal fun onItemSelectionConfirmed(itemUiModel: ItemUiModel, request: PasskeyCredentialCreationRequest) {
        eventFlow.update {
            PasskeyCredentialCreationStateEvent.OnAskForConfirmation(
                itemUiModel = itemUiModel,
                isLoadingState = IsLoadingState.Loading
            )
        }

        viewModelScope.launch {
            var lastStage = PasskeyLastStage.Generation
            PassLogger.i(TAG, "Item selection confirmed, generating passkey")
            runCatching {
                generatePasskey(
                    origin = when (val origin = request.requestOrigin) {
                        is PasskeyOrigin.Web -> PasskeyOrigin.Web(request.domain)
                        is PasskeyOrigin.AndroidApp -> origin
                    },
                    request = request.requestJson
                ).also { generatedPasskey ->
                    PassLogger.i(TAG, "Passkey generated, storing it in the item")
                    lastStage = PasskeyLastStage.Storage
                    operationMetrics?.recordStorage(PasskeyStorageState.Unknown)
                    storePasskey(
                        userId = itemUiModel.userId,
                        shareId = itemUiModel.shareId,
                        itemId = itemUiModel.id,
                        passkey = generatedPasskey.passkey
                    )
                    PassLogger.i(TAG, "Passkey stored")
                    operationMetrics?.recordStorage(PasskeyStorageState.Stored)
                    pendingFailure = null
                }
            }.onFailure { error ->
                PassLogger.w(TAG, "Error generating passkey from Passkey creation credential")
                PassLogger.w(TAG, "Failed at stage=$lastStage type=${error::class.java.simpleName}")

                onPasskeyFailed(lastStage)

                snackbarDispatcher(PasskeyCredentialCreationMessage.PasskeyGenerationError)
                eventFlow.update { PasskeyCredentialCreationStateEvent.Idle }
            }.onSuccess { generatedPasskey ->
                eventFlow.update {
                    PasskeyCredentialCreationStateEvent.OnSendResponse(
                        response = generatedPasskey.response
                    )
                }
            }
        }
    }

    internal fun onUpdateRequest(newRequest: PasskeyCredentialCreationRequest?) {
        requestOptionFlow.update { newRequest.some() }
    }

    /** Starts the operation once. Recreated activities call it again and get the existing accumulator. */
    internal fun onOperationStarted(packageName: String? = null, originPopulated: Boolean? = null) {
        if (operationMetrics != null) return
        operationMetrics = passkeyOperationMetricsFactory.start(
            operation = PasskeyOperation.Create,
            entryRoute = PasskeyEntryRoute.CreateEntry,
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
        val failure = pendingFailure
        if (failure != null) {
            onOperationFinished(failure.first, failure.second)
        } else {
            onOperationFinished(PasskeyOperationOutcome.UserCancelled, PasskeyLastStage.Selection)
        }
    }

    /**
     * Keeps the failure instead of finishing: the screen stays open and a retry may still succeed. A later
     * success is reported through [onResultHandedToFramework], which wins because [finish] keeps the first call.
     */
    private fun onPasskeyFailed(stage: PasskeyLastStage) {
        pendingFailure = if (stage == PasskeyLastStage.Storage) {
            PasskeyOperationOutcome.StorageFailed to PasskeyLastStage.Storage
        } else {
            PasskeyOperationOutcome.GenerationFailed to PasskeyLastStage.Generation
        }
    }

    internal fun onResponseSent() {
        telemetryManager.sendEvent(PasskeyCredentialsTelemetryEvent.CreateDone)
        onResultHandedToFramework()
    }

    internal fun doNotDisplayReloadAppWarningDialog() {
        internalSettingsRepository.setHasShownReloadAppWarning(true)
    }

    internal fun onContactAdmin() {
        toastManager.showToast(R.string.credential_contact_admin_to_upgrade)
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

    internal companion object {

        private const val TAG = "PasskeyCredentialCreationViewModel"

    }

}
