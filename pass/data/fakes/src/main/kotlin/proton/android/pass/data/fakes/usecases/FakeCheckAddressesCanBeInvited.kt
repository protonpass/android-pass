/*
 * Copyright (c) 2024-2026 Proton AG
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

package proton.android.pass.data.fakes.usecases

import proton.android.pass.data.api.usecases.CanAddressesBeInvitedResult
import proton.android.pass.data.api.usecases.CheckCanAddressesBeInvited
import proton.android.pass.domain.ShareId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeCheckAddressesCanBeInvited @Inject constructor() : CheckCanAddressesBeInvited {

    private var result: Result<CanAddressesBeInvitedResult> = Result.success(
        CanAddressesBeInvitedResult.None(
            reason = CanAddressesBeInvitedResult.CannotInviteAddressReason.Unknown
        )
    )

    private val recordedInvocations = mutableListOf<List<String>>()

    val invocations: List<List<String>>
        get() = recordedInvocations.toList()

    fun setResult(value: Result<CanAddressesBeInvitedResult>) {
        result = value
    }

    fun setAddressCanBeInvited(address: String) {
        setResult(Result.success(CanAddressesBeInvitedResult.All(listOf(address))))
    }

    override suspend fun invoke(shareId: ShareId, addresses: List<String>): CanAddressesBeInvitedResult {
        recordedInvocations.add(addresses)
        return result.getOrThrow()
    }
}
