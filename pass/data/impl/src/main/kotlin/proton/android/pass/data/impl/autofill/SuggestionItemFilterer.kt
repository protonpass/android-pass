/*
 * Copyright (c) 2023-2026 Proton AG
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

package proton.android.pass.data.impl.autofill

import proton.android.pass.data.api.url.HostInfo
import proton.android.pass.data.api.url.HostParser
import proton.android.pass.data.api.usecases.Suggestion
import proton.android.pass.domain.AutofillUrlMode
import proton.android.pass.domain.Item
import proton.android.pass.domain.ItemType
import proton.android.pass.log.api.PassLogger
import javax.inject.Inject

interface SuggestionItemFilterer {
    fun filter(items: List<Item>, suggestion: Suggestion): List<Item>
}

class SuggestionItemFiltererImpl @Inject constructor(
    private val hostParser: HostParser
) : SuggestionItemFilterer {

    override fun filter(items: List<Item>, suggestion: Suggestion): List<Item> {
        val parsedRequest = (suggestion as? Suggestion.Url)?.let { hostParser.parse(it.value).getOrNull() }
        return items.filter { item ->
            when (item.itemType) {
                is ItemType.Login -> isMatch(suggestion, item, parsedRequest)
                is ItemType.CreditCard -> true
                is ItemType.Identity -> true
                is ItemType.Alias,
                is ItemType.Note,
                is ItemType.Custom,
                is ItemType.WifiNetwork,
                is ItemType.SSHKey,
                ItemType.Password,
                ItemType.Unknown -> throw IllegalArgumentException("Unsupported item type")
            }
        }
    }

    private fun isMatch(
        suggestion: Suggestion,
        item: Item,
        parsedRequest: HostInfo?
    ): Boolean = when (suggestion) {
        is Suggestion.PackageName -> isPackageNameMatch(suggestion, item)
        is Suggestion.Url ->
            parsedRequest != null && isUrlMatch(parsedRequest, item.itemType as ItemType.Login)
    }

    private fun isPackageNameMatch(suggestion: Suggestion.PackageName, item: Item): Boolean =
        item.packageInfoSet.any { stored ->
            if (stored.packageName.value != suggestion.value) return@any false
            val hashMatches = stored.hashes.any { it in suggestion.hashes }
            if (!hashMatches) {
                PassLogger.i(
                    TAG,
                    "Package matched but no hash did: " +
                        "storedHashes=${stored.hashes.size}, liveHashes=${suggestion.hashes.size}"
                )
            }
            hashMatches
        }

    private fun isUrlMatch(parsedRequest: HostInfo, login: ItemType.Login): Boolean {
        if (login.autofillUrls.isEmpty()) {
            val parsedWebsites = login.websites.mapNotNull { hostParser.parse(it).getOrNull() }
            return isLegacyMatch(parsedRequest, parsedWebsites)
        }

        return login.autofillUrls.any { autofillUrl ->
            websiteMatchesRequest(parsedRequest, autofillUrl.url, autofillUrl.mode)
        }
    }

    private fun websiteMatchesRequest(
        parsedRequest: HostInfo,
        storedWebsite: String,
        mode: AutofillUrlMode
    ): Boolean {
        if (mode == AutofillUrlMode.Never || !mode.isSupported) return false
        val parsedStored = hostParser.parse(storedWebsite).getOrNull() ?: return false
        return hostMatches(parsedRequest, parsedStored, exactSubdomain = mode == AutofillUrlMode.Exact)
    }

    private fun hostMatches(
        request: HostInfo,
        stored: HostInfo,
        exactSubdomain: Boolean
    ): Boolean = when {
        request is HostInfo.Ip && stored is HostInfo.Ip ->
            request.ip == stored.ip && (stored.protocol == null || request.protocol == stored.protocol)
        request is HostInfo.Unparseable && stored is HostInfo.Unparseable ->
            request.protocol == stored.protocol && request.rawHost == stored.rawHost
        request is HostInfo.Host && stored is HostInfo.Host ->
            request.protocol == stored.protocol &&
                (!exactSubdomain || request.subdomain == stored.subdomain) &&
                request.domain == stored.domain &&
                request.tld == stored.tld
        else -> false
    }

    private fun isLegacyMatch(requestUrl: HostInfo, items: List<HostInfo>): Boolean =
        items.any { hostMatches(requestUrl, it, exactSubdomain = false) }

    private companion object {
        private const val TAG = "SuggestionItemFilterer"
    }
}
