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

package proton.android.pass.autofill.ui.autofill

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import proton.android.pass.appconfig.fakes.FakeAppConfig
import proton.android.pass.autofill.extensions.PackageNameUrlSuggestionAdapterImpl
import proton.android.pass.autofill.service.R
import proton.android.pass.autofill.ui.autofill.AutofillUiState.UninitialisedAutofillUiState
import proton.android.pass.biometry.FakeNeedsBiometricAuth
import proton.android.pass.data.api.usecases.ObserveUpgradeInfo
import proton.android.pass.data.api.usecases.UpgradeInfo
import proton.android.pass.data.fakes.usecases.FakeDisableAccount
import proton.android.pass.data.fakes.usecases.FakeGetReadyAccounts
import proton.android.pass.data.fakes.usecases.FakeObserveUpgradeInfo
import proton.android.pass.domain.UserId
import proton.android.pass.notifications.fakes.FakeToastManager
import proton.android.pass.preferences.FakeInternalSettingsRepository
import proton.android.pass.preferences.FakePreferenceRepository
import proton.android.pass.test.MainDispatcherRule

class AutofillActivityViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val toastManager = FakeToastManager()

    @Test
    fun `onContactAdmin shows the contact admin toast`() {
        viewModel().onContactAdmin()

        assertThat(toastManager.stringResourceMessage)
            .isEqualTo(R.string.autofill_contact_admin_to_upgrade)
    }

    @Test
    fun `doNotDisplayReloadAppWarningDialog persists the warning as shown`() = runTest {
        val settings = FakeInternalSettingsRepository()
        viewModel(settings).doNotDisplayReloadAppWarningDialog()

        assertThat(settings.hasShownReloadAppWarning().first()).isTrue()
    }

    @Test
    fun `failing upgrade info does not break the state flow`() = runTest {
        val failing = object : ObserveUpgradeInfo {
            override fun invoke(userId: UserId?): Flow<UpgradeInfo> = flow {
                throw IllegalStateException("upgrade info unavailable")
            }
        }
        val instance = viewModel(upgradeInfo = failing)

        instance.stateFlow.test {
            assertThat(awaitItem()).isEqualTo(UninitialisedAutofillUiState)
            expectNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun viewModel(
        settings: FakeInternalSettingsRepository = FakeInternalSettingsRepository(),
        upgradeInfo: ObserveUpgradeInfo = FakeObserveUpgradeInfo()
    ) = AutofillActivityViewModel(
        getReadyAccounts = FakeGetReadyAccounts(),
        disableAccount = FakeDisableAccount(),
        toastManager = toastManager,
        internalSettingsRepository = settings,
        packageNameUrlSuggestionAdapter = PackageNameUrlSuggestionAdapterImpl(),
        savedStateHandle = SavedStateHandle(),
        userPreferencesRepository = FakePreferenceRepository(),
        needsBiometricAuth = FakeNeedsBiometricAuth(),
        appConfig = FakeAppConfig(),
        observeUpgradeInfo = upgradeInfo,
        settingsRepository = settings
    )
}
