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

package proton.android.pass.data.impl.usecases.capabilities

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import proton.android.pass.data.api.usecases.capabilities.CanShareShareStatus
import proton.android.pass.data.fakes.usecases.FakeGetShareById
import proton.android.pass.data.fakes.usecases.FakeGetUserPlan
import proton.android.pass.data.fakes.usecases.FakeObserveOrganizationSettings
import proton.android.pass.domain.Plan
import proton.android.pass.domain.PlanLimit
import proton.android.pass.domain.PlanType
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.ShareRole
import proton.android.pass.test.domain.ShareTestFactory

internal class CanShareShareImplTest {

    private lateinit var getShareById: FakeGetShareById
    private lateinit var getUserPlan: FakeGetUserPlan
    private lateinit var instance: CanShareShareImpl

    @Before
    fun setup() {
        getShareById = FakeGetShareById()
        getUserPlan = FakeGetUserPlan()
        instance = CanShareShareImpl(
            getShareById = getShareById,
            getUserPlan = getUserPlan,
            observeOrganizationSettings = FakeObserveOrganizationSettings()
        )
    }

    @Test
    fun `viewer on business plan cannot share vault`() = runTest {
        assertCannotShareForPermissions(role = ShareRole.Read, isOwner = false, plan = businessPlan())
    }

    @Test
    fun `editor on business plan cannot share vault`() = runTest {
        assertCannotShareForPermissions(role = ShareRole.Write, isOwner = false, plan = businessPlan())
    }

    @Test
    fun `viewer on free plan cannot share vault`() = runTest {
        assertCannotShareForPermissions(
            role = ShareRole.Read,
            isOwner = false,
            plan = FakeGetUserPlan.DEFAULT_PLAN
        )
    }

    @Test
    fun `viewer without remaining invites reports missing permissions`() = runTest {
        assertCannotShareForPermissions(
            role = ShareRole.Read,
            isOwner = false,
            plan = FakeGetUserPlan.DEFAULT_PLAN,
            maxMembers = 0
        )
    }

    @Test
    fun `admin on business plan can share vault`() = runTest {
        givenVault(role = ShareRole.Admin, isOwner = false, plan = businessPlan())

        val result = instance(SHARE_ID)

        assertThat(result).isInstanceOf(CanShareShareStatus.CanShare::class.java)
    }

    @Test
    fun `owner on free plan can share vault`() = runTest {
        givenVault(role = ShareRole.Admin, isOwner = true, plan = FakeGetUserPlan.DEFAULT_PLAN)

        val result = instance(SHARE_ID)

        assertThat(result).isInstanceOf(CanShareShareStatus.CanShare::class.java)
    }

    @Test
    fun `admin without remaining invites cannot share vault`() = runTest {
        givenVault(
            role = ShareRole.Admin,
            isOwner = false,
            plan = FakeGetUserPlan.DEFAULT_PLAN,
            maxMembers = 0
        )

        val result = instance(SHARE_ID)

        assertThat(result).isEqualTo(
            CanShareShareStatus.CannotShare(CanShareShareStatus.CannotShareReason.NotEnoughInvites)
        )
    }

    private suspend fun assertCannotShareForPermissions(
        role: ShareRole,
        isOwner: Boolean,
        plan: Plan,
        maxMembers: Int = DEFAULT_MAX_MEMBERS
    ) {
        givenVault(role, isOwner, plan, maxMembers)

        val result = instance(SHARE_ID)

        assertThat(result).isEqualTo(
            CanShareShareStatus.CannotShare(CanShareShareStatus.CannotShareReason.NotEnoughPermissions)
        )
    }

    private fun givenVault(
        role: ShareRole,
        isOwner: Boolean,
        plan: Plan,
        maxMembers: Int = DEFAULT_MAX_MEMBERS
    ) {
        getUserPlan.setResult(Result.success(plan))
        getShareById.setResult(
            Result.success(
                ShareTestFactory.Vault.create(
                    id = SHARE_ID.id,
                    shareRole = role,
                    isOwner = isOwner,
                    memberCount = 1,
                    pendingInvites = 0,
                    newUserInvitesReady = 0,
                    maxMembers = maxMembers
                )
            )
        )
    }

    private fun businessPlan() = FakeGetUserPlan.DEFAULT_PLAN.copy(
        planType = PlanType.Paid.Business("business", "Business"),
        vaultLimit = PlanLimit.Unlimited
    )

    private companion object {
        val SHARE_ID = ShareId("share-id")
        const val DEFAULT_MAX_MEMBERS = 10
    }
}
