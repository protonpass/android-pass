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

package proton.android.pass.data.impl.local

import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.Instant
import proton.android.pass.common.api.Option
import proton.android.pass.data.api.ItemCountSummary
import proton.android.pass.data.api.repositories.ObserveItemCountSummaryRequest
import proton.android.pass.data.api.repositories.ShareItemCount
import proton.android.pass.data.api.usecases.ItemTypeFilter
import me.proton.core.crypto.common.keystore.EncryptedString
import proton.android.pass.data.impl.db.dao.ItemEntityWithRowId
import proton.android.pass.data.impl.db.entities.ItemEntity
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.FolderItemStats
import proton.android.pass.domain.ItemFlag
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ItemState
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.UserId
import proton.android.pass.domain.VaultId

data class ItemWithTotp(
    val shareId: ShareId,
    val itemId: ItemId,
    val createTime: Instant
)

data class SlNoteUpdate(
    val shareId: ShareId,
    val itemId: ItemId,
    val encryptedNote: EncryptedString?
)

@Suppress("TooManyFunctions", "ComplexInterface")
interface LocalItemDataSource {
    suspend fun upsertItem(item: ItemEntity)
    suspend fun upsertItems(items: List<ItemEntity>)

    fun observeItems(
        userId: UserId,
        shareIds: List<ShareId>,
        itemState: ItemState?,
        filter: ItemTypeFilter,
        itemFlags: Map<ItemFlag, Boolean>,
        anyFlags: List<ItemFlag> = emptyList(),
        onlyDirectItems: Boolean = false
    ): Flow<List<ItemEntity>>

    suspend fun getItemsPageForIndex(
        userId: UserId,
        shareIds: List<ShareId>,
        itemState: ItemState,
        afterRowId: Long,
        limit: Int
    ): List<ItemEntityWithRowId>

    suspend fun getActiveAliasItemsPage(
        userId: UserId,
        shareId: ShareId,
        afterRowId: Long,
        limit: Int
    ): List<ItemEntityWithRowId>

    suspend fun countItemsForIndex(
        userId: UserId,
        shareIds: List<ShareId>,
        itemState: ItemState
    ): Int

    fun observeItemsPaging(
        userId: UserId,
        shareIds: List<ShareId>,
        itemState: ItemState?,
        filter: ItemTypeFilter,
        itemFlags: Map<ItemFlag, Boolean>
    ): Flow<PagingData<ItemEntity>>

    fun observePinnedItems(
        userId: UserId,
        shareIds: List<ShareId>,
        filter: ItemTypeFilter
    ): Flow<List<ItemEntity>>

    fun observeItem(
        userId: UserId,
        shareId: ShareId,
        itemId: ItemId
    ): Flow<ItemEntity?>

    suspend fun getById(
        userId: UserId,
        shareId: ShareId,
        itemId: ItemId
    ): ItemEntity?

    suspend fun getByIdList(
        userId: UserId,
        shareId: ShareId,
        itemIds: List<ItemId>
    ): List<ItemEntity>

    /**
     * Fetch multiple items across different shares in a single query.
     */
    suspend fun getByShareItemPairs(userId: UserId, pairs: List<Pair<ShareId, ItemId>>): List<ItemEntity>

    suspend fun setItemStates(
        userId: UserId,
        shareId: ShareId,
        itemIds: List<ItemId>,
        itemState: ItemState
    )

    suspend fun getTrashedItems(userId: UserId, shareIds: List<ShareId>): List<ItemEntity>

    suspend fun delete(
        userId: UserId,
        shareId: ShareId,
        itemIds: List<ItemId>
    ): Boolean

    suspend fun hasItemsForShare(userId: UserId, shareId: ShareId): Boolean

    fun observeItemCountSummary(request: ObserveItemCountSummaryRequest): Flow<ItemCountSummary>

    suspend fun updateLastUsedTime(
        shareId: ShareId,
        itemId: ItemId,
        now: Long
    )

    fun observeItemCount(shareIds: List<ShareId>): Flow<Map<ShareId, ShareItemCount>>

    suspend fun getItemByAliasEmail(userId: UserId, aliasEmail: String): ItemEntity?

    suspend fun getItemsPendingForTotpMigration(): List<ItemEntity>

    suspend fun getItemsPendingForPasskeyMigration(): List<ItemEntity>

    suspend fun updateSlNote(
        userId: UserId,
        shareId: ShareId,
        itemId: ItemId,
        slNote: EncryptedString?
    )

    suspend fun updateSlNotes(userId: UserId, updates: List<SlNoteUpdate>): List<Pair<ShareId, ItemId>>

    fun observeItemsWithTotp(userId: UserId, shareIds: List<ShareId>): Flow<List<ItemWithTotp>>

    fun countAllItemsWithTotp(userId: UserId, shareIds: List<ShareId>): Flow<Int>

    fun observeItemsWithPasskeys(userId: UserId, shareIds: List<ShareId>): Flow<List<ItemEntity>>

    suspend fun updateItemFlags(
        shareId: ShareId,
        itemId: ItemId,
        flags: Int
    )

    suspend fun getByVaultIdAndItemId(
        userIds: List<UserId>,
        vaultId: VaultId,
        itemId: ItemId
    ): List<ItemEntity>

    suspend fun findUserId(shareId: ShareId, itemId: ItemId): Option<UserId>

    fun observeFolderItemCounts(userId: UserId, shareId: ShareId): Flow<Map<FolderId, FolderItemStats>>

    @Suppress("LongParameterList")
    fun observeItemsByFolder(
        userId: UserId,
        shareId: ShareId,
        folderId: FolderId,
        itemState: ItemState?,
        filter: ItemTypeFilter,
        itemFlags: Map<ItemFlag, Boolean>
    ): Flow<List<ItemEntity>>

    fun observeItemCountByFolder(
        userId: UserId,
        shareId: ShareId,
        folderId: FolderId,
        itemState: ItemState?
    ): Flow<Int>

    fun observeRecentSearchItems(userId: UserId, shareId: ShareId?): Flow<List<ItemEntity>>

}
