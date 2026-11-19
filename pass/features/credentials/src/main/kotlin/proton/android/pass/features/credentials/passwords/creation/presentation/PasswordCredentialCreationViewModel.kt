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

package proton.android.pass.features.credentials.passwords.creation.presentation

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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import proton.android.pass.appconfig.api.AppConfig
import proton.android.pass.data.api.usecases.DisableAccount
import proton.android.pass.data.api.usecases.GetReadyAccounts
import proton.android.pass.data.api.usecases.ObserveAccounts
import proton.android.pass.data.api.usecases.ObserveUpgradeInfo
import proton.android.pass.data.api.usecases.UpgradeAction
import proton.android.pass.appconfig.api.BuildFlavor.Companion.supportPayment
import proton.android.pass.biometry.NeedsBiometricAuth
import proton.android.pass.common.api.None
import proton.android.pass.common.api.Option
import proton.android.pass.common.api.Some
import proton.android.pass.common.api.combineN
import proton.android.pass.common.api.toOption
import proton.android.pass.domain.UserId
import proton.android.pass.domain.account.AccountState
import proton.android.pass.features.credentials.B2B_UPGRADE_ACTIONS
import proton.android.pass.features.credentials.R
import proton.android.pass.features.credentials.shared.passwords.events.PasswordCredentialsTelemetryEvent
import proton.android.pass.notifications.api.ToastManager
import proton.android.pass.preferences.InternalSettingsRepository
import proton.android.pass.preferences.ThemePreference
import proton.android.pass.preferences.UserPreferencesRepository
import proton.android.pass.telemetry.api.TelemetryManager
import javax.inject.Inject

@HiltViewModel
internal class PasswordCredentialCreationViewModel @Inject constructor(
    needsBiometricAuth: NeedsBiometricAuth,
    userPreferenceRepository: UserPreferencesRepository,
    appConfig: AppConfig,
    private val observeAccounts: ObserveAccounts,
    private val getReadyAccounts: GetReadyAccounts,
    private val disableAccount: DisableAccount,
    private val internalSettingsRepository: InternalSettingsRepository,
    private val telemetryManager: TelemetryManager,
    private val toastManager: ToastManager,
    private val observeUpgradeInfo: ObserveUpgradeInfo
) : ViewModel() {

    private val closeScreenFlow = MutableStateFlow<Boolean>(value = false)

    private val requestOptionFlow = MutableStateFlow<Option<PasswordCredentialCreationRequest?>>(
        value = None
    )

    private val themePreferenceFlow: Flow<ThemePreference> = userPreferenceRepository
        .getThemePreference()
        .distinctUntilChanged()

    private val eventFlow = MutableStateFlow<PasswordCredentialCreationStateEvent>(
        value = PasswordCredentialCreationStateEvent.Idle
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

    internal val stateFlow: StateFlow<PasswordCredentialCreationState> = combineN(
        closeScreenFlow,
        requestOptionFlow,
        themePreferenceFlow,
        needsBiometricAuth(),
        observeAccounts().map { accounts -> accounts.filter { it.state == AccountState.Ready } },
        eventFlow,
        paymentStateFlow
    ) { shouldCloseScreen, requestOption, themePreference, isBiometricAuthRequired, accounts, event, paymentState ->
        val (supportsPayment, canShowWarningReloadApp, upgradeAction) = paymentState
        if (shouldCloseScreen) {
            return@combineN PasswordCredentialCreationState.Close
        }

        when (requestOption) {
            None -> PasswordCredentialCreationState.NotReady
            is Some ->
                requestOption.value
                    ?.let { request ->
                        PasswordCredentialCreationState.Ready(
                            request = request,
                            themePreference = themePreference,
                            isBiometricAuthRequired = isBiometricAuthRequired,
                            hasSingleAccount = accounts.size == 1,
                            event = event,
                            supportPayment = supportsPayment &&
                                upgradeAction !in B2B_UPGRADE_ACTIONS,
                            canShowWarningReloadApp = canShowWarningReloadApp,
                            upgradeAction = upgradeAction
                        )
                    }
                    ?: PasswordCredentialCreationState.Close
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PasswordCredentialCreationState.NotReady
    )

    internal fun onConsumeEvent(event: PasswordCredentialCreationStateEvent) {
        eventFlow.compareAndSet(event, PasswordCredentialCreationStateEvent.Idle)
    }

    internal fun onUpdateRequest(newRequest: PasswordCredentialCreationRequest?) {
        requestOptionFlow.update { newRequest.toOption() }
    }

    internal fun onResponseSent() {
        telemetryManager.sendEvent(PasswordCredentialsTelemetryEvent.CreateDone)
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
                        closeScreenFlow.update { true }
                    }
                }
        }
    }

}
