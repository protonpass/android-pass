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

package proton.android.pass.features.credentials.shared.passkeys.search

import androidx.credentials.provider.Action
import androidx.credentials.provider.CredentialEntry
import proton.android.pass.features.credentials.shared.telemetry.PasskeyOptionResult

internal sealed interface PasskeySearchResult {

    data class Found(
        val entries: List<CredentialEntry>,
        val action: Action
    ) : PasskeySearchResult

    data object InvalidRequestJson : PasskeySearchResult

    data object OriginRejected : PasskeySearchResult

}

internal fun PasskeySearchResult.toOptionResult(): PasskeyOptionResult = when (this) {
    is PasskeySearchResult.Found ->
        if (entries.isEmpty()) PasskeyOptionResult.NoCandidates else PasskeyOptionResult.Candidates
    PasskeySearchResult.InvalidRequestJson -> PasskeyOptionResult.InvalidRequestJson
    PasskeySearchResult.OriginRejected -> PasskeyOptionResult.OriginRejected
}
