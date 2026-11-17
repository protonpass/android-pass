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

package proton.android.pass.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LoginIconWebsitesTest {

    @Test
    fun `exact only url is returned when urls is empty`() {
        val result = resolveIconWebsites(
            urls = emptyList(),
            autofillUrls = listOf(AutofillUrl("account.google.com", AutofillUrlMode.Exact))
        )

        assertThat(result).containsExactly("account.google.com")
    }

    @Test
    fun `pattern and regular expression urls are excluded`() {
        val result = resolveIconWebsites(
            urls = emptyList(),
            autofillUrls = listOf(
                AutofillUrl("*.google.com", AutofillUrlMode.Pattern),
                AutofillUrl(".*google.*", AutofillUrlMode.RegularExpression),
                AutofillUrl("account.google.com", AutofillUrlMode.Exact)
            )
        )

        assertThat(result).containsExactly("account.google.com")
    }

    @Test
    fun `start with and exact path urls are kept in order`() {
        val result = resolveIconWebsites(
            urls = emptyList(),
            autofillUrls = listOf(
                AutofillUrl("a.com", AutofillUrlMode.StartWith),
                AutofillUrl("c.com/login", AutofillUrlMode.ExactPath)
            )
        )

        assertThat(result).containsExactly("a.com", "c.com/login").inOrder()
    }

    @Test
    fun `never autofill urls are excluded`() {
        val result = resolveIconWebsites(
            urls = listOf("a.com"),
            autofillUrls = listOf(
                AutofillUrl("b.com", AutofillUrlMode.Never),
                AutofillUrl("c.com", AutofillUrlMode.Exact)
            )
        )

        assertThat(result).containsExactly("c.com", "a.com").inOrder()
    }

    @Test
    fun `legacy item with empty autofill urls uses urls`() {
        val result = resolveIconWebsites(
            urls = listOf("a.com", "b.com"),
            autofillUrls = emptyList()
        )

        assertThat(result).containsExactly("a.com", "b.com").inOrder()
    }

    @Test
    fun `urls missing from autofill urls are appended after them`() {
        val result = resolveIconWebsites(
            urls = listOf("a.com", "b.com"),
            autofillUrls = listOf(
                AutofillUrl("b.com", AutofillUrlMode.Exact),
                AutofillUrl("c.com", AutofillUrlMode.Exact)
            )
        )

        assertThat(result).containsExactly("b.com", "c.com", "a.com").inOrder()
    }

    @Test
    fun `only unusable autofill urls still use urls`() {
        val result = resolveIconWebsites(
            urls = listOf("a.com"),
            autofillUrls = listOf(AutofillUrl("*.a.com", AutofillUrlMode.Pattern))
        )

        assertThat(result).containsExactly("a.com")
    }

    @Test
    fun `duplicates are removed`() {
        val result = resolveIconWebsites(
            urls = emptyList(),
            autofillUrls = listOf(
                AutofillUrl("a.com", AutofillUrlMode.Default),
                AutofillUrl("a.com", AutofillUrlMode.Exact)
            )
        )

        assertThat(result).containsExactly("a.com")
    }

    @Test
    fun `never autofill url also listed in urls is excluded`() {
        val result = resolveIconWebsites(
            urls = listOf("b.com"),
            autofillUrls = listOf(AutofillUrl("b.com", AutofillUrlMode.Never))
        )

        assertThat(result).isEmpty()
    }
}
