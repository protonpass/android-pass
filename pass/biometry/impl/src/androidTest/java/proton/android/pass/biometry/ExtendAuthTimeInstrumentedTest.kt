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

package proton.android.pass.biometry

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.datastore.core.DataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import proton.android.pass.appconfig.fakes.FakeAppConfig
import proton.android.pass.common.api.None
import proton.android.pass.common.api.some
import proton.android.pass.common.fakes.FakeAppDispatchers
import proton.android.pass.commonui.api.PassAppLifecycleProvider
import proton.android.pass.data.fakes.usecases.FakeObserveAnyAccountHasEnforcedLock
import proton.android.pass.preferences.AppLockState
import proton.android.pass.preferences.AppLockTimePreference
import proton.android.pass.preferences.HasAuthenticated
import proton.android.pass.preferences.InMemoryPreferencesImpl
import proton.android.pass.preferences.UserPreferencesRepositoryImpl
import proton.android.pass.preferences.UserPreferencesSerializer
import java.io.File

@RunWith(AndroidJUnit4::class)
class ExtendAuthTimeInstrumentedTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val protoFile = File(context.cacheDir, "extend_auth_time_test.pb")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val clock = TestElapsedTimeProvider()
    private val authTimeHolder = FakeBiometryAuthTimeHolder()
    private val preferences = UserPreferencesRepositoryImpl(
        dataStore = DataStoreFactory.create(serializer = UserPreferencesSerializer, scope = scope) { protoFile },
        inMemoryPreferences = InMemoryPreferencesImpl(),
        appConfig = FakeAppConfig(),
        appDispatchers = FakeAppDispatchers()
    )
    private val authOverrideState = AuthOverrideStateImpl(clock)
    private val extendAuthTime = ExtendAuthTimeImpl(
        biometryAuthTimeHolder = authTimeHolder,
        bootCountRetriever = TestBootCountRetriever(),
        elapsedTimeProvider = clock,
        userPreferencesRepository = preferences,
        authOverrideState = authOverrideState
    )

    private val needsBiometricAuth = NeedsBiometricAuthImpl(
        preferencesRepository = preferences,
        authTimeHolder = authTimeHolder,
        bootCountRetriever = TestBootCountRetriever(),
        elapsedTimeProvider = clock,
        observeAnyAccountHasEnforcedLock = FakeObserveAnyAccountHasEnforcedLock(),
        appLifecycleProvider = TestLifecycleProvider()
    )

    @Before
    fun setUp() {
        protoFile.delete()
    }

    @After
    fun tearDown() {
        scope.cancel()
        protoFile.delete()
    }

    private suspend fun hasAuthenticated() = preferences.getHasAuthenticated().first()

    @Test
    fun pickerStayLongerThanTtlLocksOnceOnReturn() = runBlocking {
        preferences.setHasAuthenticated(HasAuthenticated.Authenticated)
        clock.now = 1_000L
        authOverrideState.setAuthOverride(enabled = true)
        extendAuthTime()
        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.Authenticated)

        clock.now = 120_000L
        extendAuthTime.applyExpiredAuthOverride()

        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.NotAuthenticated)
        assertThat(authTimeHolder.getBiometryAuthData().first().authTime).isEqualTo(1_000L.some())

        preferences.setHasAuthenticated(HasAuthenticated.Authenticated)
        extendAuthTime.applyExpiredAuthOverride()
        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.Authenticated)
    }

    @Test
    fun pickerStayWithinTtlKeepsSessionUnlocked() = runBlocking {
        preferences.setHasAuthenticated(HasAuthenticated.Authenticated)
        clock.now = 1_000L
        authOverrideState.setAuthOverride(enabled = true)
        extendAuthTime()

        clock.now = 30_000L
        extendAuthTime.applyExpiredAuthOverride()

        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.Authenticated)
        assertThat(authTimeHolder.getBiometryAuthData().first().authTime).isEqualTo(None)
    }

    @Test
    fun resultDeliveredAfterTtlStillLocksOnReturn() = runBlocking {
        preferences.setHasAuthenticated(HasAuthenticated.Authenticated)
        clock.now = 1_000L
        authOverrideState.setAuthOverride(enabled = true)
        clock.now = 120_000L
        authOverrideState.setAuthOverride(enabled = false)

        extendAuthTime.applyExpiredAuthOverride()

        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.NotAuthenticated)
    }

    @Test
    fun immediatelyLockAfterLongPickerStayNeedsAuthOnReturn() = runBlocking {
        preferences.setAppLockState(AppLockState.Enabled)
        preferences.setAppLockTimePreference(AppLockTimePreference.Immediately)
        preferences.setHasAuthenticated(HasAuthenticated.Authenticated)
        clock.now = 1_000L
        authOverrideState.setAuthOverride(enabled = true)
        extendAuthTime()
        assertThat(needsBiometricAuth().first()).isFalse()

        clock.now = 120_000L
        extendAuthTime.applyExpiredAuthOverride()

        assertThat(needsBiometricAuth().first()).isTrue()
    }

    @Test
    fun immediatelyLockWithinTtlDoesNotNeedAuthOnReturn() = runBlocking {
        preferences.setAppLockState(AppLockState.Enabled)
        preferences.setAppLockTimePreference(AppLockTimePreference.Immediately)
        preferences.setHasAuthenticated(HasAuthenticated.Authenticated)
        clock.now = 1_000L
        authOverrideState.setAuthOverride(enabled = true)
        extendAuthTime()

        clock.now = 30_000L
        extendAuthTime.applyExpiredAuthOverride()

        assertThat(needsBiometricAuth().first()).isFalse()
    }

    @Test
    fun oneMinuteLockAfterLongPickerStayNeedsAuthOnReturn() = runBlocking {
        preferences.setAppLockState(AppLockState.Enabled)
        preferences.setAppLockTimePreference(AppLockTimePreference.InOneMinute)
        preferences.setHasAuthenticated(HasAuthenticated.Authenticated)
        clock.now = 1_000L
        authOverrideState.setAuthOverride(enabled = true)
        extendAuthTime()

        clock.now = 120_000L
        extendAuthTime.applyExpiredAuthOverride()

        assertThat(needsBiometricAuth().first()).isTrue()
    }

    private class TestLifecycleProvider : PassAppLifecycleProvider {
        override val lifecycle: Lifecycle = LifecycleRegistry.createUnsafe(
            object : LifecycleOwner {
                override val lifecycle: Lifecycle get() = this@TestLifecycleProvider.lifecycle
            }
        )
        override val state: StateFlow<PassAppLifecycleProvider.State> =
            MutableStateFlow(PassAppLifecycleProvider.State.Foreground)
    }

    private class TestElapsedTimeProvider : ElapsedTimeProvider {
        var now = 0L
        override fun getElapsedTime(): Long = now
    }

    private class TestBootCountRetriever : BootCountRetriever {
        override fun get(): Long = 7L
    }
}
