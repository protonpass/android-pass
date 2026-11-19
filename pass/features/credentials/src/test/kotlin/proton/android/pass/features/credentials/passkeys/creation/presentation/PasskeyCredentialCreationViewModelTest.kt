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

package proton.android.pass.features.credentials.passkeys.creation.presentation

import com.google.common.truth.Truth.assertThat
import kotlinx.datetime.Clock
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.appconfig.fakes.FakeAppConfig
import proton.android.pass.biometry.FakeNeedsBiometricAuth
import proton.android.pass.commonuimodels.api.ItemUiModel
import proton.android.pass.data.api.usecases.passkeys.StorePasskey
import proton.android.pass.data.fakes.usecases.FakeDisableAccount
import proton.android.pass.data.fakes.usecases.FakeGetReadyAccounts
import proton.android.pass.data.fakes.usecases.FakeObserveUpgradeInfo
import proton.android.pass.domain.ByteArrayWrapper
import proton.android.pass.domain.ItemContents
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.Passkey
import proton.android.pass.domain.PasskeyId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.ShareType
import proton.android.pass.domain.UserId
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyLastStage
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationFinished
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyOperationOutcome
import proton.android.pass.features.credentials.shared.passkeys.events.PasskeyStorageState
import proton.android.pass.features.credentials.shared.telemetry.fakePasskeyOperationMetricsFactory
import proton.android.pass.notifications.fakes.FakeSnackbarDispatcher
import proton.android.pass.notifications.fakes.FakeToastManager
import proton.android.pass.passkeys.api.CreatePasskeyRequestData
import proton.android.pass.passkeys.api.GeneratedPasskey
import proton.android.pass.passkeys.api.PasskeyOrigin
import proton.android.pass.passkeys.fakes.FakeGeneratePasskey
import proton.android.pass.preferences.FakeInternalSettingsRepository
import proton.android.pass.preferences.FakePreferenceRepository
import proton.android.pass.telemetry.fakes.FakeTelemetryManager
import proton.android.pass.test.MainDispatcherRule

internal class PasskeyCredentialCreationViewModelTest {

    @get:Rule
    internal val dispatcherRule = MainDispatcherRule()

    private lateinit var telemetryManager: FakeTelemetryManager
    private lateinit var generatePasskey: FakeGeneratePasskey
    private lateinit var storePasskey: FakeStorePasskey
    private lateinit var viewModel: PasskeyCredentialCreationViewModel

    @Before
    internal fun setUp() {
        telemetryManager = FakeTelemetryManager()
        generatePasskey = FakeGeneratePasskey()
        storePasskey = FakeStorePasskey()

        viewModel = PasskeyCredentialCreationViewModel(
            needsBiometricAuth = FakeNeedsBiometricAuth(),
            observeUpgradeInfo = FakeObserveUpgradeInfo(),
            userPreferenceRepository = FakePreferenceRepository(),
            appConfig = FakeAppConfig(),
            getReadyAccounts = FakeGetReadyAccounts(),
            disableAccount = FakeDisableAccount(),
            generatePasskey = generatePasskey,
            internalSettingsRepository = FakeInternalSettingsRepository(),
            snackbarDispatcher = FakeSnackbarDispatcher(),
            storePasskey = storePasskey,
            telemetryManager = telemetryManager,
            toastManager = FakeToastManager(),
            passkeyOperationMetricsFactory = fakePasskeyOperationMetricsFactory(telemetryManager)
        )
    }

    @Test
    internal fun `WHEN generation fails and the retry succeeds THEN one result_handed_to_framework with stored`() {
        viewModel.onOperationStarted()
        generatePasskey.setResult(Result.failure(IllegalStateException("generation failed")))

        viewModel.onItemSelectionConfirmed(createItem(), createRequest())

        assertThat(finishedEvents()).isEmpty()

        generatePasskey.setResult(Result.success(createGeneratedPasskey()))
        viewModel.onItemSelectionConfirmed(createItem(), createRequest())
        viewModel.onResultHandedToFramework()

        assertThat(finishedEvents().map { it.outcome })
            .containsExactly(PasskeyOperationOutcome.ResultHandedToFramework)
        assertThat(finishedEvents().single().storageState).isEqualTo(PasskeyStorageState.Stored)
    }

    @Test
    internal fun `WHEN generation fails and the user closes the screen THEN the failure is the terminal outcome`() {
        viewModel.onOperationStarted()
        generatePasskey.setResult(Result.failure(IllegalStateException("generation failed")))

        viewModel.onItemSelectionConfirmed(createItem(), createRequest())
        viewModel.onUserCancelled()

        assertThat(finishedEvents().map { it.outcome }).containsExactly(PasskeyOperationOutcome.GenerationFailed)
        assertThat(finishedEvents().single().lastStage).isEqualTo(PasskeyLastStage.Generation)
    }

    @Test
    internal fun `WHEN a retry succeeds and the screen closes THEN the old failure is not reported`() {
        viewModel.onOperationStarted()
        generatePasskey.setResult(Result.failure(IllegalStateException("generation failed")))
        viewModel.onItemSelectionConfirmed(createItem(), createRequest())

        generatePasskey.setResult(Result.success(createGeneratedPasskey()))
        viewModel.onItemSelectionConfirmed(createItem(), createRequest())
        viewModel.onUserCancelled()

        assertThat(finishedEvents().single().outcome).isEqualTo(PasskeyOperationOutcome.UserCancelled)
        assertThat(finishedEvents().single().storageState).isEqualTo(PasskeyStorageState.Stored)
    }

    @Test
    internal fun `WHEN storage fails THEN the terminal does not claim the passkey was not stored`() {
        viewModel.onOperationStarted()
        generatePasskey.setResult(Result.success(createGeneratedPasskey()))
        storePasskey.failure = IllegalStateException("storage failed")

        viewModel.onItemSelectionConfirmed(createItem(), createRequest())
        assertThat(finishedEvents()).isEmpty()
        viewModel.onUserCancelled()

        assertThat(finishedEvents().single().outcome).isEqualTo(PasskeyOperationOutcome.StorageFailed)
        assertThat(finishedEvents().single().storageState).isEqualTo(PasskeyStorageState.Unknown)
    }

    private fun finishedEvents(): List<PasskeyOperationFinished> =
        telemetryManager.getMemory().filterIsInstance<PasskeyOperationFinished>()

    private fun createItem(): ItemUiModel = ItemUiModel(
        id = ItemId(id = "item-id"),
        shareId = ShareId(id = "share-id"),
        userId = UserId("user-id"),
        contents = ItemContents.Note(title = "item-title", note = "item-note", customFields = emptyList()),
        createTime = Clock.System.now(),
        state = 0,
        modificationTime = Clock.System.now(),
        lastAutofillTime = null,
        isPinned = false,
        pinTime = null,
        revision = 0,
        shareCount = 0,
        shareType = ShareType.Vault
    )

    private fun createRequest(): PasskeyCredentialCreationRequest = PasskeyCredentialCreationRequest(
        data = CreatePasskeyRequestData(
            rpId = "example.com",
            rpName = "Example",
            userName = "user",
            userDisplayName = "User"
        ),
        requestJson = "{}",
        requestOrigin = PasskeyOrigin.Web("https://example.com")
    )

    private fun createGeneratedPasskey(): GeneratedPasskey = GeneratedPasskey(
        passkey = Passkey(
            id = PasskeyId("passkey-id"),
            domain = "example.com",
            rpId = "example.com",
            rpName = "Example",
            userName = "user",
            userDisplayName = "User",
            userId = ByteArrayWrapper(byteArrayOf(1, 2, 3)),
            note = "",
            createTime = Clock.System.now(),
            contents = ByteArrayWrapper(byteArrayOf(7, 8, 9)),
            userHandle = null,
            credentialId = ByteArrayWrapper(byteArrayOf(4, 5, 6)),
            creationData = null
        ),
        response = "{}"
    )

    private class FakeStorePasskey : StorePasskey {
        var failure: Exception? = null

        override suspend fun invoke(
            userId: UserId,
            shareId: ShareId,
            itemId: ItemId,
            passkey: Passkey
        ) {
            failure?.let { throw it }
        }
    }
}
