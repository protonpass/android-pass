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

import com.google.common.truth.Truth.assertThat
import org.junit.Test

internal class PendingTextEchoesTest {

    private val echoes = PendingTextEchoes()

    @Test
    fun `echo of the last typed text is acknowledged`() {
        echoes.record("a")

        assertThat(echoes.acknowledge("a")).isTrue()
    }

    @Test
    fun `late echo of an older text keeps newer texts pending`() {
        echoes.record("a")
        echoes.record("ab")
        echoes.record("abc")

        assertThat(echoes.acknowledge("a")).isTrue()
        assertThat(echoes.acknowledge("ab")).isTrue()
        assertThat(echoes.acknowledge("abc")).isTrue()
    }

    @Test
    fun `skipped echo drops the older pending texts`() {
        echoes.record("a")
        echoes.record("ab")

        assertThat(echoes.acknowledge("ab")).isTrue()
        assertThat(echoes.acknowledge("a")).isFalse()
    }

    @Test
    fun `text that was never typed is not acknowledged`() {
        echoes.record("a")

        assertThat(echoes.acknowledge("")).isFalse()
    }

    @Test
    fun `unknown text clears the pending ones`() {
        echoes.record("a")
        echoes.record("ab")

        assertThat(echoes.acknowledge("")).isFalse()
        assertThat(echoes.acknowledge("ab")).isFalse()
    }

    @Test
    fun `clear forgets the pending texts`() {
        echoes.record("a")

        echoes.clear()

        assertThat(echoes.acknowledge("a")).isFalse()
    }
}
