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

package proton.android.pass.data.impl.di

import android.content.ContentResolver
import android.content.Context
import proton.android.pass.data.impl.repositories.AttachmentsFilesDirProvider
import proton.android.pass.data.impl.repositories.LegacyAttachmentsDirProvider
import proton.android.pass.files.api.FilesDirectories
import java.io.File
import dagger.Binds
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import me.proton.core.account.data.db.AccountDatabase
import me.proton.core.auth.data.db.AuthDatabase
import me.proton.core.challenge.data.db.ChallengeDatabase
import me.proton.core.eventmanager.data.db.EventMetadataDatabase
import me.proton.core.featureflag.data.db.FeatureFlagDatabase
import me.proton.core.humanverification.data.db.HumanVerificationDatabase
import me.proton.core.key.data.db.KeySaltDatabase
import me.proton.core.key.data.db.PublicAddressDatabase
import me.proton.core.keytransparency.data.local.KeyTransparencyDatabase
import me.proton.core.notification.data.local.db.NotificationDatabase
import me.proton.core.observability.data.db.ObservabilityDatabase
import me.proton.core.payment.data.local.db.PaymentDatabase
import me.proton.core.push.data.local.db.PushDatabase
import me.proton.core.telemetry.data.db.TelemetryDatabase
import me.proton.core.user.data.db.AddressDatabase
import me.proton.core.user.data.db.UserDatabase
import me.proton.core.userrecovery.data.db.DeviceRecoveryDatabase
import me.proton.core.usersettings.data.db.OrganizationDatabase
import me.proton.core.usersettings.data.db.UserSettingsDatabase
import proton.android.pass.data.impl.db.AppDatabase
import proton.android.pass.data.impl.db.PassDatabase
import proton.android.pass.data.impl.migration.DataMigrator
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppDatabaseModule {
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context, dataMigrator: Lazy<DataMigrator>): AppDatabase =
        AppDatabase.buildDatabase(context) { dataMigrator.get().migrationNames }

    @Provides
    @Singleton
    fun provideContentResolver(@ApplicationContext context: Context): ContentResolver = context.contentResolver

    @Provides
    @Singleton
    fun provideLegacyAttachmentsDirProvider(@ApplicationContext context: Context): LegacyAttachmentsDirProvider =
        LegacyAttachmentsDirProvider {
            File(context.filesDir, FilesDirectories.Attachments.value)
        }

    @Provides
    @Singleton
    fun provideAttachmentsFilesDirProvider(@ApplicationContext context: Context): AttachmentsFilesDirProvider =
        AttachmentsFilesDirProvider { context.filesDir }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AppDatabaseBindsModule {
    @Binds
    abstract fun providePassDatabase(db: AppDatabase): PassDatabase

    @Binds
    abstract fun provideAccountDatabase(db: AppDatabase): AccountDatabase

    @Binds
    abstract fun provideUserDatabase(db: AppDatabase): UserDatabase

    @Binds
    abstract fun provideAddressDatabase(db: AppDatabase): AddressDatabase

    @Binds
    abstract fun provideKeySaltDatabase(db: AppDatabase): KeySaltDatabase

    @Binds
    abstract fun providePublicAddressDatabase(db: AppDatabase): PublicAddressDatabase

    @Binds
    abstract fun provideHumanVerificationDatabase(db: AppDatabase): HumanVerificationDatabase

    @Binds
    abstract fun provideUserSettingsDatabase(db: AppDatabase): UserSettingsDatabase

    @Binds
    abstract fun provideOrganizationDatabase(db: AppDatabase): OrganizationDatabase

    @Binds
    abstract fun provideEventMetadataDatabase(db: AppDatabase): EventMetadataDatabase

    @Binds
    abstract fun provideChallengeDatabase(db: AppDatabase): ChallengeDatabase

    @Binds
    abstract fun provideFeatureFlagDatabase(db: AppDatabase): FeatureFlagDatabase

    @Binds
    abstract fun providePaymentDatabase(db: AppDatabase): PaymentDatabase

    @Binds
    abstract fun provideObservabilityDatabase(db: AppDatabase): ObservabilityDatabase

    @Binds
    abstract fun provideKeyTransparencyDatabase(db: AppDatabase): KeyTransparencyDatabase

    @Binds
    abstract fun provideNotificationDatabase(appDatabase: AppDatabase): NotificationDatabase

    @Binds
    abstract fun providePushDatabase(appDatabase: AppDatabase): PushDatabase

    @Binds
    abstract fun provideTelemetryDatabase(appDatabase: AppDatabase): TelemetryDatabase

    @Binds
    abstract fun provideDeviceRecoveryDatabase(appDatabase: AppDatabase): DeviceRecoveryDatabase

    @Binds
    abstract fun provideAuthDatabase(appDatabase: AppDatabase): AuthDatabase
}
