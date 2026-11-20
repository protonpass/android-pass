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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd

internal class TextFieldStateSync(initial: String) {

    private val echoes = PendingTextEchoes()
    private var programmaticText: String? = initial

    val textFieldState = TextFieldState(initialText = initial)

    fun applyExternal(value: String) {
        if (echoes.acknowledge(value)) return
        writeProgrammatically(value)
    }

    fun settle(value: String) {
        echoes.clear()
        writeProgrammatically(value)
    }

    fun shouldForward(text: String): Boolean {
        val expected = programmaticText
        programmaticText = null
        if (expected == text) return false
        echoes.record(text)
        return true
    }

    private fun writeProgrammatically(value: String) {
        if (textFieldState.text.toString() == value) return
        programmaticText = value
        textFieldState.setTextAndPlaceCursorAtEnd(value)
    }
}
