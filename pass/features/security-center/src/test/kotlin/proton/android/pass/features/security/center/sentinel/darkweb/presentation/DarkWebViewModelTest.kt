/*
 * Copyright (c) 2024-2026 Proton AG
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

package proton.android.pass.features.security.center.sentinel.darkweb.presentation

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.composecomponents.impl.uievents.IsLoadingState
import proton.android.pass.data.api.usecases.breach.CustomEmailSuggestion
import proton.android.pass.data.fakes.usecases.FakeGetUserPlan
import proton.android.pass.data.fakes.usecases.FakeObserveUserAccessData
import proton.android.pass.data.fakes.usecases.breach.BreachCustomEmailTestFactory
import proton.android.pass.data.fakes.usecases.breach.FakeAddBreachCustomEmail
import proton.android.pass.data.fakes.usecases.breach.FakeObserveBreachAliasEmails
import proton.android.pass.data.fakes.usecases.breach.FakeObserveBreachCustomEmails
import proton.android.pass.data.fakes.usecases.breach.FakeObserveBreachProtonEmails
import proton.android.pass.data.fakes.usecases.breach.FakeObserveCustomEmailSuggestions
import proton.android.pass.data.fakes.usecases.breach.FakeObserveGlobalMonitorState
import proton.android.pass.domain.AddressId
import proton.android.pass.domain.CustomEmailLimit
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.PlanType
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.breach.AliasData
import proton.android.pass.domain.breach.AliasKeyId
import proton.android.pass.domain.breach.BreachEmail
import proton.android.pass.domain.breach.BreachEmailId
import proton.android.pass.domain.breach.BreachId
import proton.android.pass.domain.breach.BreachProtonEmail
import proton.android.pass.features.security.center.darkweb.presentation.CustomEmailUiState
import proton.android.pass.features.security.center.darkweb.presentation.CustomEmailUiStatus
import proton.android.pass.features.security.center.darkweb.presentation.DarkWebCustomEmailsState
import proton.android.pass.features.security.center.darkweb.presentation.DarkWebEmailBreachState
import proton.android.pass.features.security.center.darkweb.presentation.DarkWebEvent
import proton.android.pass.features.security.center.darkweb.presentation.DarkWebViewModel
import proton.android.pass.features.security.center.shared.presentation.EmailBreachUiState
import proton.android.pass.features.security.center.shared.ui.DateUtils
import proton.android.pass.notifications.fakes.FakeSnackbarDispatcher
import proton.android.pass.telemetry.fakes.FakeTelemetryManager
import proton.android.pass.test.MainDispatcherRule
import proton.android.pass.test.domain.UserAccessDataTestFactory
import proton.android.pass.test.domain.plans.PlanTestFactory

class DarkWebViewModelTest {

    @get:Rule
    val dispatcher = MainDispatcherRule()

    private lateinit var instance: DarkWebViewModel

    private lateinit var observeBreachProtonEmails: FakeObserveBreachProtonEmails
    private lateinit var observeBreachCustomEmails: FakeObserveBreachCustomEmails
    private lateinit var observeCustomEmailSuggestions: FakeObserveCustomEmailSuggestions
    private lateinit var observeGlobalMonitorState: FakeObserveGlobalMonitorState
    private lateinit var observeBreachAliasEmails: FakeObserveBreachAliasEmails
    private lateinit var observeUserAccessData: FakeObserveUserAccessData
    private lateinit var getUserPlan: FakeGetUserPlan
    private lateinit var addBreachCustomEmail: FakeAddBreachCustomEmail

    @Before
    fun setUp() {
        observeBreachProtonEmails = FakeObserveBreachProtonEmails()
        observeBreachCustomEmails = FakeObserveBreachCustomEmails()
        observeCustomEmailSuggestions = FakeObserveCustomEmailSuggestions()
        observeGlobalMonitorState = FakeObserveGlobalMonitorState()
        observeBreachAliasEmails = FakeObserveBreachAliasEmails()
        observeUserAccessData = FakeObserveUserAccessData().apply {
            sendValue(UserAccessDataTestFactory.create(monitorMaxCustomEmails = 10))
        }
        getUserPlan = FakeGetUserPlan().apply {
            setResult(Result.success(PlanTestFactory.basic()))
        }
        addBreachCustomEmail = FakeAddBreachCustomEmail()
        instance = DarkWebViewModel(
            observeBreachProtonEmails = observeBreachProtonEmails,
            observeBreachAliasEmails = observeBreachAliasEmails,
            observeBreachCustomEmails = observeBreachCustomEmails,
            observeCustomEmailSuggestions = observeCustomEmailSuggestions,
            observeGlobalMonitorState = observeGlobalMonitorState,
            observeUserAccessData = observeUserAccessData,
            getUserPlan = getUserPlan,
            telemetryManager = FakeTelemetryManager(),
            addBreachCustomEmail = addBreachCustomEmail,
            snackbarDispatcher = FakeSnackbarDispatcher()
        )
    }


    @Test
    fun `emits breach proton emails`() = runTest {
        val emails = listOf("email1", "email2").map {
            BreachProtonEmail(
                addressId = AddressId(it),
                email = it,
                breachCounter = 1,
                flags = 0,
                lastBreachTime = 0
            )
        }
        val breaches = emails.map { breachEmail ->
            EmailBreachUiState(
                id = BreachEmailId.Proton(
                    id = BreachId(breachEmail.email),
                    addressId = breachEmail.addressId
                ),
                email = breachEmail.email,
                count = breachEmail.breachCounter,
                breachDate = breachEmail.lastBreachTime?.let(DateUtils::formatDate)?.getOrNull(),
                isMonitored = true
            )
        }

        observeBreachProtonEmails.emit(emails)

        instance.state.test {
            val state = awaitItem()
            val expected = DarkWebEmailBreachState.Success(
                enabledMonitoring = true,
                emails = breaches.toPersistentList()
            )
            assertThat(state.protonEmailState).isEqualTo(expected)
        }
    }

    @Test
    fun `emits breach aliases`() = runTest {
        val now = Clock.System.now().toString()
        val email1 = "email1"
        val email2 = "email2"
        val emails = listOf(email1, email2).map {
            BreachEmail(
                emailId = BreachEmailId.Alias(BreachId(""), ShareId(it), ItemId(it)),
                email = it,
                severity = 1.0,
                name = it,
                createdAt = now,
                publishedAt = now,
                size = 2,
                passwordLastChars = null,
                exposedData = emptyList(),
                isResolved = false,
                actions = emptyList()
            )
        }
        val breaches = emails.map { breachEmail ->
            EmailBreachUiState(
                id = breachEmail.emailId,
                email = breachEmail.email,
                count = breachEmail.size!!.toInt(),
                breachDate = now.let(DateUtils::formatDate).getOrNull(),
                isMonitored = true
            )
        }
        val aliasKey1 = AliasKeyId(
            shareId = ShareId(email1),
            itemId = ItemId(email1),
            alias = email1
        )
        val aliasKey2 = AliasKeyId(
            shareId = ShareId(email2),
            itemId = ItemId(email2),
            alias = email2
        )
        val list = listOf(
            BreachEmail(
                emailId = BreachEmailId.Alias(
                    BreachId(""),
                    ShareId(email1),
                    ItemId(email1)
                ),
                email = email1,
                severity = 1.0,
                name = email1,
                createdAt = Clock.System.now().toString(),
                publishedAt = Clock.System.now().toString(),
                size = 2,
                passwordLastChars = null,
                exposedData = emptyList(),
                isResolved = false,
                actions = emptyList()
            ),
            BreachEmail(
                emailId = BreachEmailId.Alias(
                    BreachId(""),
                    ShareId(email2),
                    ItemId(email2)
                ),
                email = email2,
                severity = 1.0,
                name = email2,
                createdAt = Clock.System.now().toString(),
                publishedAt = Clock.System.now().toString(),
                size = 2,
                passwordLastChars = null,
                exposedData = emptyList(),
                isResolved = false,
                actions = emptyList()
            )
        )
        val map = mapOf(
            aliasKey1 to AliasData(list, true),
            aliasKey2 to AliasData(list, true)
        )
        observeBreachAliasEmails.emit(map)

        instance.state.test {
            val state = awaitItem()
            val expected = DarkWebEmailBreachState.Success(
                enabledMonitoring = true,
                emails = breaches.toPersistentList()
            )
            assertThat(state.aliasEmailState).isEqualTo(expected)
        }
    }

    @Test
    fun `emits breach custom emails`() = runTest {
        val emails = listOf("email1", "email2").map {
            CustomEmailSuggestion(
                email = it,
                usedInLoginsCount = 2
            )
        }

        val addedVerified = BreachCustomEmailTestFactory.random().copy(verified = true)
        val addedNotVerified = BreachCustomEmailTestFactory.random().copy(verified = false)
        val alreadyAdded = listOf(addedVerified, addedNotVerified)

        val expectedAlreadyAdded = listOf(
            CustomEmailUiState(
                email = addedVerified.email,
                status = CustomEmailUiStatus.Verified(
                    id = addedVerified.id,
                    breachesDetected = addedVerified.breachCount
                )
            ),
            CustomEmailUiState(
                email = addedNotVerified.email,
                status = CustomEmailUiStatus.Unverified(
                    id = addedNotVerified.id
                )
            )
        )


        val expectedSuggestions = emails.map { breachEmail ->
            CustomEmailUiState(
                email = breachEmail.email,
                status = CustomEmailUiStatus.Suggestion(
                    usedInLoginsCount = breachEmail.usedInLoginsCount,
                    isLoadingState = IsLoadingState.NotLoading
                )
            )
        }

        observeBreachCustomEmails.emit(alreadyAdded)
        observeCustomEmailSuggestions.emitResult(emails)

        instance.state.test {
            val state = awaitItem()
            val expected = DarkWebCustomEmailsState.Success(
                emails = expectedAlreadyAdded.toPersistentList(),
                suggestions = expectedSuggestions.toPersistentList()
            )
            assertThat(state.customEmailState).isEqualTo(expected)
        }
    }

    @Suppress("LongMethod")
    @Test
    fun `does not send duplicates for custom emails`() = runTest {
        // Test data
        val protonAddress1 = "some@proton.address1"
        val protonAddress2 = "some@proton.address2"
        val protonAddressesData = listOf(protonAddress1, protonAddress2)

        val aliasEmail1 = "some@alias.address1"
        val aliasEmail2 = "some@alias.address2"
        val aliasesData = listOf(aliasEmail1, aliasEmail2)

        val customEmail1 = "some@custom.address1"
        val customEmail2 = "some@custom.address2"
        val customEmail3 = "some@custom.address3"
        val customEmailsData = listOf(customEmail1, customEmail2, customEmail3)

        val suggestion1 = "some@suggestion.test1"
        val suggestion2 = "some@suggestion.test2"

        val aliasKey1 = AliasKeyId(
            shareId = ShareId(aliasEmail1),
            itemId = ItemId(aliasEmail1),
            alias = aliasEmail1
        )
        val aliasKey2 = AliasKeyId(
            shareId = ShareId(aliasEmail2),
            itemId = ItemId(aliasEmail2),
            alias = aliasEmail2
        )
        val list = listOf(
            BreachEmail(
                emailId = BreachEmailId.Alias(
                    BreachId(""),
                    ShareId(aliasEmail1),
                    ItemId(aliasEmail1)
                ),
                email = aliasEmail1,
                severity = 1.0,
                name = aliasEmail1,
                createdAt = Clock.System.now().toString(),
                publishedAt = Clock.System.now().toString(),
                size = 2,
                passwordLastChars = null,
                exposedData = emptyList(),
                isResolved = false,
                actions = emptyList()
            ),
            BreachEmail(
                emailId = BreachEmailId.Alias(
                    BreachId(""),
                    ShareId(aliasEmail2),
                    ItemId(aliasEmail2)
                ),
                email = aliasEmail2,
                severity = 1.0,
                name = aliasEmail2,
                createdAt = Clock.System.now().toString(),
                publishedAt = Clock.System.now().toString(),
                size = 2,
                passwordLastChars = null,
                exposedData = emptyList(),
                isResolved = false,
                actions = emptyList()
            )
        )
        val map = mapOf(
            aliasKey1 to AliasData(list, true),
            aliasKey2 to AliasData(list, true)
        )
        observeBreachAliasEmails.emit(map)

        // Setup proton addresses
        val protonAddressEmails = protonAddressesData.map {
            BreachProtonEmail(
                addressId = AddressId(it),
                email = it,
                breachCounter = 1,
                flags = 0,
                lastBreachTime = 0
            )
        }
        val protonAddressBreaches = protonAddressEmails.map { breachEmail ->
            EmailBreachUiState(
                id = BreachEmailId.Proton(
                    id = BreachId(breachEmail.email),
                    addressId = breachEmail.addressId
                ),
                email = breachEmail.email,
                count = breachEmail.breachCounter,
                breachDate = breachEmail.lastBreachTime?.let(DateUtils::formatDate)?.getOrNull(),
                isMonitored = true
            )
        }
        observeBreachProtonEmails.emit(protonAddressEmails)

        // Setup aliases
        val now = Clock.System.now().toString()
        val aliasEmails = aliasesData.map {
            BreachEmail(
                emailId = BreachEmailId.Alias(BreachId(""), ShareId(it), ItemId(it)),
                email = it,
                severity = 1.0,
                name = it,
                createdAt = now,
                publishedAt = now,
                size = 2,
                passwordLastChars = null,
                exposedData = emptyList(),
                isResolved = false,
                actions = emptyList()

            )
        }
        val aliasBreaches = aliasEmails.map { breachEmail ->
            EmailBreachUiState(
                id = breachEmail.emailId,
                email = breachEmail.email,
                count = breachEmail.size!!.toInt(),
                breachDate = now.let(DateUtils::formatDate).getOrNull(),
                isMonitored = true
            )
        }

        // Setup added custom emails
        val customEmailBreaches = customEmailsData.map {
            BreachCustomEmailTestFactory.random().copy(email = it, verified = true)
        }
        observeBreachCustomEmails.emit(customEmailBreaches)


        // Setup suggestions
        val suggestionUsedInLoginsCount = 2
        val suggestions = listOf(
            suggestion1,

            // Replicate this one 3 times to check dedup
            suggestion2,
            suggestion2,
            suggestion2,

            protonAddress1,
            aliasEmail1,
            customEmail1,
            customEmail2,
            customEmail3
        )
        val suggestionBreaches = suggestions.map {
            CustomEmailSuggestion(
                email = it,
                usedInLoginsCount = suggestionUsedInLoginsCount
            )
        }
        observeCustomEmailSuggestions.emitResult(suggestionBreaches)


        // Test
        val expectedProtonBreachState = DarkWebEmailBreachState.Success(
            enabledMonitoring = true,
            emails = protonAddressBreaches.toPersistentList()
        )
        val expectedProtonAliasState = DarkWebEmailBreachState.Success(
            enabledMonitoring = true,
            emails = aliasBreaches.toPersistentList()
        )

        val expectedCustomEmailsState = DarkWebCustomEmailsState.Success(
            emails = customEmailBreaches.map {
                CustomEmailUiState(
                    email = it.email,
                    status = CustomEmailUiStatus.Verified(
                        id = it.id,
                        breachesDetected = it.breachCount
                    )
                )
            }.toPersistentList(),

            // Only suggestion1 and suggestion2 should appear
            // The others are duplicated
            suggestions = listOf(suggestion1, suggestion2).map {
                CustomEmailUiState(
                    email = it,
                    status = CustomEmailUiStatus.Suggestion(
                        usedInLoginsCount = suggestionUsedInLoginsCount,
                        isLoadingState = IsLoadingState.NotLoading
                    )
                )
            }.toPersistentList()
        )
        instance.state.test {
            val state = awaitItem()

            assertThat(state.protonEmailState).isEqualTo(expectedProtonBreachState)
            assertThat(state.aliasEmailState).isEqualTo(expectedProtonAliasState)
            assertThat(state.customEmailState).isEqualTo(expectedCustomEmailsState)
        }

    }

    @Test
    fun `cannot add custom emails when the plan allows none`() = runTest {
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(monitorMaxCustomEmails = 0))

        instance.state.test {
            assertThat(awaitItem().canAddCustomEmails).isFalse()
        }
    }

    @Test
    fun `cannot add custom emails when there is no access data`() = runTest {
        observeUserAccessData.sendValue(null)

        instance.state.test {
            assertThat(awaitItem().canAddCustomEmails).isFalse()
        }
    }

    @Test
    fun `can add custom emails while below the plan limit`() = runTest {
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(monitorMaxCustomEmails = 3))
        observeBreachCustomEmails.emit(List(2) { BreachCustomEmailTestFactory.random() })

        instance.state.test {
            assertThat(awaitItem().canAddCustomEmails).isTrue()
        }
    }

    @Test
    fun `cannot add custom emails and shows no suggestions once the plan limit is reached`() = runTest {
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(monitorMaxCustomEmails = 3))
        observeBreachCustomEmails.emit(List(3) { BreachCustomEmailTestFactory.random() })
        observeCustomEmailSuggestions.emitResult(listOf(CustomEmailSuggestion("suggested", 1)))

        instance.state.test {
            val state = awaitItem()
            val customEmailState = state.customEmailState as DarkWebCustomEmailsState.Success
            assertThat(state.canAddCustomEmails).isFalse()
            assertThat(customEmailState.suggestions).isEmpty()
        }
    }

    @Test
    fun `the limit follows the plan rather than a fixed number`() = runTest {
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(monitorMaxCustomEmails = 15))
        observeBreachCustomEmails.emit(List(10) { BreachCustomEmailTestFactory.random() })

        instance.state.test {
            assertThat(awaitItem().canAddCustomEmails).isTrue()
        }
    }

    @Test
    fun `a lower plan limit takes effect when access data changes`() = runTest {
        observeBreachCustomEmails.emit(List(2) { BreachCustomEmailTestFactory.random() })

        instance.state.test {
            assertThat(awaitItem().canAddCustomEmails).isTrue()

            observeUserAccessData.sendValue(UserAccessDataTestFactory.create(monitorMaxCustomEmails = 2))

            assertThat(awaitItem().canAddCustomEmails).isFalse()
        }
    }

    @Test
    fun `a negative plan limit means unlimited custom emails`() = runTest {
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(monitorMaxCustomEmails = -1))
        observeBreachCustomEmails.emit(List(50) { BreachCustomEmailTestFactory.random() })

        instance.state.test {
            val state = awaitItem()
            assertThat(state.canAddCustomEmails).isTrue()
            assertThat(state.customEmailLimit).isEqualTo(CustomEmailLimit.Unlimited)
        }
    }

    @Test
    fun `a zero plan limit is exposed as limited to zero`() = runTest {
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(monitorMaxCustomEmails = 0))

        instance.state.test {
            assertThat(awaitItem().customEmailLimit).isEqualTo(CustomEmailLimit.Limited(0))
        }
    }

    @Test
    fun `adding a suggestion does nothing when custom emails cannot be added`() = runTest {
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(monitorMaxCustomEmails = 0))

        instance.state.test {
            assertThat(awaitItem().canAddCustomEmails).isFalse()

            instance.onAddSuggestion("suggested@example.com").join()

            assertThat(addBreachCustomEmail.addedEmails()).isEmpty()
            expectNoEvents()
        }
    }

    @Test
    fun `adding a suggestion adds the custom email when allowed`() = runTest {
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(monitorMaxCustomEmails = 3))

        instance.state.test {
            assertThat(awaitItem().canAddCustomEmails).isTrue()

            instance.onAddSuggestion("suggested@example.com").join()

            assertThat(addBreachCustomEmail.addedEmails()).containsExactly("suggested@example.com")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `emits no upsell event on paid plan with monitorDarkWeb`() = runTest {
        instance.state.test {
            assertThat(expectMostRecentItem().event).isEqualTo(DarkWebEvent.Idle)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `emits upsell event on paid plan without monitorDarkWeb`() = runTest {
        observeUserAccessData.sendValue(UserAccessDataTestFactory.create(monitorDarkWeb = false))

        instance.state.test {
            assertThat(expectMostRecentItem().event).isEqualTo(DarkWebEvent.OnUpsell)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `emits upsell event on free plan with monitorDarkWeb`() = runTest {
        getUserPlan.setResult(Result.success(PlanTestFactory.create(planType = PlanType.Free("free", "Proton Free"))))

        instance.state.test {
            assertThat(expectMostRecentItem().event).isEqualTo(DarkWebEvent.OnUpsell)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `emits upsell event when user access data is unavailable`() = runTest {
        observeUserAccessData.sendValue(null)

        instance.state.test {
            assertThat(expectMostRecentItem().event).isEqualTo(DarkWebEvent.OnUpsell)
            cancelAndIgnoreRemainingEvents()
        }
    }

}
