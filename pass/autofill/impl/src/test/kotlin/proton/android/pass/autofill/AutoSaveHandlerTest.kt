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

package proton.android.pass.autofill

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import proton.android.pass.autofill.entities.SaveInformation
import proton.android.pass.autofill.entities.SaveItemType

class AutoSaveHandlerTest {

    @Test
    fun `trims leading space from username`() {
        val result = AutoSaveHandler.buildSaveInformation(
            username = " user@example.com",
            password = "hunter2"
        )

        assertThat(result).isEqualTo(
            SaveInformation(SaveItemType.Login(identity = "user@example.com", password = "hunter2"))
        )
    }

    @Test
    fun `trims surrounding whitespace from username`() {
        val result = AutoSaveHandler.buildSaveInformation(
            username = "  user@example.com ",
            password = "hunter2"
        )

        assertThat(result).isEqualTo(
            SaveInformation(SaveItemType.Login(identity = "user@example.com", password = "hunter2"))
        )
    }

    @Test
    fun `keeps leading, inner and trailing spaces in password`() {
        val result = AutoSaveHandler.buildSaveInformation(
            username = "user",
            password = " pass word "
        )

        assertThat(result).isEqualTo(
            SaveInformation(SaveItemType.Login(identity = "user", password = " pass word "))
        )
    }

    @Test
    fun `saves only username when password is blank after trimming`() {
        val result = AutoSaveHandler.buildSaveInformation(username = " user", password = "   ")

        assertThat(result).isEqualTo(SaveInformation(SaveItemType.Username("user")))
    }

    @Test
    fun `saves only password when username is blank`() {
        val result = AutoSaveHandler.buildSaveInformation(username = " ", password = " hunter2")

        assertThat(result).isEqualTo(SaveInformation(SaveItemType.Password(" hunter2")))
    }

    @Test
    fun `ignores masked password`() {
        val result = AutoSaveHandler.buildSaveInformation(username = " user", password = "••••••")

        assertThat(result).isEqualTo(SaveInformation(SaveItemType.Username("user")))
    }

    @Test
    fun `returns null when both values are blank`() {
        assertThat(AutoSaveHandler.buildSaveInformation(username = " ", password = "  ")).isNull()
    }
}
