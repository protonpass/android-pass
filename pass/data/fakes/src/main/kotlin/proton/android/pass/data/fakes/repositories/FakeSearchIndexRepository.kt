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

package proton.android.pass.data.fakes.repositories

import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import proton.android.pass.data.api.repositories.IndexedRow
import proton.android.pass.data.api.repositories.IndexingStatus
import proton.android.pass.data.api.repositories.ItemTypeCounts
import proton.android.pass.data.api.repositories.SearchIndexRepository
import proton.android.pass.data.api.repositories.SearchSortBy
import proton.android.pass.data.api.usecases.ItemTypeFilter
import proton.android.pass.domain.Folder
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.Item
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ItemState
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.UserId
import proton.android.pass.domain.items.ItemSharedType
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeSearchIndexRepository @Inject constructor() : SearchIndexRepository {

    private val indexedItems = mutableMapOf<String, IndexedItem>()
    private val items = mutableMapOf<String, Item>()
    private var needsRebuild = false
    private var rebuildCalled = false
    private var rebuildError: Throwable? = null
    private val _indexingStatus = MutableStateFlow<IndexingStatus>(IndexingStatus.Ready)
    private val _refreshFoldersCalls = mutableListOf<Pair<UserId, ShareId>>()
    private val _upsertFolderCalls = mutableListOf<Pair<UserId, Folder>>()
    private val _removeFoldersCalls = mutableListOf<Pair<ShareId, List<FolderId>>>()

    val refreshFoldersCalls: List<Pair<UserId, ShareId>> get() = _refreshFoldersCalls
    val upsertFolderCalls: List<Pair<UserId, Folder>> get() = _upsertFolderCalls
    val removeFoldersCalls: List<Pair<ShareId, List<FolderId>>> get() = _removeFoldersCalls

    override fun observeIndexingStatus(): Flow<IndexingStatus> = _indexingStatus.asStateFlow()

    fun setIndexingStatus(status: IndexingStatus) {
        _indexingStatus.value = status
    }

    data class IndexedItem(
        val userId: UserId,
        val shareId: ShareId,
        val itemId: ItemId,
        val title: String = "",
        val subtitle: String? = null,
        val createTime: Long = 0,
        val modifyTime: Long = 0
    )

    override suspend fun indexItem(
        userId: UserId,
        shareId: ShareId,
        itemId: ItemId
    ) {
        val key = "${shareId.id}:${itemId.id}"
        indexedItems[key] = IndexedItem(userId, shareId, itemId)
    }

    override suspend fun indexItems(userId: UserId, items: List<Pair<ShareId, ItemId>>) {
        items.forEach { (shareId, itemId) ->
            indexItem(userId, shareId, itemId)
        }
    }

    fun isItemIndexed(shareId: ShareId, itemId: ItemId): Boolean =
        indexedItems.containsKey("${shareId.id}:${itemId.id}")

    override suspend fun removeItemFromIndex(shareId: ShareId, itemId: ItemId) {
        val key = "${shareId.id}:${itemId.id}"
        indexedItems.remove(key)
    }

    override suspend fun updateItemState(
        shareId: ShareId,
        itemId: ItemId,
        itemState: ItemState
    ) {
        // No-op for fake
    }

    override suspend fun removeShareFromIndex(shareId: ShareId) {
        val keysToRemove = indexedItems.keys.filter { it.startsWith("${shareId.id}:") }
        keysToRemove.forEach { indexedItems.remove(it) }
    }

    override suspend fun updateShareHidden(shareId: ShareId, isHidden: Boolean) {
        // No-op for fake
    }

    override suspend fun indexShare(userId: UserId, shareId: ShareId) {
        items.values
            .filter { it.userId == userId && it.shareId == shareId }
            .forEach { indexItem(userId, shareId, it.id) }
    }

    fun setRebuildError(error: Throwable) {
        rebuildError = error
    }

    override suspend fun rebuildIndex(userId: UserId) {
        rebuildError?.let { throw it }
        rebuildCalled = true
        needsRebuild = false
    }

    override suspend fun needsRebuild(userId: UserId): Boolean = needsRebuild

    override suspend fun checkAndRebuildIfNeeded(userId: UserId) {
        if (needsRebuild(userId)) {
            rebuildIndex(userId)
        }
    }

    override suspend fun clearIndex(userId: UserId) {
        val keysToRemove = indexedItems.filter { it.value.userId == userId }.keys
        keysToRemove.forEach { indexedItems.remove(it) }
    }

    override fun getItems(
        userIds: List<UserId>,
        query: String?,
        sortBy: SearchSortBy,
        shareIds: List<ShareId>?,
        folderId: FolderId?,
        itemState: ItemState?,
        itemSharedType: ItemSharedType?,
        itemTypeFilter: ItemTypeFilter,
        includeHidden: Boolean,
        restrictToRootFolder: Boolean
    ): Flow<PagingData<Item>> {
        val filtered = items.values
            .filter { it.userId in userIds }
            .filter { shareIds == null || shareIds.isEmpty() || it.shareId in shareIds }
            .filter { item ->
                val expectedState = itemState ?: ItemState.Active
                item.state == expectedState.value
            }
            .let { candidates -> if (userIds.size > 1) candidates.distinctBy { it.id } else candidates }

        val sorted = when (sortBy) {
            SearchSortBy.TITLE_ASC -> filtered.sortedBy { it.title.lowercase() }
            SearchSortBy.TITLE_DESC -> filtered.sortedByDescending { it.title.lowercase() }
            SearchSortBy.CREATION_DATE_DESC -> filtered.sortedByDescending { it.createTime.epochSeconds }
            SearchSortBy.CREATION_DATE_ASC -> filtered.sortedBy { it.createTime.epochSeconds }
            SearchSortBy.MODIFICATION_DATE_DESC -> filtered.sortedByDescending { it.modificationTime.epochSeconds }
            SearchSortBy.MOST_RECENT,
            SearchSortBy.RELEVANCE -> filtered.sortedByDescending { item ->
                val lastAutofill = item.lastAutofillTime.value()?.epochSeconds ?: 0L
                maxOf(lastAutofill, item.modificationTime.epochSeconds)
            }
        }

        return flowOf(PagingData.from(sorted))
    }

    override suspend fun refreshFolders(userId: UserId, shareId: ShareId) {
        _refreshFoldersCalls.add(userId to shareId)
    }

    override suspend fun upsertFolder(userId: UserId, folder: Folder) {
        _upsertFolderCalls.add(userId to folder)
    }

    override suspend fun removeFolders(shareId: ShareId, folderIds: List<FolderId>) {
        _removeFoldersCalls.add(shareId to folderIds)
    }

    override fun getItemsAndFolders(
        userId: UserId,
        shareId: ShareId,
        parentFolderId: FolderId?,
        sortBy: SearchSortBy
    ): Flow<PagingData<IndexedRow>> = flowOf(PagingData.empty())

    override fun observeItemTypeCounts(
        userIds: List<UserId>,
        shareIds: List<ShareId>?,
        folderId: FolderId?,
        itemState: ItemState?,
        itemSharedType: ItemSharedType?,
        query: String?,
        includeHidden: Boolean,
        restrictToRootFolder: Boolean
    ): Flow<ItemTypeCounts> = flowOf(ItemTypeCounts.EMPTY)
}


