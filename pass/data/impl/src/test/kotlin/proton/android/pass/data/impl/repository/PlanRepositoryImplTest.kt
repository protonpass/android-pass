/*
 * Copyright (c) 2023-2026 Proton AG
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
import kotlinx.datetime.Instant
import org.junit.Before
import org.junit.Test
import proton.android.pass.data.fakes.repositories.FakeUserAccessDataRepository
import proton.android.pass.data.impl.db.entities.PlanEntity
import proton.android.pass.data.impl.fakes.FakeLocalPlanDataSource
import proton.android.pass.data.impl.repositories.PlanRepositoryImpl
import proton.android.pass.data.impl.responses.AccessResponse
import proton.android.pass.data.impl.responses.MonitorResponse
import proton.android.pass.data.impl.responses.PlanResponse
import proton.android.pass.data.impl.responses.UserAccessResponse
import proton.android.pass.data.impl.responses.UserDataResponse
import proton.android.pass.domain.PlanLimit
import proton.android.pass.domain.PlanType
import proton.android.pass.domain.UserId
import proton.android.pass.test.FixedClock
import proton.android.pass.test.domain.UserAccessDataTestFactory
import proton.android.pass.test.domain.plans.PlanTestFactory

internal class PlanRepositoryImplTest {

    private lateinit var instance: PlanRepositoryImpl
    private lateinit var local: FakeLocalPlanDataSource
    private lateinit var clock: FixedClock
    private lateinit var userAccessDataRepository: FakeUserAccessDataRepository

    @Before
    fun setup() {
        local = FakeLocalPlanDataSource()
        clock = FixedClock(Clock.System.now())
        userAccessDataRepository = FakeUserAccessDataRepository()
        instance = PlanRepositoryImpl(
            localPlanDataSource = local,
            userAccessDataRepository = userAccessDataRepository
        )
    }

    @Test
    fun `refresh updates localUserAccessDataSource`() = runTest {
        local.emitPlan(planEntity(type = PlanType.PLAN_NAME_PLUS, trialEnd = null))


        val pendingInvites = 2
        val waitingNewUserInvites = 3
        val userAccessResponse = UserAccessResponse(
            code = 1000,
            accessResponse = AccessResponse(
                planResponse = PlanResponse(
                    type = "",
                    internalName = "",
                    displayName = "",
                    vaultLimit = null,
                    aliasLimit = null,
                    totpLimit = null,
                    hideUpgrade = false,
                    trialEnd = null,
                    manageAlias = false,
                    storageAllowed = false,
                    storageQuota = 100,
                    storageUsed = 1,
                    storageMaxFileSize = 1_048_576,
                    folderAllowed = false,
                    monitorReusedPasswords = true
                ),
                pendingInvites = pendingInvites,
                waitingNewUserInvites = waitingNewUserInvites,
                minVersionUpgrade = null,
                monitorResponse = MonitorResponse(
                    protonMonitorEnabled = false, aliasMonitorEnabled = false
                ),
                userData = UserDataResponse(
                    defaultShareID = "",
                    isAliasSyncEnabled = false,
                    pendingAliasToSync = 0
                )
            )
        )

        val access = userAccessResponse.accessResponse
        val planResponse = access.planResponse
        val monitor = access.monitorResponse
        val userData = access.userData
        userAccessDataRepository.sendValue(
            value = UserAccessDataTestFactory.create(
                pendingInvites = access.pendingInvites,
                waitingNewUserInvites = access.waitingNewUserInvites,
                needsUpdate = planResponse.hideUpgrade,
                protonMonitorEnabled = monitor.protonMonitorEnabled,
                aliasMonitorEnabled = monitor.aliasMonitorEnabled,
                minVersionUpgrade = access.minVersionUpgrade,
                isSimpleLoginSyncEnabled = userData.isAliasSyncEnabled,
                simpleLoginSyncDefaultShareId = userData.defaultShareID.orEmpty(),
                simpleLoginSyncPendingAliasCount = userData.pendingAliasToSync,
                canManageSimpleLoginAliases = planResponse.manageAlias,
                storageAllowed = planResponse.storageAllowed,
                storageQuota = planResponse.storageQuota,
                storageUsed = planResponse.storageUsed,
                storageMaxFileSize = planResponse.storageMaxFileSize,
                folderAllowed = planResponse.folderAllowed
            )
        )

        val plan = instance.observePlan(USER_ID).first()
        assertThat(plan?.planType).isInstanceOf(PlanType.Paid::class.java)

        val userAccessData = userAccessDataRepository.observe(USER_ID).first()
        assertThat(userAccessData).isNotNull()
        assertThat(userAccessData!!.pendingInvites).isEqualTo(pendingInvites)
        assertThat(userAccessData.waitingNewUserInvites).isEqualTo(waitingNewUserInvites)
    }

    @Test
    internal fun `GIVEN business plan WHEN observing plan THEN return business plan`() = runTest {
        val planType = "business"
        val expectedPlan = PlanType.Paid.Business(
            name = planType,
            displayName = planType
        )
        local.emitPlan(planEntity(type = planType, trialEnd = null))

        val plan = instance.observePlan(USER_ID).first()

        assertThat(plan?.planType).isEqualTo(expectedPlan)
    }

    @Test
    internal fun `GIVEN pass basic plan entity WHEN observing plan THEN map to plus type`() = runTest {
        local.emitPlan(
            PlanEntity(
                userId = USER_ID.id,
                type = PlanType.PLAN_NAME_PLUS,
                internalName = PlanTestFactory.BASIC_INTERNAL_NAME,
                displayName = PlanTestFactory.BASIC_DISPLAY_NAME,
                vaultLimit = 1,
                aliasLimit = 10,
                totpLimit = -1,
                updatedAt = 0,
                hideUpgrade = true,
                trialEnd = null
            )
        )

        val plan = instance.observePlan(USER_ID).first()

        assertThat(plan).isEqualTo(PlanTestFactory.basic())
        assertThat(plan?.planType).isInstanceOf(PlanType.Paid.Plus::class.java)
        assertThat(plan?.vaultLimit).isEqualTo(PlanLimit.Limited(1))
        assertThat(plan?.aliasLimit).isEqualTo(PlanLimit.Limited(10))
        assertThat(plan?.totpLimit).isEqualTo(PlanLimit.Unlimited)
    }

    private fun planEntity(type: String = PlanType.PLAN_NAME_FREE, trialEnd: Instant?) = PlanEntity(
        userId = USER_ID.id,
        type = type,
        internalName = type,
        displayName = type,
        vaultLimit = 1,
        aliasLimit = 1,
        totpLimit = 1,
        updatedAt = clock.now().epochSeconds,
        hideUpgrade = false,
        trialEnd = trialEnd?.epochSeconds
    )

    companion object {
        private val USER_ID = UserId("123")
    }

}
