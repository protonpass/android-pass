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

package proton.android.pass.commonpresentation.api.folders

import kotlinx.datetime.Instant
import proton.android.pass.domain.Folder
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.FolderItemStats

data class FolderActivity(
    val itemCount: Long,
    val lastActivity: Instant?
)

object FolderActivityRollup {

    fun compute(folders: List<Folder>, directStats: Map<FolderId, FolderItemStats>): Map<FolderId, FolderActivity> {
        if (folders.isEmpty()) return emptyMap()

        val childrenByParent = folders.groupBy { it.parentFolderId }
        val result = HashMap<FolderId, FolderActivity>(folders.size)
        val inProgress = HashSet<FolderId>()
        val createdAt = folders.mapNotNull { folder ->
            folder.createTime.takeIf { it > Instant.fromEpochSeconds(0) }?.let { folder.folderId to it }
        }.toMap()

        fun visit(folderId: FolderId): FolderActivity {
            result[folderId]?.let { return it }
            val direct = directStats[folderId]
            var count = direct?.itemCount ?: 0L
            var latest = laterOf(direct?.lastModified, createdAt[folderId])
            inProgress.add(folderId)
            childrenByParent[folderId].orEmpty().forEach { child ->
                if (child.folderId in inProgress) return@forEach
                val childActivity = visit(child.folderId)
                count += childActivity.itemCount
                latest = laterOf(latest, childActivity.lastActivity)
            }
            inProgress.remove(folderId)
            return FolderActivity(count, latest).also { result[folderId] = it }
        }

        folders.forEach { visit(it.folderId) }
        return result
    }

    private fun laterOf(first: Instant?, second: Instant?): Instant? = when {
        first == null -> second
        second == null -> first
        else -> maxOf(first, second)
    }
}
