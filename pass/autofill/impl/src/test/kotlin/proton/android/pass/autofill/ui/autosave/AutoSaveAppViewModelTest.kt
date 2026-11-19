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

package proton.android.pass.autofill.ui.autosave

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.appconfig.api.BuildEnv
import proton.android.pass.appconfig.api.BuildFlavor
import proton.android.pass.appconfig.fakes.FakeAppConfig
import proton.android.pass.autofill.service.R
import proton.android.pass.autofill.ui.UpgradeStep
import proton.android.pass.biometry.FakeNeedsBiometricAuth
import proton.android.pass.commonui.fakes.FakeSavedStateHandleProvider
import proton.android.pass.crypto.fakes.context.FakeEncryptionContextProvider
import proton.android.pass.data.api.usecases.ObserveUpgradeInfo
import proton.android.pass.data.api.usecases.UpgradeInfo
import proton.android.pass.data.api.usecases.UpsellAudience
import proton.android.pass.data.fakes.usecases.FakeObserveAccounts
import proton.android.pass.data.fakes.usecases.FakeObserveAllShares
import proton.android.pass.data.fakes.usecases.FakeObserveItems
import proton.android.pass.data.fakes.usecases.FakeObserveUpgradeInfo
import proton.android.pass.domain.UserId
import proton.android.pass.domain.account.Account
import proton.android.pass.domain.account.AccountState
import proton.android.pass.notifications.fakes.FakeToastManager
import proton.android.pass.preferences.FakeInternalSettingsRepository
import proton.android.pass.telemetry.fakes.FakeTelemetryManager
import proton.android.pass.test.MainDispatcherRule

class AutoSaveAppViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var observeUpgradeInfo: FakeObserveUpgradeInfo
    private lateinit var toastManager: FakeToastManager
    private lateinit var observeItems: FakeObserveItems
    private lateinit var observeAllShares: FakeObserveAllShares
    private lateinit var observeAccounts: FakeObserveAccounts
    private lateinit var appConfig: FakeAppConfig

    @Before
    fun setup() {
        observeUpgradeInfo = FakeObserveUpgradeInfo()
        toastManager = FakeToastManager()
        appConfig = FakeAppConfig().apply { setFlavor(BuildFlavor.Play(BuildEnv.PROD)) }
        observeItems = FakeObserveItems().apply { emitValue(emptyList()) }
        observeAllShares = FakeObserveAllShares().apply { sendResult(Result.success(emptyList())) }
        observeAccounts = FakeObserveAccounts().apply {
            emitAccounts(listOf(Account(UserId("user"), "user", AccountState.Ready, false)))
        }
    }

    @Test
    fun `admin audience resolves to admin web and disables in-app payment`() = runTest {
        val state = readyState(viewModel(), audience = UpsellAudience.Admin)

        assertThat(state.upgradeStep).isEqualTo(UpgradeStep.AdminWeb)
        assertThat(state.supportPayment).isFalse()
    }

    @Test
    fun `member audience resolves to contact admin and disables in-app payment`() = runTest {
        val state = readyState(viewModel(), audience = UpsellAudience.Member)

        assertThat(state.upgradeStep).isEqualTo(UpgradeStep.ContactAdmin)
        assertThat(state.supportPayment).isFalse()
    }

    @Test
    fun `consumer upgrade resolves to in-app upsell`() = runTest {
        val state = readyState(viewModel(), upgradeAvailable = true)

        assertThat(state.upgradeStep).isEqualTo(UpgradeStep.InAppUpsell)
        assertThat(state.supportPayment).isTrue()
    }

    @Test
    fun `failing upgrade info falls back to in-app upsell`() = runTest {
        val state = readyState(viewModel(ThrowingObserveUpgradeInfo()))

        assertThat(state.upgradeStep).isEqualTo(UpgradeStep.InAppUpsell)
        assertThat(state.supportPayment).isTrue()
    }

    @Test
    fun `onContactAdmin shows the contact admin toast`() {
        viewModel().onContactAdmin()

        assertThat(toastManager.stringResourceMessage)
            .isEqualTo(R.string.autofill_contact_admin_to_upgrade)
    }

    private suspend fun readyState(
        instance: AutoSaveAppViewModel,
        audience: UpsellAudience = UpsellAudience.None,
        upgradeAvailable: Boolean = false
    ): AutoSaveAppViewState.Ready {
        observeUpgradeInfo.setResult(
            FakeObserveUpgradeInfo.DEFAULT.copy(
                isUpgradeAvailable = upgradeAvailable,
                upsellAudience = audience
            )
        )
        var ready: AutoSaveAppViewState.Ready? = null
        instance.state.test {
            ready = withTimeout(TIMEOUT_MILLIS) {
                var item = awaitItem()
                while (item !is AutoSaveAppViewState.Ready) item = awaitItem()
                item
            }
            cancelAndIgnoreRemainingEvents()
        }
        return requireNotNull(ready)
    }

    private fun viewModel(upgradeInfo: ObserveUpgradeInfo = observeUpgradeInfo) = AutoSaveAppViewModel(
        needsBiometricAuth = FakeNeedsBiometricAuth(),
        telemetryManager = FakeTelemetryManager(),
        appConfig = appConfig,
        internalSettingsRepository = FakeInternalSettingsRepository(),
        savedStateHandleProvider = FakeSavedStateHandleProvider(),
        observeItems = observeItems,
        observeAllShares = observeAllShares,
        observeAccounts = observeAccounts,
        observeUpgradeInfo = upgradeInfo,
        toastManager = toastManager,
        encryptionContextProvider = FakeEncryptionContextProvider()
    )

    private class ThrowingObserveUpgradeInfo : ObserveUpgradeInfo {
        override fun invoke(userId: UserId?): Flow<UpgradeInfo> = flow {
            throw IllegalStateException("upgrade info unavailable")
        }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
    }
}
