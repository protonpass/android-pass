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

package proton.android.pass.features.itemcreate.common

import androidx.compose.foundation.text.input.insert
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.features.itemcreate.login.PASSWORD_CONCEALED_LENGTH

internal class PasswordFieldSyncTest {

    private val encrypted = "encrypted"

    @Test
    fun `second character typed before the mode change is applied is kept`() {
        val sync = PasswordFieldSync(UIHiddenState.Empty(encrypted), 0)
        sync.consumeProgrammatic("")

        sync.textFieldState.edit { insert(length, "a") }
        val firstEmission = sync.textFieldState.text.toString()
        val forwardedToViewModel = !sync.consumeProgrammatic(firstEmission)
        sync.textFieldState.edit { insert(length, "b") }

        sync.applyExternal(UIHiddenState.Revealed(encrypted, firstEmission), 0)

        assertThat(forwardedToViewModel).isTrue()
        assertThat(sync.textFieldState.text.toString()).isEqualTo("ab")
    }

    @Test
    fun `external revision change replaces what the user typed`() {
        val sync = PasswordFieldSync(UIHiddenState.Empty(encrypted), 0)
        sync.consumeProgrammatic("")
        sync.textFieldState.edit { insert(length, "ab") }

        sync.applyExternal(UIHiddenState.Revealed(encrypted, "generated"), 1)

        assertThat(sync.textFieldState.text.toString()).isEqualTo("generated")
    }

    @Test
    fun `revealing a concealed password shows its clear text`() {
        val sync = PasswordFieldSync(UIHiddenState.Concealed(encrypted), 0)
        sync.consumeProgrammatic("x".repeat(PASSWORD_CONCEALED_LENGTH))

        sync.applyExternal(UIHiddenState.Revealed(encrypted, "secret"), 0)

        assertThat(sync.textFieldState.text.toString()).isEqualTo("secret")
    }

    @Test
    fun `concealing a revealed password masks its text`() {
        val sync = PasswordFieldSync(UIHiddenState.Revealed(encrypted, "secret"), 0)
        sync.consumeProgrammatic("secret")

        sync.applyExternal(UIHiddenState.Concealed(encrypted), 0)

        assertThat(sync.textFieldState.text.toString()).isEqualTo("x".repeat(PASSWORD_CONCEALED_LENGTH))
    }

    @Test
    fun `typing after the mode change is applied is kept`() {
        val sync = PasswordFieldSync(UIHiddenState.Empty(encrypted), 0)
        sync.consumeProgrammatic("")

        sync.textFieldState.edit { insert(length, "a") }
        sync.consumeProgrammatic("a")
        sync.applyExternal(UIHiddenState.Revealed(encrypted, "a"), 0)
        sync.textFieldState.edit { insert(length, "b") }

        assertThat(sync.textFieldState.text.toString()).isEqualTo("ab")
    }
}
