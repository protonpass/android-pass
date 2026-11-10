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

package proton.android.pass.data.fakes.usecases

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import proton.android.pass.data.api.usecases.AcceptInvite
import proton.android.pass.data.api.usecases.AcceptInviteStatus
import proton.android.pass.domain.InviteId
import proton.android.pass.domain.InviteToken
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ShareId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeAcceptInvite @Inject constructor() : AcceptInvite {

    private var result: MutableStateFlow<Result<AcceptInviteStatus>> =
        MutableStateFlow(
            Result.success(
                AcceptInviteStatus.UserInviteDone(
                    items = 0,
                    shareId = ShareId(DEFAULT_SHARE_ID),
                    itemId = ItemId(DEFAULT_ITEM_ID)
                )
            )
        )
    private val groupResult: MutableStateFlow<Result<AcceptInviteStatus>> =
        MutableStateFlow(Result.success(AcceptInviteStatus.GroupInviteDone))
    private val memory: MutableList<InviteToken> = mutableListOf()

    fun getMemory(): List<InviteToken> = memory

    fun emitGroupValue(value: Result<AcceptInviteStatus>) {
        groupResult.update { value }
    }

    fun emitValue(value: Result<AcceptInviteStatus>) {
        result.update { value }
    }

    override fun invoke(inviteToken: InviteToken): Flow<AcceptInviteStatus> {
        memory.add(inviteToken)
        return result.map { it.getOrThrow() }
    }

    override fun invoke(inviteId: InviteId): Flow<AcceptInviteStatus> = groupResult.map { it.getOrThrow() }

    companion object {

        const val DEFAULT_SHARE_ID = "FakeAcceptInvite-ShareID"

        const val DEFAULT_ITEM_ID = "FakeAcceptInvite-ItemID"

    }

}
