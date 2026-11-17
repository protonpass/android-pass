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

private val NON_HOST_MODES = setOf(
    AutofillUrlMode.Pattern,
    AutofillUrlMode.RegularExpression,
    AutofillUrlMode.Never
)

fun resolveIconWebsites(urls: List<String>, autofillUrls: List<AutofillUrl>): List<String> {
    val fromAutofillUrls = autofillUrls
        .filter { it.mode !in NON_HOST_MODES && it.url.isNotBlank() }
        .map { it.url }
    val neverUrls = autofillUrls
        .filter { it.mode == AutofillUrlMode.Never }
        .map { it.url }
        .toSet()
    return (fromAutofillUrls + urls.filterNot { it in neverUrls }).distinct()
}

val ItemType.Login.iconWebsites: List<String>
    get() = resolveIconWebsites(websites, autofillUrls)

val ItemContents.Login.iconWebsites: List<String>
    get() = resolveIconWebsites(urls, autofillUrls)
