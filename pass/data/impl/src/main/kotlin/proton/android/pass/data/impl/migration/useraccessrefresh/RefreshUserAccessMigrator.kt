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

import proton.android.pass.data.api.usecases.GetReadyAccounts
import proton.android.pass.data.api.usecases.RefreshUserAccess
import proton.android.pass.data.impl.migration.Migrator
import proton.android.pass.log.api.PassLogger
import javax.inject.Inject
import javax.inject.Singleton

interface RefreshUserAccessMigrator : Migrator {
    override val migrationName: String
        get() = "refresh_user_access_v97"

    override val runsInTransaction: Boolean
        get() = false
}

@Singleton
class RefreshUserAccessMigratorImpl @Inject constructor(
    private val getReadyAccounts: GetReadyAccounts,
    private val refreshUserAccess: RefreshUserAccess
) : RefreshUserAccessMigrator {

    override suspend fun migrate() {
        getReadyAccounts().forEach { account ->
            PassLogger.i(TAG, "Refreshing user access data after upgrade")
            refreshUserAccess(account.userId)
        }
    }

    private companion object {
        private const val TAG = "RefreshUserAccessMigratorImpl"
    }
}
