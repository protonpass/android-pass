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

package proton.android.pass.data.impl.usecases

import proton.android.pass.domain.UserId
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/** Knows which sync is going to own the sync dialog of each user. */
internal class SyncDialogTracker {

    private val waitingForcedSyncs = ConcurrentHashMap<UserId, AtomicInteger>()
    private val usersWithFirstSyncClaimed = ConcurrentHashMap.newKeySet<UserId>()

    /** Counts the forced sync as waiting for the dialog from before it takes the lock until [block] ends. */
    suspend fun <T> trackForcedSync(
        userId: UserId,
        showsDialog: Boolean,
        block: suspend () -> T
    ): T {
        if (!showsDialog) return block()
        val waiting = waitingForcedSyncs.getOrPut(userId) { AtomicInteger() }
        waiting.incrementAndGet()
        return try {
            block()
        } finally {
            waiting.decrementAndGet()
        }
    }

    fun hasForcedSyncWaiting(userId: UserId): Boolean = waitingForcedSyncs[userId]?.get()?.let { it > 0 } == true

    /** True only for the first call per user and process, so a failing first sync does not reopen the dialog. */
    fun claimFirstSync(userId: UserId): Boolean = usersWithFirstSyncClaimed.add(userId)
}
