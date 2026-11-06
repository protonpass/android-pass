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

package proton.android.pass.data.impl.repositories

import me.proton.core.domain.entity.UserId
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ShareId
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ItemRefreshFailureTracker @Inject constructor() {

    private val failures = ConcurrentHashMap<Key, Int>()

    fun recordSuccess(
        userId: UserId,
        shareId: ShareId,
        itemId: ItemId
    ) {
        failures.remove(Key(userId, shareId, itemId))
    }

    fun recordRetryableFailure(
        userId: UserId,
        shareId: ShareId,
        itemId: ItemId
    ): Boolean {
        val key = Key(userId, shareId, itemId)
        val count = failures.merge(key, 1, Int::plus) ?: 1
        return count >= MAX_CONSECUTIVE_FAILURES
    }

    private data class Key(val userId: UserId, val shareId: ShareId, val itemId: ItemId)

    companion object {
        const val MAX_CONSECUTIVE_FAILURES = 5
    }
}
