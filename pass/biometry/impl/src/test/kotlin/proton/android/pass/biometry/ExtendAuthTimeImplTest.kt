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

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test
import proton.android.pass.common.api.None
import proton.android.pass.common.api.some
import proton.android.pass.preferences.FakePreferenceRepository
import proton.android.pass.preferences.HasAuthenticated
import proton.android.pass.preferences.UserPreferencesRepository

class ExtendAuthTimeImplTest {

    private val elapsedTimeProvider = FakeElapsedTimeProvider()
    private val bootCountRetriever = FakeBootCountRetriever(bootCount = 7L)
    private val authTimeHolder = FakeBiometryAuthTimeHolder()
    private val preferences = FakePreferenceRepository()
    private val authOverrideState = AuthOverrideStateImpl(elapsedTimeProvider)

    private val extendAuthTime = ExtendAuthTimeImpl(
        biometryAuthTimeHolder = authTimeHolder,
        bootCountRetriever = bootCountRetriever,
        elapsedTimeProvider = elapsedTimeProvider,
        userPreferencesRepository = preferences,
        authOverrideState = authOverrideState
    )

    private suspend fun hasAuthenticated() = preferences.getHasAuthenticated().first()

    private suspend fun storedAuthData() = authTimeHolder.getBiometryAuthData().first()

    @Test
    fun `invoke locks and stores the current time when no override is armed`() = runTest {
        elapsedTimeProvider.currentMillis = 5_000L

        extendAuthTime()

        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.NotAuthenticated)
        assertThat(storedAuthData()).isEqualTo(AuthData(5_000L.some(), 7L.some()))
    }

    @Test
    fun `invoke does nothing when the user is not authenticated`() = runTest {
        preferences.setHasAuthenticated(HasAuthenticated.NotAuthenticated)
        elapsedTimeProvider.currentMillis = 5_000L

        extendAuthTime()

        assertThat(storedAuthData()).isEqualTo(AuthData(None, None))
    }

    @Test
    fun `invoke keeps the session unlocked while the override is active`() = runTest {
        authOverrideState.setAuthOverride(enabled = true)
        elapsedTimeProvider.currentMillis = 30_000L

        extendAuthTime()

        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.Authenticated)
        assertThat(storedAuthData()).isEqualTo(AuthData(None, None))
    }

    @Test
    fun `invoke does not consume the active override so a repeated call is also skipped`() = runTest {
        authOverrideState.setAuthOverride(enabled = true)

        extendAuthTime()
        extendAuthTime()

        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.Authenticated)
        assertThat(authOverrideState.isAuthOverrideActive()).isTrue()
    }

    @Test
    fun `invoke locks using the arming time when the override already expired`() = runTest {
        elapsedTimeProvider.currentMillis = 1_000L
        authOverrideState.setAuthOverride(enabled = true)
        elapsedTimeProvider.currentMillis = 100_000L

        extendAuthTime()

        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.NotAuthenticated)
        assertThat(storedAuthData()).isEqualTo(AuthData(1_000L.some(), 7L.some()))
    }

    @Test
    fun `applyExpiredAuthOverride does nothing when no override was armed`() = runTest {
        extendAuthTime.applyExpiredAuthOverride()

        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.Authenticated)
        assertThat(storedAuthData()).isEqualTo(AuthData(None, None))
    }

    @Test
    fun `applyExpiredAuthOverride does nothing while the override is still within its TTL`() = runTest {
        authOverrideState.setAuthOverride(enabled = true)
        elapsedTimeProvider.currentMillis = 30_000L

        extendAuthTime.applyExpiredAuthOverride()

        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.Authenticated)
        assertThat(storedAuthData()).isEqualTo(AuthData(None, None))
        assertThat(authOverrideState.isAuthOverrideActive()).isTrue()
    }

    @Test
    fun `applyExpiredAuthOverride locks with the arming time once the TTL elapsed`() = runTest {
        elapsedTimeProvider.currentMillis = 2_000L
        authOverrideState.setAuthOverride(enabled = true)
        extendAuthTime()
        elapsedTimeProvider.currentMillis = 120_000L

        extendAuthTime.applyExpiredAuthOverride()

        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.NotAuthenticated)
        assertThat(storedAuthData()).isEqualTo(AuthData(2_000L.some(), 7L.some()))
    }

    @Test
    fun `applyExpiredAuthOverride locks when the picker result cleared the override after expiry`() = runTest {
        authOverrideState.setAuthOverride(enabled = true)
        elapsedTimeProvider.currentMillis = 120_000L
        authOverrideState.setAuthOverride(enabled = false)

        extendAuthTime.applyExpiredAuthOverride()

        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.NotAuthenticated)
        assertThat(storedAuthData()).isEqualTo(AuthData(0L.some(), 7L.some()))
    }

    @Test
    fun `applyExpiredAuthOverride applies the expiry only once`() = runTest {
        authOverrideState.setAuthOverride(enabled = true)
        elapsedTimeProvider.currentMillis = 120_000L

        extendAuthTime.applyExpiredAuthOverride()
        preferences.setHasAuthenticated(HasAuthenticated.Authenticated)
        authTimeHolder.storeBiometryAuthData(AuthData(None, None))
        extendAuthTime.applyExpiredAuthOverride()

        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.Authenticated)
        assertThat(storedAuthData()).isEqualTo(AuthData(None, None))
    }

    @Test
    fun `applyExpiredAuthOverride leaves an already locked session untouched`() = runTest {
        authOverrideState.setAuthOverride(enabled = true)
        elapsedTimeProvider.currentMillis = 120_000L
        preferences.setHasAuthenticated(HasAuthenticated.NotAuthenticated)

        extendAuthTime.applyExpiredAuthOverride()

        assertThat(storedAuthData()).isEqualTo(AuthData(None, None))
    }

    @Test
    fun `applyExpiredAuthOverride still locks when the caller is cancelled while reading the auth state`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val gatedExtendAuthTime = ExtendAuthTimeImpl(
            biometryAuthTimeHolder = authTimeHolder,
            bootCountRetriever = bootCountRetriever,
            elapsedTimeProvider = elapsedTimeProvider,
            userPreferencesRepository = GatedAuthPreferences(preferences, gate),
            authOverrideState = authOverrideState
        )
        elapsedTimeProvider.currentMillis = 3_000L
        authOverrideState.setAuthOverride(enabled = true)
        elapsedTimeProvider.currentMillis = 120_000L

        val caller = launch(start = CoroutineStart.UNDISPATCHED) {
            gatedExtendAuthTime.applyExpiredAuthOverride()
        }
        caller.cancel()
        gate.complete(Unit)
        caller.join()

        assertThat(hasAuthenticated()).isEqualTo(HasAuthenticated.NotAuthenticated)
        assertThat(storedAuthData()).isEqualTo(AuthData(3_000L.some(), 7L.some()))
    }

    private class GatedAuthPreferences(
        private val delegate: UserPreferencesRepository,
        private val gate: CompletableDeferred<Unit>
    ) : UserPreferencesRepository by delegate {
        override fun getHasAuthenticated(): Flow<HasAuthenticated> = flow {
            gate.await()
            emitAll(delegate.getHasAuthenticated())
        }
    }
}
