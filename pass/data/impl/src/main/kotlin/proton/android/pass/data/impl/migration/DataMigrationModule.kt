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

package proton.android.pass.data.impl.migration

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import proton.android.pass.data.impl.migration.itemhaspasskey.ItemHasPasskeyMigrator
import proton.android.pass.data.impl.migration.itemhaspasskey.ItemHasPasskeyMigratorImpl
import proton.android.pass.data.impl.migration.itemhastotp.ItemHasTotpMigrator
import proton.android.pass.data.impl.migration.itemhastotp.ItemHasTotpMigratorImpl
import proton.android.pass.data.impl.migration.useraccessrefresh.RefreshUserAccessMigrator
import proton.android.pass.data.impl.migration.useraccessrefresh.RefreshUserAccessMigratorImpl

@Module
@InstallIn(SingletonComponent::class)
abstract class DataMigrationModule {

    @Binds
    abstract fun bindScheduler(impl: DataMigrationSchedulerImpl): DataMigrationScheduler

    @Binds
    abstract fun bindDataMigrator(impl: DataMigratorImpl): DataMigrator

    @Binds
    abstract fun bindItemHasTotpMigrator(impl: ItemHasTotpMigratorImpl): ItemHasTotpMigrator

    @Binds
    abstract fun bindItemHasPasskeyMigrator(impl: ItemHasPasskeyMigratorImpl): ItemHasPasskeyMigrator

    @Binds
    abstract fun bindRefreshUserAccessMigrator(impl: RefreshUserAccessMigratorImpl): RefreshUserAccessMigrator
}
