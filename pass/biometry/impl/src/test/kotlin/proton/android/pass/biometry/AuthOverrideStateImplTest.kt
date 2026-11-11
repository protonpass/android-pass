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
import org.junit.Test

class AuthOverrideStateImplTest {

    private val elapsedTimeProvider = FakeElapsedTimeProvider()
    private val authOverrideState = AuthOverrideStateImpl(elapsedTimeProvider)

    @Test
    fun `override is inactive by default`() {
        assertThat(authOverrideState.isAuthOverrideActive()).isFalse()
        assertThat(authOverrideState.consumeExpiredAuthOverride()).isNull()
    }

    @Test
    fun `override is active immediately after being armed`() {
        authOverrideState.setAuthOverride(enabled = true)

        assertThat(authOverrideState.isAuthOverrideActive()).isTrue()
    }

    @Test
    fun `checking the override does not consume it`() {
        authOverrideState.setAuthOverride(enabled = true)

        assertThat(authOverrideState.isAuthOverrideActive()).isTrue()
        assertThat(authOverrideState.isAuthOverrideActive()).isTrue()
    }

    @Test
    fun `override stays active before the TTL elapses`() {
        authOverrideState.setAuthOverride(enabled = true)

        elapsedTimeProvider.currentMillis += 59_000L

        assertThat(authOverrideState.isAuthOverrideActive()).isTrue()
        assertThat(authOverrideState.consumeExpiredAuthOverride()).isNull()
    }

    @Test
    fun `override is inactive once the TTL elapses and reports when it was armed`() {
        elapsedTimeProvider.currentMillis = 1_000L
        authOverrideState.setAuthOverride(enabled = true)

        elapsedTimeProvider.currentMillis += 60_001L

        assertThat(authOverrideState.isAuthOverrideActive()).isFalse()
        assertThat(authOverrideState.consumeExpiredAuthOverride()).isEqualTo(1_000L)
    }

    @Test
    fun `expired override is reported only once`() {
        authOverrideState.setAuthOverride(enabled = true)
        elapsedTimeProvider.currentMillis += 60_001L

        assertThat(authOverrideState.consumeExpiredAuthOverride()).isEqualTo(0L)
        assertThat(authOverrideState.consumeExpiredAuthOverride()).isNull()
    }

    @Test
    fun `disabling an expired override keeps it reported as expired`() {
        authOverrideState.setAuthOverride(enabled = true)
        elapsedTimeProvider.currentMillis += 120_000L

        authOverrideState.setAuthOverride(enabled = false)

        assertThat(authOverrideState.isAuthOverrideActive()).isFalse()
        assertThat(authOverrideState.consumeExpiredAuthOverride()).isEqualTo(0L)
    }

    @Test
    fun `override becomes inactive once explicitly disabled within the TTL`() {
        authOverrideState.setAuthOverride(enabled = true)
        authOverrideState.setAuthOverride(enabled = false)

        assertThat(authOverrideState.isAuthOverrideActive()).isFalse()
        assertThat(authOverrideState.consumeExpiredAuthOverride()).isNull()
    }
}
