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

package proton.android.pass.features.itemcreate.alias

import com.google.common.truth.Truth.assertThat
import org.junit.Test

internal class AliasPrefixSanitiserTest {

    @Test
    fun `sanitizePrefix strips spaces and line breaks and lowercases`() {
        assertThat(AliasUtils.sanitizePrefix("Ab C\nD")).isEqualTo("abcd")
    }

    @Test
    fun `sanitizePrefix truncates to the maximum prefix length`() {
        val input = "a".repeat(AliasItemFormState.MAX_PREFIX_LENGTH + 10)

        assertThat(AliasUtils.sanitizePrefix(input)).hasLength(AliasItemFormState.MAX_PREFIX_LENGTH)
    }
}
