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

package proton.android.pass.features.credentials.passkeys.selection.presentation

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
import proton.android.pass.data.fakes.usecases.FakeGetPasskeyById
import proton.android.pass.data.fakes.usecases.FakeGetReadyAccounts
import proton.android.pass.data.fakes.usecases.FakeHasActiveAccount
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.PasskeyId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.UserId
import proton.android.pass.features.credentials.R
import proton.android.pass.features.credentials.shared.telemetry.fakePasskeyOperationMetricsFactory
import proton.android.pass.features.credentials.upgradeInfoObserver
import proton.android.pass.notifications.fakes.FakeToastManager
import proton.android.pass.passkeys.api.PasskeyOrigin
import proton.android.pass.passkeys.fakes.FakeAuthenticateWithPasskey
import proton.android.pass.preferences.FakeInternalSettingsRepository
import proton.android.pass.preferences.FakePreferenceRepository
import proton.android.pass.telemetry.fakes.FakeTelemetryManager
import proton.android.pass.test.MainDispatcherRule

internal class PasskeyCredentialSelectionUpgradeRoutingTest {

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
            .filterIsInstance<PasskeyCredentialSelectionState.Ready>()
            .first()

        assertThat(state.upgradeAction).isEqualTo(action)
        assertThat(state.supportPayment).isEqualTo(expectedSupportPayment)
    }

    private fun viewModel(action: UpgradeAction): PasskeyCredentialSelectionViewModel {
        val telemetryManager = FakeTelemetryManager()
        return PasskeyCredentialSelectionViewModel(
            userPreferenceRepository = FakePreferenceRepository(),
            needsBiometricAuth = FakeNeedsBiometricAuth(),
            observeUpgradeInfo = upgradeInfoObserver(action),
            appConfig = FakeAppConfig(),
            getReadyAccounts = FakeGetReadyAccounts(),
            disableAccount = FakeDisableAccount(),
            toastManager = toastManager,
            internalSettingsRepository = FakeInternalSettingsRepository(),
            authenticateWithPasskey = FakeAuthenticateWithPasskey(),
            getPasskeyById = FakeGetPasskeyById(),
            hasActiveAccount = FakeHasActiveAccount(),
            telemetryManager = telemetryManager,
            passkeyOperationMetricsFactory = fakePasskeyOperationMetricsFactory(telemetryManager)
        )
    }

    private fun createRequest() = PasskeyCredentialSelectionRequest.Use(
        requestJson = "{}",
        requestOrigin = PasskeyOrigin.Web("https://example.com"),
        clientDataHash = null,
        userId = UserId("user-id"),
        shareId = ShareId("share-id"),
        itemId = ItemId("item-id"),
        passkeyId = PasskeyId("passkey-id")
    )
}
