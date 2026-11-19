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

package proton.android.pass.data.fakes.repositories

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import proton.android.pass.common.api.FlowUtils.testFlow
import proton.android.pass.data.api.repositories.UserAccessDataRepository
import proton.android.pass.domain.UserAccessData
import proton.android.pass.domain.UserId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeUserAccessDataRepository @Inject constructor() : UserAccessDataRepository {

    private val flow: MutableSharedFlow<UserAccessData?> = testFlow()

    private val userFlows: MutableMap<UserId, MutableSharedFlow<UserAccessData?>> = mutableMapOf()

    fun sendValue(value: UserAccessData?) {
        flow.tryEmit(value)
    }

    fun sendValue(userId: UserId, value: UserAccessData?) {
        userFlows.getOrPut(userId) { testFlow() }.tryEmit(value)
    }

    override fun observe(userId: UserId): Flow<UserAccessData?> = userFlows[userId] ?: flow

    override suspend fun update(userId: UserId, userAccessData: UserAccessData) {
        sendValue(userAccessData)
    }

    override suspend fun refresh(userId: UserId) = Unit

}
