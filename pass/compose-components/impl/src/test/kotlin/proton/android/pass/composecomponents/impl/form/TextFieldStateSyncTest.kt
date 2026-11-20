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

package proton.android.pass.composecomponents.impl.form

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.text.TextRange
import com.google.common.truth.Truth.assertThat
import org.junit.Test

internal class TextFieldStateSyncTest {

    @Test
    fun `external value replaces the text`() {
        val sync = TextFieldStateSync("ab")

        sync.applyExternal("title")

        assertThat(sync.textFieldState.text.toString()).isEqualTo("title")
    }

    @Test
    fun `external value is not forwarded back as typed input`() {
        val sync = TextFieldStateSync("")
        sync.shouldForward("")

        sync.applyExternal("foo")

        assertThat(sync.shouldForward("foo")).isFalse()
        assertThat(sync.shouldForward("foob")).isTrue()
    }

    @Test
    fun `initial text is not forwarded as typed input`() {
        val sync = TextFieldStateSync("ab")

        assertThat(sync.shouldForward("ab")).isFalse()
    }

    @Test
    fun `typed text is forwarded`() {
        val sync = TextFieldStateSync("")
        sync.shouldForward("")

        sync.textFieldState.setTextAndPlaceCursorAtEnd("abc")

        assertThat(sync.shouldForward("abc")).isTrue()
    }

    @Test
    fun `stale echo does not overwrite text typed after it`() {
        val sync = TextFieldStateSync("")
        sync.textFieldState.setTextAndPlaceCursorAtEnd("ab")
        sync.shouldForward("ab")
        sync.textFieldState.setTextAndPlaceCursorAtEnd("abc")
        sync.shouldForward("abc")

        sync.applyExternal("ab")

        assertThat(sync.textFieldState.text.toString()).isEqualTo("abc")
    }

    @Test
    fun `value that is not an echo overwrites the typed text`() {
        val sync = TextFieldStateSync("")
        sync.textFieldState.setTextAndPlaceCursorAtEnd("ab")
        sync.shouldForward("ab")

        sync.applyExternal("loaded")

        assertThat(sync.textFieldState.text.toString()).isEqualTo("loaded")
    }

    @Test
    fun `settle resyncs the text to the latest value`() {
        val sync = TextFieldStateSync("")
        sync.textFieldState.setTextAndPlaceCursorAtEnd("ab")
        sync.shouldForward("ab")

        sync.settle("sanitised")

        assertThat(sync.textFieldState.text.toString()).isEqualTo("sanitised")
    }

    @Test
    fun `matching value keeps the cursor where it is`() {
        val sync = TextFieldStateSync("abc")
        sync.textFieldState.edit { selection = TextRange(1) }

        sync.applyExternal("abc")

        assertThat(sync.textFieldState.selection.start).isEqualTo(1)
    }
}
