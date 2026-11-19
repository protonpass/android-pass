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

package proton.android.pass.data.impl.usecases.breaches

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import proton.android.pass.common.fakes.FakeAppDispatchers
import proton.android.pass.data.api.usecases.ItemTypeFilter
import proton.android.pass.data.fakes.repositories.FakeUserAccessDataRepository
import proton.android.pass.data.fakes.usecases.FakeGetReadyAccounts
import proton.android.pass.data.fakes.usecases.FakeGetUserPlan
import proton.android.pass.data.fakes.usecases.FakeObserveAllShares
import proton.android.pass.data.fakes.usecases.FakeObserveItems
import proton.android.pass.data.fakes.usecases.compromisedpassword.FakeObserveCompromisedPasswords
import proton.android.pass.data.fakes.usecases.compromisedpassword.FakeRefreshCompromisedPasswords
import proton.android.pass.data.impl.fakes.FakeRemoteOrganizationReportDataSource
import proton.android.pass.data.impl.usecases.breach.SendUserMonitorCredentialsReportImpl
import proton.android.pass.domain.ItemFlag
import proton.android.pass.domain.ItemState
import proton.android.pass.domain.PlanType
import proton.android.pass.domain.ShareSelection
import proton.android.pass.domain.UserId
import proton.android.pass.securitycenter.fakes.passwords.FakeInsecurePasswordChecker
import proton.android.pass.securitycenter.fakes.passwords.FakeMissing2faChecker
import proton.android.pass.securitycenter.fakes.passwords.FakeRepeatedPasswordChecker
import proton.android.pass.test.domain.AccountTestFactory
import proton.android.pass.test.domain.ItemTestFactory
import proton.android.pass.test.domain.UserAccessDataTestFactory

internal class SendUserMonitorCredentialsReportImplTest {

    private val firstUser = UserId("first-user")
    private val secondUser = UserId("second-user")

    private lateinit var getReadyAccounts: FakeGetReadyAccounts
    private lateinit var userAccessDataRepository: FakeUserAccessDataRepository
    private lateinit var getUserPlan: FakeGetUserPlan
    private lateinit var remoteDataSource: FakeRemoteOrganizationReportDataSource
    private lateinit var observeItems: FakeObserveItems
    private lateinit var instance: SendUserMonitorCredentialsReportImpl

    @Before
    fun setUp() {
        getReadyAccounts = FakeGetReadyAccounts()
        userAccessDataRepository = FakeUserAccessDataRepository()
        getUserPlan = FakeGetUserPlan()
        remoteDataSource = FakeRemoteOrganizationReportDataSource()
        observeItems = FakeObserveItems().apply { emitValue(emptyList()) }
        val observeAllShares = FakeObserveAllShares().apply { sendResult(Result.success(emptyList())) }

        instance = SendUserMonitorCredentialsReportImpl(
            getReadyAccounts = getReadyAccounts,
            userAccessDataRepository = userAccessDataRepository,
            getUserPlan = getUserPlan,
            remoteOrganizationReportDataSource = remoteDataSource,
            repeatedPasswordChecker = FakeRepeatedPasswordChecker(),
            insecurePasswordChecker = FakeInsecurePasswordChecker(),
            missing2faChecker = FakeMissing2faChecker(),
            refreshCompromisedPasswords = FakeRefreshCompromisedPasswords(),
            observeCompromisedPasswords = FakeObserveCompromisedPasswords(),
            observeItems = observeItems,
            observeAllShares = observeAllShares,
            dispatchers = FakeAppDispatchers()
        )
    }

    @Test
    fun `sends the report when organization user reports are enabled`() = runTest {
        getReadyAccounts.setResult(listOf(AccountTestFactory.create(firstUser)))
        userAccessDataRepository.sendValue(
            firstUser,
            UserAccessDataTestFactory.create(organizationUserReports = true)
        )

        instance()

        assertThat(remoteDataSource.sentReports.map { it.first }).containsExactly(firstUser)
    }

    @Test
    fun `does not send the report when organization user reports are disabled`() = runTest {
        getReadyAccounts.setResult(listOf(AccountTestFactory.create(firstUser)))
        userAccessDataRepository.sendValue(
            firstUser,
            UserAccessDataTestFactory.create(organizationUserReports = false)
        )

        instance()

        assertThat(remoteDataSource.sentReports).isEmpty()
    }

    @Test
    fun `falls back to the business plan when the flag is missing and the user is on a business plan`() = runTest {
        getReadyAccounts.setResult(listOf(AccountTestFactory.create(firstUser)))
        getUserPlan.setResult(Result.success(businessPlan()), firstUser)
        userAccessDataRepository.sendValue(
            firstUser,
            UserAccessDataTestFactory.create(organizationUserReports = null)
        )

        instance()

        assertThat(remoteDataSource.sentReports.map { it.first }).containsExactly(firstUser)
    }

    @Test
    fun `falls back to the business plan when the flag is missing and the user is not on a business plan`() = runTest {
        getReadyAccounts.setResult(listOf(AccountTestFactory.create(firstUser)))
        userAccessDataRepository.sendValue(
            firstUser,
            UserAccessDataTestFactory.create(organizationUserReports = null)
        )

        instance()

        assertThat(remoteDataSource.sentReports).isEmpty()
    }

    @Test
    fun `an explicit flag takes precedence over the business plan`() = runTest {
        getReadyAccounts.setResult(listOf(AccountTestFactory.create(firstUser)))
        getUserPlan.setResult(Result.success(businessPlan()), firstUser)
        userAccessDataRepository.sendValue(
            firstUser,
            UserAccessDataTestFactory.create(organizationUserReports = false)
        )

        instance()

        assertThat(remoteDataSource.sentReports).isEmpty()
    }

    @Test
    fun `does not send the report when there is no access data`() = runTest {
        getReadyAccounts.setResult(listOf(AccountTestFactory.create(firstUser)))
        userAccessDataRepository.sendValue(firstUser, null)

        instance()

        assertThat(remoteDataSource.sentReports).isEmpty()
    }

    @Test
    fun `only sends the report for accounts with organization user reports enabled`() = runTest {
        getReadyAccounts.setResult(
            listOf(AccountTestFactory.create(firstUser), AccountTestFactory.create(secondUser))
        )
        userAccessDataRepository.sendValue(
            firstUser,
            UserAccessDataTestFactory.create(organizationUserReports = false)
        )
        userAccessDataRepository.sendValue(
            secondUser,
            UserAccessDataTestFactory.create(organizationUserReports = true)
        )

        instance()

        assertThat(remoteDataSource.sentReports.map { it.first }).containsExactly(secondUser)
    }

    @Test
    fun `reports the number of items excluded from health checks`() = runTest {
        getReadyAccounts.setResult(listOf(AccountTestFactory.create(firstUser)))
        userAccessDataRepository.sendValue(
            firstUser,
            UserAccessDataTestFactory.create(organizationUserReports = true)
        )
        observeItems.emit(
            FakeObserveItems.Params(
                selection = ShareSelection.Shares(emptyList()),
                itemState = ItemState.Active,
                filter = ItemTypeFilter.Logins,
                userId = firstUser,
                itemFlags = mapOf(ItemFlag.SkipHealthCheck to true)
            ),
            listOf(ItemTestFactory.createLogin(), ItemTestFactory.createLogin())
        )

        instance()

        assertThat(remoteDataSource.sentReports.single().second.excludedItems).isEqualTo(2)
    }

    private fun businessPlan() = FakeGetUserPlan.DEFAULT_PLAN.copy(
        planType = PlanType.Paid.Business("business", "Business")
    )
}
