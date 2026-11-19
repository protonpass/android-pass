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

package proton.android.pass.data.impl.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import org.junit.Before
import org.junit.Test
import proton.android.pass.data.impl.fakes.FakeLocalPlanDataSource
import proton.android.pass.data.impl.fakes.FakeLocalUserAccessDataDataSource
import proton.android.pass.data.impl.fakes.FakePassDatabase
import proton.android.pass.data.impl.fakes.FakeRemoteUserAccessDataDataSource
import proton.android.pass.data.impl.repositories.UserAccessDataRepositoryImpl
import proton.android.pass.data.impl.responses.AccessResponse
import proton.android.pass.data.impl.responses.MonitorResponse
import proton.android.pass.data.impl.responses.PlanResponse
import proton.android.pass.data.impl.responses.UserAccessResponse
import proton.android.pass.data.impl.responses.UserDataResponse
import proton.android.pass.domain.UserId
import proton.android.pass.test.FixedClock
import proton.android.pass.test.domain.plans.PlanTestFactory

internal class UserAccessDataRepositoryImplTest {

    private lateinit var remote: FakeRemoteUserAccessDataDataSource
    private lateinit var localUserAccessData: FakeLocalUserAccessDataDataSource
    private lateinit var localPlan: FakeLocalPlanDataSource
    private lateinit var database: FakePassDatabase
    private lateinit var instance: UserAccessDataRepositoryImpl

    @Before
    fun setup() {
        remote = FakeRemoteUserAccessDataDataSource()
        database = FakePassDatabase()
        localUserAccessData = FakeLocalUserAccessDataDataSource(database)
        localPlan = FakeLocalPlanDataSource(database)
        instance = UserAccessDataRepositoryImpl(
            remoteUserAccessDataDataSource = remote,
            localUserAccessDataDataSource = localUserAccessData,
            localPlanDataSource = localPlan,
            database = database,
            clock = FixedClock(Clock.System.now())
        )
    }

    @Test
    fun `GIVEN a response WHEN refreshing THEN plan and access data are stored in one transaction`() = runTest {
        remote.setResponse(basicResponse())

        instance.refresh(USER_ID)

        assertThat(localPlan.wasStoredInTransaction).isTrue()
        assertThat(localUserAccessData.wasStoredInTransaction).isTrue()
        assertThat(database.isInTransaction).isFalse()
    }

    @Test
    fun `GIVEN pass basic response WHEN refreshing THEN store basic limits and monitor features off`() = runTest {
        remote.setResponse(basicResponse())

        instance.refresh(USER_ID)

        val plan = localPlan.lastStoredPlan
        assertThat(plan?.internalName).isEqualTo(PlanTestFactory.BASIC_INTERNAL_NAME)
        assertThat(plan?.vaultLimit).isEqualTo(1)
        assertThat(plan?.aliasLimit).isEqualTo(10)
        assertThat(plan?.hideUpgrade).isTrue()

        val access = instance.observe(USER_ID).first()
        assertThat(access?.monitorInactive2FA).isFalse()
        assertThat(access?.monitorDarkWeb).isFalse()
        assertThat(access?.monitorCompromisedPasswords).isFalse()
        assertThat(access?.monitorDeduplication).isFalse()
        assertThat(access?.monitorReusedPasswords).isTrue()
        assertThat(access?.storageAllowed).isFalse()
        assertThat(access?.folderAllowed).isFalse()
        assertThat(access?.b2bUpsell).isTrue()
        assertThat(access?.canManageSubscription).isTrue()
    }

    @Test
    fun `GIVEN organization flags and custom email limit WHEN refreshing THEN expose them in access data`() = runTest {
        remote.setResponse(
            basicResponse(
                monitorMaxCustomEmails = 7,
                organizationPolicies = true,
                organizationActivityLog = true,
                organizationUserReports = true
            )
        )

        instance.refresh(USER_ID)

        val access = instance.observe(USER_ID).first()
        assertThat(access?.monitorMaxCustomEmails).isEqualTo(7)
        assertThat(access?.organizationPolicies).isTrue()
        assertThat(access?.organizationActivityLog).isTrue()
        assertThat(access?.organizationUserReports).isTrue()
    }

    @Test
    fun `GIVEN pass basic response with sharing allowed WHEN refreshing THEN expose item sharing and public links`() =
        runTest {
            remote.setResponse(basicResponse(itemSharing = true, publicLinkCreationAllowed = true))

            instance.refresh(USER_ID)

            val access = instance.observe(USER_ID).first()
            assertThat(access?.itemSharing).isTrue()
            assertThat(access?.publicLinkCreationAllowed).isTrue()
        }

    @Test
    fun `GIVEN response with sharing disabled WHEN refreshing THEN expose them as disabled`() = runTest {
        remote.setResponse(basicResponse(itemSharing = false, publicLinkCreationAllowed = false))

        instance.refresh(USER_ID)

        val access = instance.observe(USER_ID).first()
        assertThat(access?.itemSharing).isFalse()
        assertThat(access?.publicLinkCreationAllowed).isFalse()
    }

    @Test
    fun `GIVEN response with plan features disabled WHEN refreshing THEN expose them as disabled`() = runTest {
        remote.setResponse(
            basicResponse(
                customFields = false,
                creditCardType = false,
                itemHistory = false,
                folderSharing = false
            )
        )

        instance.refresh(USER_ID)

        val access = instance.observe(USER_ID).first()
        assertThat(access?.customFields).isFalse()
        assertThat(access?.creditCardType).isFalse()
        assertThat(access?.itemHistory).isFalse()
        assertThat(access?.folderSharing).isFalse()
    }

    @Test
    fun `GIVEN response without organization fields WHEN refreshing THEN user reports flag is unknown`() = runTest {
        remote.setResponse(basicResponse())

        instance.refresh(USER_ID)

        val access = instance.observe(USER_ID).first()
        assertThat(access?.monitorMaxCustomEmails).isEqualTo(0)
        assertThat(access?.organizationPolicies).isFalse()
        assertThat(access?.organizationActivityLog).isFalse()
        assertThat(access?.organizationUserReports).isNull()
    }

    private fun basicResponse(
        monitorMaxCustomEmails: Int = 0,
        organizationPolicies: Boolean = false,
        organizationActivityLog: Boolean = false,
        organizationUserReports: Boolean? = null,
        itemSharing: Boolean = true,
        publicLinkCreationAllowed: Boolean = true,
        customFields: Boolean = true,
        creditCardType: Boolean = true,
        itemHistory: Boolean = true,
        folderSharing: Boolean = true
    ) = UserAccessResponse(
        code = 1000,
        accessResponse = AccessResponse(
            planResponse = PlanResponse(
                type = "plus",
                internalName = PlanTestFactory.BASIC_INTERNAL_NAME,
                displayName = PlanTestFactory.BASIC_DISPLAY_NAME,
                vaultLimit = 1,
                aliasLimit = 10,
                totpLimit = null,
                hideUpgrade = true,
                trialEnd = null,
                manageAlias = false,
                storageAllowed = false,
                storageQuota = 0,
                storageUsed = 0,
                storageMaxFileSize = 0,
                folderAllowed = false,
                b2bUpsell = true,
                manageSubscription = true,
                monitorInactive2FA = false,
                monitorDarkWeb = false,
                monitorCompromisedPasswords = false,
                monitorDeduplication = false,
                monitorReusedPasswords = true,
                monitorMaxCustomEmails = monitorMaxCustomEmails,
                organizationPolicies = organizationPolicies,
                organizationActivityLog = organizationActivityLog,
                organizationUserReports = organizationUserReports,
                itemSharing = itemSharing,
                publicLinkCreationAllowed = publicLinkCreationAllowed,
                customFields = customFields,
                creditCardType = creditCardType,
                itemHistory = itemHistory,
                folderSharing = folderSharing
            ),
            pendingInvites = 0,
            waitingNewUserInvites = 0,
            minVersionUpgrade = null,
            monitorResponse = MonitorResponse(protonMonitorEnabled = false, aliasMonitorEnabled = false),
            userData = UserDataResponse(
                defaultShareID = null,
                isAliasSyncEnabled = false,
                pendingAliasToSync = 0
            )
        )
    )

    private companion object {
        val USER_ID = UserId("123")
    }
}
