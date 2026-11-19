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

package proton.android.pass.features.credentials.passwords.creation.presentation

import android.content.ContextWrapper
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import proton.android.pass.appconfig.fakes.FakeAppConfig
import proton.android.pass.biometry.FakeNeedsBiometricAuth
import proton.android.pass.data.api.usecases.UpgradeAction
import proton.android.pass.data.fakes.usecases.FakeDisableAccount
import proton.android.pass.data.fakes.usecases.FakeGetReadyAccounts
import proton.android.pass.data.fakes.usecases.FakeObserveAccounts
import proton.android.pass.features.credentials.R
import proton.android.pass.features.credentials.upgradeInfoObserver
import proton.android.pass.notifications.fakes.FakeToastManager
import proton.android.pass.preferences.FakeInternalSettingsRepository
import proton.android.pass.preferences.FakePreferenceRepository
import proton.android.pass.telemetry.fakes.FakeTelemetryManager
import proton.android.pass.test.MainDispatcherRule

internal class PasswordCredentialCreationUpgradeRoutingTest {

    @get:Rule
    internal val dispatcherRule = MainDispatcherRule()

    private val toastManager = FakeToastManager()

    @Test
    internal fun `WHEN audience is admin THEN upgrade routes to the admin web and payment is unsupported`() =
        runTest { assertRouting(UpgradeAction.AdminWeb, expectedSupportPayment = false) }

    @Test
    internal fun `WHEN audience is member THEN upgrade routes to contact admin and payment is unsupported`() =
        runTest { assertRouting(UpgradeAction.ContactAdmin, expectedSupportPayment = false) }

    @Test
    internal fun `WHEN no audience and upgrade is available THEN upgrade routes in app and payment is supported`() =
        runTest { assertRouting(UpgradeAction.InApp, expectedSupportPayment = true) }

    @Test
    internal fun `WHEN no audience and upgrade is unavailable THEN no upgrade action and payment follows the flavor`() =
        runTest { assertRouting(UpgradeAction.None, expectedSupportPayment = true) }

    @Test
    internal fun `WHEN onContactAdmin is called THEN the contact admin toast is shown`() {
        viewModel(UpgradeAction.ContactAdmin).onContactAdmin()

        assertThat(toastManager.stringResourceMessage).isEqualTo(R.string.credential_contact_admin_to_upgrade)
    }

    private suspend fun assertRouting(action: UpgradeAction, expectedSupportPayment: Boolean) {
        val viewModel = viewModel(action)
        viewModel.onUpdateRequest(createRequest())

        val state = viewModel.stateFlow
            .filterIsInstance<PasswordCredentialCreationState.Ready>()
            .first()

        assertThat(state.upgradeAction).isEqualTo(action)
        assertThat(state.supportPayment).isEqualTo(expectedSupportPayment)
    }

    private fun viewModel(action: UpgradeAction) = PasswordCredentialCreationViewModel(
        needsBiometricAuth = FakeNeedsBiometricAuth(),
        userPreferenceRepository = FakePreferenceRepository(),
        appConfig = FakeAppConfig(),
        observeAccounts = FakeObserveAccounts(),
        getReadyAccounts = FakeGetReadyAccounts(),
        disableAccount = FakeDisableAccount(),
        internalSettingsRepository = FakeInternalSettingsRepository(),
        telemetryManager = FakeTelemetryManager(),
        toastManager = toastManager,
        observeUpgradeInfo = upgradeInfoObserver(action)
    )

    private fun createRequest() = PasswordCredentialCreationRequest(
        id = "alice",
        password = "s3cret",
        domain = "example.com",
        packageName = "com.example.app",
        context = ContextWrapper(null)
    )
}
