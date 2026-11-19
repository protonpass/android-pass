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

package proton.android.pass.data.impl.migration.useraccessrefresh

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import proton.android.pass.data.fakes.usecases.FakeGetReadyAccounts
import proton.android.pass.data.fakes.usecases.FakeRefreshUserAccess
import proton.android.pass.domain.UserId
import proton.android.pass.test.domain.AccountTestFactory
import java.io.IOException

internal class RefreshUserAccessMigratorImplTest {

    private val firstUser = UserId("first-user")
    private val secondUser = UserId("second-user")

    private lateinit var getReadyAccounts: FakeGetReadyAccounts
    private lateinit var refreshUserAccess: FakeRefreshUserAccess
    private lateinit var instance: RefreshUserAccessMigratorImpl

    @Before
    fun setUp() {
        getReadyAccounts = FakeGetReadyAccounts()
        refreshUserAccess = FakeRefreshUserAccess()
        instance = RefreshUserAccessMigratorImpl(
            getReadyAccounts = getReadyAccounts,
            refreshUserAccess = refreshUserAccess
        )
    }

    @Test
    fun `refreshes user access for every ready account`() = runTest {
        getReadyAccounts.setResult(
            listOf(AccountTestFactory.create(firstUser), AccountTestFactory.create(secondUser))
        )

        instance.migrate()

        assertThat(refreshUserAccess.invokedUserIds)
            .containsExactly(firstUser, secondUser)
    }

    @Test
    fun `does nothing when there are no ready accounts`() = runTest {
        getReadyAccounts.setResult(emptyList())

        instance.migrate()

        assertThat(refreshUserAccess.invocations).isEqualTo(0)
    }

    @Test
    fun `propagates a refresh failure so the migration is not marked as executed`() = runTest {
        getReadyAccounts.setResult(listOf(AccountTestFactory.create(firstUser)))
        refreshUserAccess.onInvoke = { throw IOException("offline") }

        val result = runCatching { instance.migrate() }

        assertThat(result.exceptionOrNull()).isInstanceOf(IOException::class.java)
        assertThat(refreshUserAccess.invokedUserIds).isEmpty()
    }
}
