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

package proton.android.pass.data.impl.usecases

import android.content.Context
import androidx.datastore.core.DataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import me.proton.android.pass.preferences.BooleanPrefProto
import proton.android.pass.appconfig.fakes.FakeAppConfig
import proton.android.pass.common.fakes.FakeAppDispatchers
import proton.android.pass.data.api.usecases.ReconcileAppLockResult
import proton.android.pass.data.fakes.usecases.FakeClearPin
import proton.android.pass.data.impl.local.AppLockTypeRecord
import proton.android.pass.data.impl.local.LocalAppLockTypeDataSourceImpl
import proton.android.pass.preferences.AppLockState
import proton.android.pass.preferences.AppLockTimePreference
import proton.android.pass.preferences.AppLockTypePreference
import proton.android.pass.preferences.FakeInternalSettingsRepository
import proton.android.pass.preferences.InMemoryPreferencesImpl
import proton.android.pass.preferences.UserPreferenceMigration
import proton.android.pass.preferences.UserPreferences
import proton.android.pass.preferences.UserPreferencesRepositoryImpl
import proton.android.pass.preferences.UserPreferencesSerializer
import java.io.File
import kotlin.test.assertEquals

/**
 * Runs the real durable store file and the real proto DataStore (with MIGRATION_1) through
 * Password -> Biometrics -> Password and then simulated relaunches (new DataStore over the same
 * file, fresh in-memory preferences, new use-case instances), to check that a password only lock
 * is never turned back into Biometrics.
 */
@RunWith(AndroidJUnit4::class)
class AppLockRelaunchTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dispatchers = FakeAppDispatchers()
    private val protoFile = File(context.cacheDir, "app_lock_relaunch_test.pb")
    private val lockFile = File(context.noBackupFilesDir, "app_lock_state")

    private var scope: CoroutineScope? = null

    /** One "process lifetime": everything is rebuilt, only the two files persist. */
    private inner class Launch {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { this@AppLockRelaunchTest.scope = it }
        val prefs = UserPreferencesRepositoryImpl(
            dataStore = DataStoreFactory.create(
                serializer = UserPreferencesSerializer,
                migrations = listOf(UserPreferenceMigration.MIGRATION_1),
                scope = scope
            ) { protoFile },
            inMemoryPreferences = InMemoryPreferencesImpl(),
            appConfig = FakeAppConfig(),
            appDispatchers = dispatchers
        )
        val dataSource = LocalAppLockTypeDataSourceImpl(context, dispatchers)
        val setType = SetAppLockTypeImpl(dataSource, prefs, FakeClearPin())
        val setPasswordOnly = SetPasswordOnlyLockImpl(dataSource, prefs, FakeClearPin())
        val reconcile = ReconcileAppLockImpl(dataSource, prefs, FakeInternalSettingsRepository())

        // DataStore frees its file only once its scope has completed, so wait for that before the
        // next "process" opens the same file.
        suspend fun kill() {
            scope.coroutineContext[Job]?.cancelAndJoin()
        }
    }

    @Before
    fun setUp() = cleanUp()

    @After
    fun tearDown() = cleanUp()

    private fun cleanUp() {
        scope?.cancel()
        protoFile.delete()
        lockFile.delete()
    }

    private fun launch() = Launch()

    @Test
    fun biometrics_back_to_password_survives_relaunch() = runBlocking {
        // Org-enforced lock: password only, one minute.
        launch().run {
            prefs.setAppLockTimePreference(AppLockTimePreference.InOneMinute)
            setPasswordOnly().getOrThrow()
            assertEquals(ReconcileAppLockResult.Ok, reconcile())

            setType(AppLockTypePreference.Biometrics).getOrThrow()
            setPasswordOnly().getOrThrow()
            kill()
        }

        launch().run {
            val result = reconcile()
            assertEquals(ReconcileAppLockResult.Ok, result)
            assertEquals(AppLockTypeRecord.Absent, dataSource.read())
            assertEquals(AppLockTypePreference.None, prefs.getAppLockTypePreference().first())
            assertEquals(AppLockState.Enabled, prefs.getAppLockState().first())
            kill()
        }
    }

    @Test
    fun password_only_survives_relaunch_without_ever_using_biometrics() = runBlocking {
        launch().run {
            setPasswordOnly().getOrThrow()
            kill()
        }

        launch().run {
            assertEquals(ReconcileAppLockResult.Ok, reconcile())
            assertEquals(AppLockTypePreference.None, prefs.getAppLockTypePreference().first())
            assertEquals(AppLockState.Enabled, prefs.getAppLockState().first())
            kill()
        }
    }

    // Autofill, autosave and Credential Manager start the process without running reconcile, so
    // the proto itself must survive every DataStore open.
    @Test
    fun password_only_is_not_flipped_by_the_migration_on_later_opens() = runBlocking {
        launch().run {
            setPasswordOnly().getOrThrow()
            kill()
        }

        repeat(2) {
            launch().run {
                assertEquals(AppLockTypePreference.None, prefs.getAppLockTypePreference().first())
                assertEquals(AppLockState.Enabled, prefs.getAppLockState().first())
                kill()
            }
        }
    }

    @Test
    fun password_only_saved_by_an_older_build_stays_password_only_after_upgrade() = runBlocking {
        protoFile.outputStream().use {
            UserPreferences.newBuilder()
                .setBiometricLock(BooleanPrefProto.BOOLEAN_PREFERENCE_TRUE)
                .build()
                .writeTo(it)
        }

        repeat(2) {
            launch().run {
                assertEquals(AppLockTypePreference.None, prefs.getAppLockTypePreference().first())
                assertEquals(AppLockState.Enabled, prefs.getAppLockState().first())
                kill()
            }
        }
    }

    @Test
    fun biometrics_only_survives_relaunch_as_control() = runBlocking {
        launch().run {
            prefs.setAppLockTimePreference(AppLockTimePreference.InOneMinute)
            setPasswordOnly().getOrThrow()
            setType(AppLockTypePreference.Biometrics).getOrThrow()
            kill()
        }

        launch().run {
            assertEquals(ReconcileAppLockResult.Ok, reconcile())
            assertEquals(AppLockTypePreference.Biometrics, prefs.getAppLockTypePreference().first())
            kill()
        }
    }
}
