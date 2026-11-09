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

package proton.android.pass.features.itemcreate.custom.createupdate.presentation

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.clipboard.fakes.FakeClipboardManager
import proton.android.pass.common.api.PasswordStrength
import proton.android.pass.common.fakes.FakeAppDispatchers
import proton.android.pass.commonpresentation.fakes.attachments.FakeAttachmentHandler
import proton.android.pass.commonrust.fakes.FakePasswordScorer
import proton.android.pass.commonrust.fakes.FakeSshKeyGenerator
import proton.android.pass.commonui.fakes.FakeSavedStateHandleProvider
import proton.android.pass.commonuimodels.api.passwords.PasswordChecksUiState
import proton.android.pass.crypto.fakes.context.FakeEncryptionContext
import proton.android.pass.crypto.fakes.context.FakeEncryptionContextProvider
import proton.android.pass.data.fakes.repositories.FakePendingAttachmentLinkRepository
import proton.android.pass.data.fakes.usecases.FakeCanPerformPaidAction
import proton.android.pass.data.fakes.usecases.FakeGetItemById
import proton.android.pass.data.fakes.usecases.FakeObserveItemById
import proton.android.pass.data.fakes.usecases.FakeGetPrimaryUserId
import proton.android.pass.data.fakes.usecases.FakeUpdateItem
import proton.android.pass.data.fakes.usecases.attachments.FakeLinkAttachmentsToItem
import proton.android.pass.data.fakes.usecases.attachments.FakeRenameAttachments
import proton.android.pass.data.fakes.usecases.shares.FakeObserveShare
import proton.android.pass.domain.WifiSecurityType
import proton.android.pass.features.itemcreate.common.CustomFieldDraftRepositoryImpl
import proton.android.pass.features.itemcreate.common.UIHiddenState
import proton.android.pass.features.itemcreate.common.customfields.CustomFieldHandlerImpl
import proton.android.pass.features.itemcreate.common.formprocessor.CustomItemFormProcessor
import proton.android.pass.features.itemcreate.common.formprocessor.UICustomFieldContentFormProcessor
import proton.android.pass.features.itemcreate.common.formprocessor.UISectionContentFormProcessor
import proton.android.pass.navigation.api.CommonNavArgId
import proton.android.pass.navigation.api.CommonOptionalNavArgId
import proton.android.pass.notifications.fakes.FakeSnackbarDispatcher
import proton.android.pass.preferences.FakeFeatureFlagsPreferenceRepository
import proton.android.pass.preferences.FakeInternalSettingsRepository
import proton.android.pass.preferences.FakePreferenceRepository
import proton.android.pass.telemetry.fakes.FakeTelemetryManager
import proton.android.pass.test.MainDispatcherRule
import proton.android.pass.totp.fakes.FakeTotpManager

class UpdateCustomItemViewModelTest {

    @get:Rule
    val dispatcherRule = MainDispatcherRule()

    private lateinit var instance: UpdateCustomItemViewModel

    @Before
    fun setUp() {
        instance = UpdateCustomItemViewModel(
            getItemById = FakeGetItemById(),
            updateItem = FakeUpdateItem(),
            telemetryManager = FakeTelemetryManager(),
            getPrimaryUserId = FakeGetPrimaryUserId(),
            snackbarDispatcher = FakeSnackbarDispatcher(),
            encryptionContextProvider = FakeEncryptionContextProvider(),
            attachmentsHandler = FakeAttachmentHandler(),
            renameAttachments = FakeRenameAttachments(),
            pendingAttachmentLinkRepository = FakePendingAttachmentLinkRepository(),
            customFieldHandler = CustomFieldHandlerImpl(FakeTotpManager(), FakeEncryptionContextProvider()),
            customItemFormProcessor = CustomItemFormProcessor(
                customFieldFormProcessor = UICustomFieldContentFormProcessor(FakeTotpManager()),
                sectionFormProcessor = UISectionContentFormProcessor(
                    UICustomFieldContentFormProcessor(FakeTotpManager())
                )
            ),
            canPerformPaidAction = FakeCanPerformPaidAction().apply { setResult(true) },
            linkAttachmentsToItem = FakeLinkAttachmentsToItem(),
            userPreferencesRepository = FakePreferenceRepository(),
            customFieldDraftRepository = CustomFieldDraftRepositoryImpl(),
            clipboardManager = FakeClipboardManager(),
            appDispatchers = FakeAppDispatchers(),
            savedStateHandleProvider = FakeSavedStateHandleProvider().apply {
                get()[CommonOptionalNavArgId.ShareId.key] = SHARE_ID
                get()[CommonNavArgId.ItemId.key] = ITEM_ID
            },
            observeShare = FakeObserveShare(),
            observeItemById = FakeObserveItemById(),
            sshKeyGenerator = FakeSshKeyGenerator(),
            passwordScorer = FakePasswordScorer(),
            featureFlagsPreferencesRepository = FakeFeatureFlagsPreferenceRepository(),
            settingsRepository = FakeInternalSettingsRepository()
        )
        instance.itemFormState = wifiFormState()
    }

    @Test
    fun `whitespace only wifi password is revealed with the spaces as clear text`() = runTest {
        instance.processIntent(BaseCustomItemCommonIntent.OnPasswordChanged("   "))

        assertThat(wifiPassword()).isEqualTo(
            UIHiddenState.Revealed(
                encrypted = FakeEncryptionContext.encrypt("   "),
                clearText = "   "
            )
        )
    }

    @Test
    fun `empty wifi password is empty`() = runTest {
        instance.processIntent(BaseCustomItemCommonIntent.OnPasswordChanged("abc"))
        instance.processIntent(BaseCustomItemCommonIntent.OnPasswordChanged(""))

        assertThat(wifiPassword()).isEqualTo(
            UIHiddenState.Empty(encrypted = FakeEncryptionContext.encrypt(""))
        )
    }

    @Test
    fun `non blank wifi password is revealed`() = runTest {
        instance.processIntent(BaseCustomItemCommonIntent.OnPasswordChanged("abc"))

        assertThat(wifiPassword()).isEqualTo(
            UIHiddenState.Revealed(
                encrypted = FakeEncryptionContext.encrypt("abc"),
                clearText = "abc"
            )
        )
    }

    private fun wifiPassword(): UIHiddenState =
        (instance.itemFormState.itemStaticFields as ItemStaticFields.WifiNetwork).password

    private fun wifiFormState(): ItemFormState = ItemFormState.EMPTY.copy(
        itemStaticFields = ItemStaticFields.WifiNetwork(
            ssid = "",
            password = UIHiddenState.Empty(FakeEncryptionContext.encrypt("")),
            passwordStrength = PasswordStrength.None,
            passwordChecks = PasswordChecksUiState.Initial,
            wifiSecurityType = WifiSecurityType.Unknown
        )
    )

    private companion object {
        const val SHARE_ID = "share-id"
        const val ITEM_ID = "item-id"
    }
}
