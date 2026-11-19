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

package proton.android.pass.features.item.details.detail.presentation.handlers

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.common.api.None
import proton.android.pass.commonrust.fakes.passwords.strengths.FakePasswordStrengthCalculator
import proton.android.pass.commonuimodels.api.attachments.AttachmentsState
import proton.android.pass.commonuimodels.api.items.DetailEvent
import proton.android.pass.commonuimodels.api.items.ItemDetailState
import proton.android.pass.crypto.fakes.context.FakeEncryptionContextProvider
import proton.android.pass.data.api.repositories.CompromisedPasswordItem
import proton.android.pass.data.fakes.usecases.FakeCanDisplayTotp
import proton.android.pass.data.fakes.usecases.FakeGetItemByAliasEmail
import proton.android.pass.data.fakes.usecases.FakeGetItemById
import proton.android.pass.data.fakes.usecases.FakeGetUserPlan
import proton.android.pass.data.fakes.usecases.FakeObserveUserAccessData
import proton.android.pass.data.fakes.usecases.compromisedpassword.FakeObserveCompromisedPasswords
import proton.android.pass.data.fakes.usecases.folders.FakeGetFolderHierarchy
import proton.android.pass.data.fakes.usecases.items.FakeUpdateItemFlag
import proton.android.pass.domain.Item
import proton.android.pass.domain.Plan
import proton.android.pass.domain.PlanType
import proton.android.pass.domain.Share
import proton.android.pass.domain.features.FeatureAccess
import proton.android.pass.notifications.fakes.FakeSnackbarDispatcher
import proton.android.pass.preferences.FakeFeatureFlagsPreferenceRepository
import proton.android.pass.preferences.FakePreferenceRepository
import proton.android.pass.securitycenter.fakes.passwords.FakeDuplicatedPasswordChecker
import proton.android.pass.securitycenter.fakes.passwords.FakeInsecurePasswordChecker
import proton.android.pass.securitycenter.fakes.passwords.FakeMissing2faChecker
import proton.android.pass.telemetry.fakes.FakeTelemetryManager
import proton.android.pass.test.MainDispatcherRule
import proton.android.pass.test.domain.ItemTestFactory
import proton.android.pass.test.domain.ShareTestFactory
import proton.android.pass.test.domain.UserAccessDataTestFactory
import proton.android.pass.test.domain.plans.PlanTestFactory
import proton.android.pass.totp.fakes.FakeObserveTotpFromUri

internal class LoginItemDetailsHandlerObserverImplTest {

    @get:Rule
    val dispatcherRule = MainDispatcherRule()

    private lateinit var getUserPlan: FakeGetUserPlan

    private lateinit var observeUserAccessData: FakeObserveUserAccessData

    private lateinit var observeCompromisedPasswords: FakeObserveCompromisedPasswords

    private lateinit var getItemById: FakeGetItemById

    private lateinit var handler: LoginItemDetailsHandlerObserverImpl

    private val item: Item = ItemTestFactory.createLogin()

    private val share: Share = ShareTestFactory.Item.create()

    @Before
    fun setup() {
        getUserPlan = FakeGetUserPlan()
        observeUserAccessData = FakeObserveUserAccessData()
        observeCompromisedPasswords = FakeObserveCompromisedPasswords()
        getItemById = FakeGetItemById().apply { emit(Result.success(item)) }
        observeCompromisedPasswords.emit(
            listOf(CompromisedPasswordItem(shareId = item.shareId, itemId = item.id))
        )
        handler = LoginItemDetailsHandlerObserverImpl(
            encryptionContextProvider = FakeEncryptionContextProvider(),
            observeTotpFromUri = FakeObserveTotpFromUri(),
            getFolderHierarchy = FakeGetFolderHierarchy(),
            canDisplayTotp = FakeCanDisplayTotp(),
            featureFlagsPreferencesRepository = FakeFeatureFlagsPreferenceRepository(),
            userPreferencesRepository = FakePreferenceRepository(),
            passwordStrengthCalculator = FakePasswordStrengthCalculator(),
            insecurePasswordChecker = FakeInsecurePasswordChecker(),
            observeCompromisedPasswords = observeCompromisedPasswords,
            duplicatedPasswordChecker = FakeDuplicatedPasswordChecker(),
            missingTfaChecker = FakeMissing2faChecker(),
            telemetryManager = FakeTelemetryManager(),
            getItemByAliasEmail = FakeGetItemByAliasEmail(),
            getItemById = getItemById,
            getUserPlan = getUserPlan,
            observeUserAccessData = observeUserAccessData,
            updateItemFlag = FakeUpdateItemFlag(),
            snackbarDispatcher = FakeSnackbarDispatcher()
        )
    }

    @Test
    fun `Basic with monitorCompromisedPasswords off does not show the compromised status`() = runTest {
        getUserPlan.setResult(Result.success(PlanTestFactory.basic()))
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(monitorCompromisedPasswords = false))

        assertThat(compromisedStatus()).isFalse()
    }

    @Test
    fun `Basic with monitorCompromisedPasswords on shows the compromised status`() = runTest {
        getUserPlan.setResult(Result.success(PlanTestFactory.basic()))
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(monitorCompromisedPasswords = true))

        assertThat(compromisedStatus()).isTrue()
    }

    @Test
    fun `Basic without access data does not show the compromised status`() = runTest {
        getUserPlan.setResult(Result.success(PlanTestFactory.basic()))
        observeUserAccessData.sendValue(null)

        assertThat(compromisedStatus()).isFalse()
    }

    @Test
    fun `Free plan does not show the compromised status even with the flag on`() = runTest {
        getUserPlan.setResult(Result.success(freePlan()))
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(monitorCompromisedPasswords = true))

        assertThat(compromisedStatus()).isFalse()
    }

    private suspend fun compromisedStatus(): Boolean {
        var isCompromised = false
        handler.observe(
            share = share,
            item = item,
            attachmentsState = AttachmentsState(
                draftAttachmentsList = emptyList(),
                attachmentsList = emptyList(),
                loadingAttachments = emptySet(),
                needsUpgrade = None,
                access = FeatureAccess.Allowed
            ),
            savedStateEntries = emptyMap(),
            detailEvent = DetailEvent.Idle
        ).test {
            val state = awaitItem() as ItemDetailState.Login
            isCompromised = state.loginMonitorState.isPasswordCompromised
            cancelAndIgnoreRemainingEvents()
        }
        return isCompromised
    }

    private fun freePlan(): Plan = PlanTestFactory.create(planType = PlanType.Free("free", "Proton Free"))
}
