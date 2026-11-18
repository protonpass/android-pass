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

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.room.InvalidationTracker
import androidx.sqlite.db.SimpleSQLiteQuery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import proton.android.pass.common.api.AppDispatchers
import proton.android.pass.commonrust.api.ItemContentSerializer
import proton.android.pass.crypto.api.context.EncryptionContext
import proton.android.pass.crypto.api.context.EncryptionContextProvider
import proton.android.pass.data.api.repositories.IndexedRow
import proton.android.pass.data.api.repositories.IndexingStatus
import proton.android.pass.data.api.repositories.ItemTypeCounts
import proton.android.pass.data.api.repositories.SearchIndexRepository
import proton.android.pass.data.api.repositories.SearchSortBy
import proton.android.pass.data.api.usecases.ItemTypeFilter
import proton.android.pass.data.impl.db.entities.ItemEntity
import proton.android.pass.data.impl.extensions.toDomain
import proton.android.pass.data.impl.local.LocalFolderDataSource
import proton.android.pass.data.impl.local.LocalItemDataSource
import proton.android.pass.data.impl.local.LocalShareDataSource
import proton.android.pass.data.impl.local.search.ItemTypeCountRow
import proton.android.pass.data.impl.local.search.SearchDao
import proton.android.pass.data.impl.local.search.SearchFolderEntity
import proton.android.pass.data.impl.local.search.SearchItemEntity
import proton.android.pass.data.impl.local.search.SearchItemsPagingSource
import proton.android.pass.data.impl.local.search.SearchRowsPagingSource
import proton.android.pass.domain.Item
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ItemState
import proton.android.pass.domain.Folder
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.UserId
import proton.android.pass.domain.items.ItemSharedType
import proton.android.pass.log.api.PassLogger
import proton.android.pass.preferences.InternalSettingsRepository
import javax.inject.Inject
import javax.inject.Singleton

@Suppress("LargeClass", "TooManyFunctions")
@Singleton
class SearchIndexRepositoryImpl @Inject constructor(
    private val itemContentSerializer: ItemContentSerializer,
    private val searchInvalidationTracker: InvalidationTracker,
    private val searchDao: SearchDao,
    private val localItemDataSource: LocalItemDataSource,
    private val localShareDataSource: LocalShareDataSource,
    private val encryptionContextProvider: EncryptionContextProvider,
    private val internalSettingsRepository: InternalSettingsRepository,
    private val appDispatchers: AppDispatchers,
    private val localFolderDataSource: LocalFolderDataSource
) : SearchIndexRepository {

    private val _indexingStatus = MutableStateFlow<IndexingStatus>(IndexingStatus.Idle)

    override fun observeIndexingStatus(): Flow<IndexingStatus> = _indexingStatus.asStateFlow()

    override suspend fun indexItem(
        userId: UserId,
        shareId: ShareId,
        itemId: ItemId
    ) {
        val item = localItemDataSource.getById(userId, shareId, itemId) ?: run {
            PassLogger.w(TAG, "Cannot index item, not found locally")
            return
        }

        val flags = shareIndexFlags(userId)
        val entity = encryptionContextProvider.withEncryptionContext {
            createSearchEntity(
                userId = userId,
                item = item,
                encryptionContext = this,
                isSharedByMe = item.shareId in flags.sharedByMeShareIds,
                isSharedWithMe = item.shareId in flags.sharedWithMeShareIds,
                isHidden = item.shareId !in flags.visibleShareIds
            )
        }
        searchDao.upsert(entity)
    }

    override suspend fun indexItems(userId: UserId, items: List<Pair<ShareId, ItemId>>) {
        if (items.isEmpty()) return

        val itemEntities = items.mapNotNull { (shareId, itemId) ->
            localItemDataSource.getById(userId, shareId, itemId)
        }
        val flags = shareIndexFlags(userId)
        val entities = encryptionContextProvider.withEncryptionContext {
            itemEntities.map { item ->
                createSearchEntity(
                    userId = userId,
                    item = item,
                    encryptionContext = this,
                    isSharedByMe = item.shareId in flags.sharedByMeShareIds,
                    isSharedWithMe = item.shareId in flags.sharedWithMeShareIds,
                    isHidden = item.shareId !in flags.visibleShareIds
                )
            }
        }

        if (entities.isNotEmpty()) {
            searchDao.upsertAll(entities)
            PassLogger.i(TAG, "Indexed ${entities.size} items")
        }
    }

    private suspend fun shareIndexFlags(userId: UserId): ShareIndexFlags {
        val visibleShareIds = localShareDataSource
            .observeAllActiveSharesForUser(userId, includeHidden = false)
            .first()
            .map { it.id }
            .toSet()
        val sharedByMeShareIds = localShareDataSource
            .observeSharedByMeIds(userId, includeHidden = true)
            .first()
            .map { it.id }
            .toSet()
        val sharedWithMeShareIds = localShareDataSource
            .observeSharedWithMeIds(userId, includeHidden = true)
            .first()
            .map { it.id }
            .toSet()
        return ShareIndexFlags(visibleShareIds, sharedByMeShareIds, sharedWithMeShareIds)
    }

    private data class ShareIndexFlags(
        val visibleShareIds: Set<String>,
        val sharedByMeShareIds: Set<String>,
        val sharedWithMeShareIds: Set<String>
    )

    override suspend fun updateShareHidden(shareId: ShareId, isHidden: Boolean) {
        searchDao.updateHiddenForShare(shareId.id, isHidden)
    }

    override suspend fun removeItemFromIndex(shareId: ShareId, itemId: ItemId) {
        searchDao.delete(shareId.id, itemId.id)
    }

    override suspend fun updateItemState(
        shareId: ShareId,
        itemId: ItemId,
        itemState: ItemState
    ) {
        val stateValue = when (itemState) {
            ItemState.Active -> 0
            ItemState.Trashed -> 1
        }
        searchDao.updateItemState(shareId.id, itemId.id, stateValue)
    }

    override suspend fun removeShareFromIndex(shareId: ShareId) {
        searchDao.clearForShare(shareId.id)
        searchDao.deleteFoldersNotIn(shareId.id, emptyList())
    }

    override suspend fun rebuildIndex(userId: UserId) {
        withContext(appDispatchers.io) {
            PassLogger.i(TAG, "Starting index rebuild")
            _indexingStatus.value = IndexingStatus.Indexing

            runCatching {
                val result = performRebuildIndex(userId)
                val completionMessage = "Index rebuild complete. Indexed ${result.indexed} items"
                if (result.indexed == result.total) {
                    PassLogger.i(TAG, completionMessage)
                } else {
                    PassLogger.w(TAG, "$completionMessage, expected ${result.total}")
                }
                markRebuildComplete(userId)
                _indexingStatus.value = IndexingStatus.Ready
            }.onFailure { error ->
                _indexingStatus.value = IndexingStatus.Idle
                if (error !is CancellationException) {
                    PassLogger.e(
                        TAG,
                        "Index rebuild failed: ${error.javaClass.simpleName}"
                    )
                }
                throw error
            }
        }
    }

    @Suppress("LongMethod")
    private suspend fun performRebuildIndex(userId: UserId): IndexRebuildResult {
        // Clear existing index
        searchDao.clearForUser(userId.id)
        searchDao.clearFoldersForUser(userId.id)

        val shareIds = localShareDataSource
            .observeAllActiveSharesForUser(userId, includeHidden = true)
            .first()
            .map { ShareId(it.id) }

        if (shareIds.isEmpty()) {
            PassLogger.i(TAG, "No shares found for index rebuild")
            return IndexRebuildResult(total = 0, indexed = 0)
        }

        shareIds.forEach { shareId -> refreshFolders(userId, shareId) }

        val flags = shareIndexFlags(userId)
        val activeItems = localItemDataSource.countItemsForIndex(userId, shareIds, ItemState.Active)
        val trashedItems = localItemDataSource.countItemsForIndex(userId, shareIds, ItemState.Trashed)
        val total = activeItems + trashedItems
        if (total == 0) {
            PassLogger.i(TAG, "No items found for index rebuild")
            return IndexRebuildResult(total = 0, indexed = 0)
        }

        val indexed = indexItemsForShares(userId, shareIds, flags) { current ->
            _indexingStatus.value = IndexingStatus.InProgress(current = current, total = total)
        }
        return IndexRebuildResult(total = total, indexed = indexed)
    }

    private suspend fun indexItemsForShares(
        userId: UserId,
        shareIds: List<ShareId>,
        flags: ShareIndexFlags,
        onPageIndexed: (Int) -> Unit = {}
    ): Int {
        var indexed = 0
        for (state in ItemState.entries) {
            var afterRowId = 0L
            while (true) {
                currentCoroutineContext().ensureActive()
                val page = localItemDataSource.getItemsPageForIndex(
                    userId = userId,
                    shareIds = shareIds,
                    itemState = state,
                    afterRowId = afterRowId,
                    limit = REBUILD_PAGE_SIZE
                )
                if (page.isEmpty()) break

                val entities = encryptionContextProvider.withEncryptionContext {
                    page.map { row ->
                        createSearchEntity(
                            userId = userId,
                            item = row.item,
                            encryptionContext = this,
                            isSharedByMe = row.item.shareId in flags.sharedByMeShareIds,
                            isSharedWithMe = row.item.shareId in flags.sharedWithMeShareIds,
                            isHidden = row.item.shareId !in flags.visibleShareIds
                        )
                    }
                }
                searchDao.upsertAll(entities)

                indexed += page.size
                afterRowId = page.last().rowId
                onPageIndexed(indexed)
                kotlinx.coroutines.yield()
            }
        }
        return indexed
    }

    override suspend fun indexShare(userId: UserId, shareId: ShareId) {
        withContext(appDispatchers.io) {
            searchDao.clearForShare(shareId.id)
            refreshFolders(userId, shareId)
            val flags = shareIndexFlags(userId)
            indexItemsForShares(userId, listOf(shareId), flags)
        }
    }

    override suspend fun needsRebuild(userId: UserId): Boolean {
        val hasIndex = searchDao.hasIndexForUser(userId.id)
        val lastRebuildTime = getLastRebuildTime(userId)

        // Needs rebuild if no index exists or if it was never built
        return !hasIndex || lastRebuildTime == 0L
    }

    override suspend fun checkAndRebuildIfNeeded(userId: UserId) {
        if (needsRebuild(userId)) {
            PassLogger.i(TAG, "Search index needs rebuild, starting automatic rebuild")
            rebuildIndex(userId)
        }
    }

    private data class IndexRebuildResult(
        val total: Int,
        val indexed: Int
    )

    override suspend fun clearIndex(userId: UserId) {
        searchDao.clearForUser(userId.id)
        searchDao.clearFoldersForUser(userId.id)
        clearRebuildTime(userId)
    }

    private fun createSearchEntity(
        userId: UserId,
        item: ItemEntity,
        encryptionContext: EncryptionContext,
        isSharedByMe: Boolean = false,
        isSharedWithMe: Boolean = false,
        isHidden: Boolean = false
    ): SearchItemEntity {
        val (title, subtitle) = with(encryptionContext) {
            val decryptedTitle = decrypt(item.encryptedTitle)
            val decryptedNote = decrypt(item.encryptedNote)
            val searchableContent = SearchableContentExtractor.extract(item, this, itemContentSerializer)
            val fullSubtitle = listOfNotNull(
                decryptedNote.takeIf { it.isNotBlank() },
                searchableContent.takeIf { it.isNotBlank() }
            ).joinToString(" ").takeIf { it.isNotBlank() }
            Pair(decryptedTitle, fullSubtitle)
        }

        val itemStateValue = when (item.state) {
            ItemState.Active.value -> 0
            ItemState.Trashed.value -> 1
            else -> 0
        }

        return SearchItemEntity(
            userId = userId.id,
            shareId = item.shareId,
            folderId = item.folderId,
            itemId = item.id,
            title = title,
            subtitle = subtitle,
            itemType = item.itemType,
            createTime = item.createTime,
            modifyTime = item.modifyTime,
            itemState = itemStateValue,
            isSharedByMe = isSharedByMe,
            isSharedWithMe = isSharedWithMe,
            lastAutofillTime = item.lastUsedTime,
            hasTotp = item.hasTotp ?: false,
            isHidden = isHidden
        )
    }

    private fun getSortClause(sortBy: SearchSortBy): String = when (sortBy) {
        SearchSortBy.TITLE_ASC -> " ORDER BY title COLLATE NOCASE ASC"
        SearchSortBy.TITLE_DESC -> " ORDER BY title COLLATE NOCASE DESC"
        SearchSortBy.CREATION_DATE_DESC -> " ORDER BY create_time DESC"
        SearchSortBy.CREATION_DATE_ASC -> " ORDER BY create_time ASC"
        SearchSortBy.MODIFICATION_DATE_DESC -> " ORDER BY modify_time DESC"
        SearchSortBy.MOST_RECENT,
        // RELEVANCE is handled inline (bm25) in the FTS query; this is a defensive fallback.
        SearchSortBy.RELEVANCE -> " ORDER BY MAX(COALESCE(last_autofill_time, 0), modify_time) DESC"
    }

    private fun ItemState.toInt(): Int = when (this) {
        ItemState.Active -> 0
        ItemState.Trashed -> 1
    }

    private fun appendItemTypeFilter(
        sb: StringBuilder,
        args: MutableList<Any>,
        itemTypeFilter: ItemTypeFilter,
        tablePrefix: String
    ) {
        when (itemTypeFilter) {
            ItemTypeFilter.All -> {
                /* No filter */
            }

            ItemTypeFilter.Logins -> {
                sb.append(" AND ${tablePrefix}item_type = ?")
                args.add(ITEM_TYPE_LOGIN)
            }

            ItemTypeFilter.LoginWithTotp -> {
                sb.append(" AND ${tablePrefix}item_type = ? AND ${tablePrefix}has_totp = 1")
                args.add(ITEM_TYPE_LOGIN)
            }

            ItemTypeFilter.Aliases -> {
                sb.append(" AND ${tablePrefix}item_type = ?")
                args.add(ITEM_TYPE_ALIAS)
            }

            ItemTypeFilter.Notes -> {
                sb.append(" AND ${tablePrefix}item_type = ?")
                args.add(ITEM_TYPE_NOTE)
            }

            ItemTypeFilter.CreditCards -> {
                sb.append(" AND ${tablePrefix}item_type = ?")
                args.add(ITEM_TYPE_CREDIT_CARD)
            }

            ItemTypeFilter.Identity -> {
                sb.append(" AND ${tablePrefix}item_type = ?")
                args.add(ITEM_TYPE_IDENTITY)
            }

            ItemTypeFilter.Custom -> {
                // Custom includes Custom, WifiNetwork, and SSHKey
                sb.append(" AND ${tablePrefix}item_type IN (?, ?, ?)")
                args.add(ITEM_TYPE_CUSTOM)
                args.add(ITEM_TYPE_WIFI_NETWORK)
                args.add(ITEM_TYPE_SSH_KEY)
            }
        }
    }

    private suspend fun markRebuildComplete(userId: UserId) {
        val currentTime = System.currentTimeMillis()
        internalSettingsRepository.setSearchIndexRebuildTime(userId, currentTime)
    }

    private suspend fun getLastRebuildTime(userId: UserId): Long =
        internalSettingsRepository.getSearchIndexRebuildTime(userId)

    private suspend fun clearRebuildTime(userId: UserId) {
        internalSettingsRepository.setSearchIndexRebuildTime(userId, 0L)
    }

    // Failing open on a folder scope is worse than failing to find synced folder rows,
    // so keep the requested folder itself if it has no resolved descendants.
    private suspend fun resolveFolderIdsForSearch(
        userId: UserId,
        shareIds: List<ShareId>?,
        folderId: FolderId?
    ): List<FolderId>? = if (folderId != null && !shareIds.isNullOrEmpty()) {
        localFolderDataSource.getDescendantFolderIds(userId, shareIds.first(), folderId)
            .ifEmpty { listOf(folderId) }
    } else {
        null
    }

    @SuppressWarnings("LongMethod", "LongParameterList")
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
        val folderOwnerUserId = userIds.firstOrNull() ?: return flowOf(PagingData.empty())
        val trimmedQuery = query?.trim().orEmpty()
        val hasQuery = trimmedQuery.isNotBlank()
        // The trigram tokenizer can't match tokens shorter than 3 chars; fall back to a LIKE scan for those.
        val useFts = hasQuery && FtsQueryBuilder.hasMatchableToken(trimmedQuery)
        // bm25 relevance only makes sense with an FTS match; fall back otherwise.
        val effectiveSortBy = if (sortBy == SearchSortBy.RELEVANCE && !useFts) {
            SearchSortBy.MOST_RECENT
        } else {
            sortBy
        }

        val pagingConfig = PagingConfig(
            pageSize = PAGE_SIZE,
            prefetchDistance = PREFETCH_DISTANCE,
            enablePlaceholders = false,
            initialLoadSize = INITIAL_LOAD_SIZE
        )

        return flow {
            val queryParts = when {
                useFts -> buildPagingSearchQueryParts(
                    userIds = userIds,
                    ftsQuery = FtsQueryBuilder.build(trimmedQuery),
                    sortBy = effectiveSortBy,
                    shareIds = shareIds,
                    folderIds = resolveFolderIdsForSearch(folderOwnerUserId, shareIds, folderId),
                    itemState = itemState,
                    itemSharedType = itemSharedType,
                    itemTypeFilter = itemTypeFilter,
                    includeHidden = includeHidden
                )

                hasQuery -> buildPagingLikeQueryParts(
                    userIds = userIds,
                    likeQuery = trimmedQuery,
                    sortBy = effectiveSortBy,
                    shareIds = shareIds,
                    folderIds = resolveFolderIdsForSearch(folderOwnerUserId, shareIds, folderId),
                    itemState = itemState,
                    itemSharedType = itemSharedType,
                    itemTypeFilter = itemTypeFilter,
                    includeHidden = includeHidden
                )

                else -> buildPagingGetAllQueryParts(
                    userIds = userIds,
                    sortBy = effectiveSortBy,
                    shareIds = shareIds,
                    folderId = folderId,
                    itemState = itemState,
                    itemSharedType = itemSharedType,
                    itemTypeFilter = itemTypeFilter,
                    includeHidden = includeHidden,
                    restrictToRootFolder = restrictToRootFolder
                )
            }
            emitAll(buildPager(queryParts, useFts, pagingConfig))
        }
    }

    override fun getItemsAndFolders(
        userId: UserId,
        shareId: ShareId,
        parentFolderId: FolderId?,
        sortBy: SearchSortBy
    ): Flow<PagingData<IndexedRow>> {
        val queryParts = buildPagingMixedQueryParts(userId, shareId, parentFolderId, sortBy)
        return Pager(
            config = PagingConfig(
                pageSize = PAGE_SIZE,
                prefetchDistance = PREFETCH_DISTANCE,
                enablePlaceholders = false,
                initialLoadSize = INITIAL_LOAD_SIZE
            ),
            pagingSourceFactory = {
                SearchRowsPagingSource(
                    itemContentSerializer = itemContentSerializer,
                    searchDbInvalidationTracker = searchInvalidationTracker,
                    searchDao = searchDao,
                    localItemDataSource = localItemDataSource,
                    encryptionContextProvider = encryptionContextProvider,
                    baseQuery = queryParts.queryString,
                    queryArgs = queryParts.args,
                    pageSize = PAGE_SIZE,
                    initialLoadSize = INITIAL_LOAD_SIZE,
                    appDispatchers = appDispatchers
                )
            }
        ).flow
    }

    override suspend fun refreshFolders(userId: UserId, shareId: ShareId) {
        withContext(appDispatchers.io) {
            val folders = localFolderDataSource.observeAllFolders(userId, shareId).first()
            val decrypted = encryptionContextProvider.withEncryptionContext {
                folders.toDomain(this, itemContentSerializer)
            }
            val entities = decrypted.map { folder ->
                SearchFolderEntity(
                    userId = userId.id,
                    shareId = shareId.id,
                    folderId = folder.folderId.id,
                    parentFolderId = folder.parentFolderId?.id,
                    name = folder.name,
                    createTime = folder.createTime.epochSeconds
                )
            }
            val existing = searchDao.getFoldersForShare(shareId.id).toSet()
            val changed = entities.filter { it !in existing }
            val keepIds = entities.map { it.folderId }.toSet()
            val hasStale = existing.any { it.folderId !in keepIds }

            if (changed.isNotEmpty()) {
                searchDao.upsertFolders(changed)
            }
            if (hasStale) {
                searchDao.deleteFoldersNotIn(shareId.id, keepIds.toList())
            }
        }
    }

    override suspend fun upsertFolder(userId: UserId, folder: Folder) {
        withContext(appDispatchers.io) {
            searchDao.upsertFolders(
                listOf(
                    SearchFolderEntity(
                        userId = userId.id,
                        shareId = folder.shareId.id,
                        folderId = folder.folderId.id,
                        parentFolderId = folder.parentFolderId?.id,
                        name = folder.name,
                        createTime = folder.createTime.epochSeconds
                    )
                )
            )
        }
    }

    override suspend fun removeFolders(shareId: ShareId, folderIds: List<FolderId>) {
        withContext(appDispatchers.io) {
            folderIds.map { it.id }.chunked(REMOVE_FOLDERS_CHUNK_SIZE).forEach { chunk ->
                searchDao.deleteFoldersByIds(shareId.id, chunk)
            }
        }
    }

    private fun buildPager(
        queryParts: QueryParts,
        useFts: Boolean,
        pagingConfig: PagingConfig
    ): Flow<PagingData<Item>> = Pager(
        config = pagingConfig,
        pagingSourceFactory = {
            SearchItemsPagingSource(
                itemContentSerializer = itemContentSerializer,
                searchDbInvalidationTracker = searchInvalidationTracker,
                searchDao = searchDao,
                localItemDataSource = localItemDataSource,
                encryptionContextProvider = encryptionContextProvider,
                baseQuery = queryParts.queryString,
                queryArgs = queryParts.args,
                useFts = useFts,
                pageSize = PAGE_SIZE,
                initialLoadSize = INITIAL_LOAD_SIZE,
                appDispatchers = appDispatchers
            )
        }
    ).flow

    override fun observeItemTypeCounts(
        userIds: List<UserId>,
        shareIds: List<ShareId>?,
        folderId: FolderId?,
        itemState: ItemState?,
        itemSharedType: ItemSharedType?,
        query: String?,
        includeHidden: Boolean,
        restrictToRootFolder: Boolean
    ): Flow<ItemTypeCounts> {
        val folderOwnerUserId = userIds.firstOrNull() ?: return flowOf(ItemTypeCounts.EMPTY)
        val trimmedQuery = query?.trim().orEmpty()
        val hasQuery = trimmedQuery.isNotBlank()
        val useFts = hasQuery && FtsQueryBuilder.hasMatchableToken(trimmedQuery)
        val ftsQuery = if (useFts) FtsQueryBuilder.build(trimmedQuery) else null
        val likeQuery = if (hasQuery && !useFts) trimmedQuery else null

        return flow {
            // Failing open on a folder scope is worse than failing to find synced folder rows,
            // so keep the requested folder itself if it has no resolved descendants.
            val folderIds = folderId?.let { fid ->
                if (hasQuery && !shareIds.isNullOrEmpty()) {
                    localFolderDataSource.getDescendantFolderIds(folderOwnerUserId, shareIds.first(), fid)
                        .ifEmpty { listOf(fid) }
                } else {
                    listOf(fid)
                }
            }
            val sqlQuery = buildItemTypeCountQuery(
                userIds = userIds,
                shareIds = shareIds,
                folderIds = folderIds,
                itemState = itemState,
                itemSharedType = itemSharedType,
                ftsQuery = ftsQuery,
                likeQuery = likeQuery,
                includeHidden = includeHidden,
                restrictToRootFolder = restrictToRootFolder
            )
            emitAll(searchDao.countByItemType(sqlQuery).map { rows -> mapItemTypeCounts(rows) })
        }
    }

    private fun mapItemTypeCounts(rows: List<ItemTypeCountRow>): ItemTypeCounts {
        fun totalOf(vararg types: Int): Int = rows.filter { it.itemType in types }.sumOf { it.count }
        val loginRows = rows.filter { it.itemType == ITEM_TYPE_LOGIN }
        return ItemTypeCounts(
            loginCount = totalOf(ITEM_TYPE_LOGIN),
            loginWithTotpCount = loginRows.firstOrNull { it.hasTotp }?.count ?: 0,
            aliasCount = totalOf(ITEM_TYPE_ALIAS),
            noteCount = totalOf(ITEM_TYPE_NOTE),
            creditCardCount = totalOf(ITEM_TYPE_CREDIT_CARD),
            identityCount = totalOf(ITEM_TYPE_IDENTITY),
            customCount = totalOf(ITEM_TYPE_CUSTOM, ITEM_TYPE_WIFI_NETWORK, ITEM_TYPE_SSH_KEY)
        )
    }

    @SuppressWarnings("LongParameterList")
    private fun buildItemTypeCountQuery(
        userIds: List<UserId>,
        shareIds: List<ShareId>?,
        folderIds: List<FolderId>?,
        itemState: ItemState?,
        itemSharedType: ItemSharedType?,
        ftsQuery: String?,
        likeQuery: String?,
        includeHidden: Boolean,
        restrictToRootFolder: Boolean
    ): SimpleSQLiteQuery {
        val args = mutableListOf<Any>()

        val sb = StringBuilder()
        sb.append(
            """
                SELECT item_type AS itemType, has_totp AS hasTotp, COUNT(*) AS count
                FROM search_items
                WHERE user_id IN (${userIds.placeholders()})
            """.trimIndent()
        )
        args.addAll(userIds.map { it.id })

        if (!includeHidden) {
            sb.append(" AND is_hidden = 0")
        }

        // Filter by FTS query if provided, otherwise fall back to a LIKE scan for short queries
        // the trigram tokenizer can't match.
        if (!ftsQuery.isNullOrBlank()) {
            sb.append(" AND rowid IN (SELECT rowid FROM search_items_fts WHERE search_items_fts MATCH ?)")
            args.add(ftsQuery)
        } else if (!likeQuery.isNullOrBlank()) {
            val likePattern = "%${likeQuery.escapeLikePattern()}%"
            sb.append(" AND (title LIKE ? ESCAPE '\\' OR subtitle LIKE ? ESCAPE '\\')")
            args.add(likePattern)
            args.add(likePattern)
        }

        // Filter by itemState
        val stateValue = itemState?.toInt() ?: ItemState.Active.toInt()
        sb.append(" AND item_state = ?")
        args.add(stateValue)

        // Filter by shareIds
        if (shareIds != null && shareIds.isNotEmpty()) {
            sb.append(" AND share_id IN (${shareIds.placeholders()})")
            args.addAll(shareIds.map { it.id })
        }

        val rootOnly = ftsQuery == null && likeQuery == null && restrictToRootFolder
        if (folderIds != null && folderIds.isNotEmpty()) {
            sb.append(" AND folder_id IN (${folderIds.placeholders()})")
            args.addAll(folderIds.map { it.id })
        } else if (rootOnly) {
            sb.append(" AND folder_id IS NULL")
        }

        // Filter by shared type
        when (itemSharedType) {
            ItemSharedType.SharedByMe -> sb.append(" AND is_shared_by_me = 1")
            ItemSharedType.SharedWithMe -> sb.append(" AND is_shared_with_me = 1")
            null -> { /* No filter */ }
        }

        appendCrossShareDedupe(
            sb = sb,
            args = args,
            outerTable = SearchItemEntity.TABLE,
            scope = DedupeScope(
                userIds = userIds,
                shareIds = shareIds,
                folderIds = folderIds,
                rootOnly = rootOnly,
                stateValue = stateValue,
                itemSharedType = itemSharedType,
                includeHidden = includeHidden
            )
        )

        sb.append(" GROUP BY item_type, has_totp")

        return SimpleSQLiteQuery(sb.toString(), args.toTypedArray())
    }

    @SuppressWarnings("LongMethod", "LongParameterList")
    internal fun buildPagingSearchQueryParts(
        userIds: List<UserId>,
        ftsQuery: String,
        sortBy: SearchSortBy,
        shareIds: List<ShareId>?,
        folderIds: List<FolderId>?,
        itemState: ItemState?,
        itemSharedType: ItemSharedType?,
        itemTypeFilter: ItemTypeFilter,
        includeHidden: Boolean
    ): QueryParts {
        val args = mutableListOf<Any>()
        val useRelevance = sortBy == SearchSortBy.RELEVANCE

        val sb = StringBuilder()
        if (useRelevance) {
            // JOIN the FTS table so bm25() is available for ranking.
            sb.append(
                """
                    SELECT si.user_id AS userId, si.share_id AS shareId, si.item_id AS itemId
                    FROM search_items si
                    JOIN search_items_fts ON search_items_fts.rowid = si.rowId
                    WHERE search_items_fts MATCH ?
                    AND si.user_id IN (${userIds.placeholders()})
                """.trimIndent()
            )
        } else {
            sb.append(
                """
                    SELECT si.user_id AS userId, si.share_id AS shareId, si.item_id AS itemId
                    FROM search_items si
                    WHERE si.rowId IN (
                        SELECT rowid FROM search_items_fts WHERE search_items_fts MATCH ?
                    )
                    AND si.user_id IN (${userIds.placeholders()})
                """.trimIndent()
            )
        }
        args.add(ftsQuery)
        args.addAll(userIds.map { it.id })

        if (!includeHidden) {
            sb.append(" AND si.is_hidden = 0")
        }

        // Filter by itemState
        val stateValue = itemState?.toInt() ?: ItemState.Active.toInt()
        sb.append(" AND si.item_state = ?")
        args.add(stateValue)

        // Filter by shareIds
        if (!shareIds.isNullOrEmpty()) {
            val placeholders = shareIds.joinToString(",") { "?" }
            sb.append(" AND si.share_id IN ($placeholders)")
            args.addAll(shareIds.map { it.id })
        }

        if (!folderIds.isNullOrEmpty()) {
            val placeholders = folderIds.joinToString(",") { "?" }
            sb.append(" AND si.folder_id IN ($placeholders)")
            args.addAll(folderIds.map { it.id })
        }

        // Filter by shared type
        when (itemSharedType) {
            ItemSharedType.SharedByMe -> sb.append(" AND si.is_shared_by_me = 1")
            ItemSharedType.SharedWithMe -> sb.append(" AND si.is_shared_with_me = 1")
            null -> { /* No filter */ }
        }

        // Filter by item type
        appendItemTypeFilter(sb, args, itemTypeFilter, "si.")

        appendCrossShareDedupe(
            sb = sb,
            args = args,
            outerTable = "si",
            scope = DedupeScope(
                userIds = userIds,
                shareIds = shareIds,
                folderIds = folderIds,
                rootOnly = false,
                stateValue = stateValue,
                itemSharedType = itemSharedType,
                includeHidden = includeHidden
            )
        )

        // Add sorting (bm25 ascending = most relevant first)
        if (useRelevance) {
            sb.append(" ORDER BY bm25(search_items_fts)")
        } else {
            sb.append(getSortClause(sortBy))
        }

        return QueryParts(sb.toString(), args.toTypedArray())
    }

    @SuppressWarnings("LongParameterList")
    internal fun buildPagingGetAllQueryParts(
        userIds: List<UserId>,
        sortBy: SearchSortBy,
        shareIds: List<ShareId>?,
        folderId: FolderId?,
        itemState: ItemState?,
        itemSharedType: ItemSharedType?,
        itemTypeFilter: ItemTypeFilter,
        includeHidden: Boolean,
        restrictToRootFolder: Boolean
    ): QueryParts {
        val parts = buildGetAllFilterParts(
            selectClause = "user_id AS userId, share_id AS shareId, item_id AS itemId",
            userIds = userIds,
            shareIds = shareIds,
            folderId = folderId,
            itemState = itemState,
            itemSharedType = itemSharedType,
            itemTypeFilter = itemTypeFilter,
            includeHidden = includeHidden,
            restrictToRootFolder = restrictToRootFolder
        )
        return QueryParts(parts.queryString + getSortClause(sortBy), parts.args)
    }

    internal fun buildPagingMixedQueryParts(
        userId: UserId,
        shareId: ShareId,
        parentFolderId: FolderId?,
        sortBy: SearchSortBy
    ): QueryParts {
        val itemParts = buildGetAllFilterParts(
            selectClause = "0 AS kind, user_id AS userId, share_id AS shareId, item_id AS id, " +
                "title AS sortTitle, create_time AS sortCreate, " +
                "MAX(COALESCE(last_autofill_time, 0), modify_time) AS sortRecent",
            userIds = listOf(userId),
            shareIds = listOf(shareId),
            folderId = parentFolderId,
            itemState = ItemState.Active,
            itemSharedType = null,
            itemTypeFilter = ItemTypeFilter.All,
            includeHidden = true,
            restrictToRootFolder = parentFolderId == null
        )

        val needsActivity = sortBy == SearchSortBy.MOST_RECENT
        val activity = if (needsActivity) FOLDER_ACTIVITY_SQL else "0"
        val args = mutableListOf<Any>()
        args.addAll(itemParts.args)

        val sb = StringBuilder()
        sb.append("SELECT kind, userId, shareId, id FROM (")
        sb.append(itemParts.queryString)
        sb.append(
            " UNION ALL SELECT 1 AS kind, f.user_id AS userId, f.share_id AS shareId, " +
                "f.folder_id AS id, f.name AS sortTitle, 0 AS sortCreate, $activity AS sortRecent " +
                "FROM search_folders f WHERE f.user_id = ? AND f.share_id = ?"
        )
        args.add(userId.id)
        args.add(shareId.id)
        if (parentFolderId != null) {
            sb.append(" AND f.parent_folder_id = ?")
            args.add(parentFolderId.id)
        } else {
            sb.append(
                " AND (f.parent_folder_id IS NULL OR f.parent_folder_id NOT IN " +
                    "(SELECT folder_id FROM search_folders WHERE share_id = ?))"
            )
            args.add(shareId.id)
        }
        sb.append(")")
        sb.append(getMixedSortClause(sortBy))
        return QueryParts(sb.toString(), args.toTypedArray())
    }

    private fun getMixedSortClause(sortBy: SearchSortBy): String = when (sortBy) {
        SearchSortBy.TITLE_ASC ->
            " ORDER BY sortTitle COLLATE NOCASE ASC, kind DESC, id ASC"

        SearchSortBy.TITLE_DESC ->
            " ORDER BY sortTitle COLLATE NOCASE DESC, kind DESC, id ASC"

        SearchSortBy.CREATION_DATE_ASC ->
            " ORDER BY kind DESC, CASE WHEN kind = 1 THEN sortTitle END COLLATE NOCASE ASC, " +
                "CASE WHEN kind = 0 THEN sortCreate END ASC, id ASC"

        SearchSortBy.CREATION_DATE_DESC ->
            " ORDER BY kind DESC, CASE WHEN kind = 1 THEN sortTitle END COLLATE NOCASE ASC, " +
                "CASE WHEN kind = 0 THEN sortCreate END DESC, id ASC"

        SearchSortBy.MODIFICATION_DATE_DESC,
        SearchSortBy.MOST_RECENT,
        SearchSortBy.RELEVANCE ->
            " ORDER BY sortRecent DESC, kind ASC, CASE WHEN kind = 1 THEN sortTitle END COLLATE NOCASE ASC, id ASC"
    }

    @SuppressWarnings("LongMethod", "LongParameterList")
    private fun buildGetAllFilterParts(
        selectClause: String,
        userIds: List<UserId>,
        shareIds: List<ShareId>?,
        folderId: FolderId?,
        itemState: ItemState?,
        itemSharedType: ItemSharedType?,
        itemTypeFilter: ItemTypeFilter,
        includeHidden: Boolean,
        restrictToRootFolder: Boolean
    ): QueryParts {
        val args = mutableListOf<Any>()

        val sb = StringBuilder()
        sb.append(
            """
                SELECT $selectClause
                FROM search_items
                WHERE user_id IN (${userIds.placeholders()})
            """.trimIndent()
        )
        args.addAll(userIds.map { it.id })

        if (!includeHidden) {
            sb.append(" AND is_hidden = 0")
        }

        // Filter by itemState
        val stateValue = itemState?.toInt() ?: ItemState.Active.toInt()
        sb.append(" AND item_state = ?")
        args.add(stateValue)

        // Filter by shareIds
        if (!shareIds.isNullOrEmpty()) {
            val placeholders = shareIds.joinToString(",") { "?" }
            sb.append(" AND share_id IN ($placeholders)")
            args.addAll(shareIds.map { it.id })
        }

        if (folderId != null) {
            sb.append(" AND folder_id = ?")
            args.add(folderId.id)
        } else if (restrictToRootFolder) {
            sb.append(" AND folder_id IS NULL")
        }

        // Filter by shared type
        when (itemSharedType) {
            ItemSharedType.SharedByMe -> sb.append(" AND is_shared_by_me = 1")
            ItemSharedType.SharedWithMe -> sb.append(" AND is_shared_with_me = 1")
            null -> { /* No filter */ }
        }

        // Filter by item type
        appendItemTypeFilter(sb, args, itemTypeFilter, "")

        appendCrossShareDedupe(
            sb = sb,
            args = args,
            outerTable = SearchItemEntity.TABLE,
            scope = DedupeScope(
                userIds = userIds,
                shareIds = shareIds,
                folderIds = folderId?.let(::listOf),
                rootOnly = folderId == null && restrictToRootFolder,
                stateValue = stateValue,
                itemSharedType = itemSharedType,
                includeHidden = includeHidden
            )
        )

        return QueryParts(sb.toString(), args.toTypedArray())
    }

    /**
     * LIKE-based fallback for queries the trigram FTS tokenizer can't match (tokens shorter
     * than 3 chars), scanning title/subtitle directly instead of the FTS index.
     */
    @SuppressWarnings("LongMethod", "LongParameterList")
    private fun buildPagingLikeQueryParts(
        userIds: List<UserId>,
        likeQuery: String,
        sortBy: SearchSortBy,
        shareIds: List<ShareId>?,
        folderIds: List<FolderId>?,
        itemState: ItemState?,
        itemSharedType: ItemSharedType?,
        itemTypeFilter: ItemTypeFilter,
        includeHidden: Boolean
    ): QueryParts {
        val args = mutableListOf<Any>()
        val likePattern = "%${likeQuery.escapeLikePattern()}%"

        val sb = StringBuilder()
        sb.append(
            """
                SELECT user_id AS userId, share_id AS shareId, item_id AS itemId
                FROM search_items
                WHERE user_id IN (${userIds.placeholders()})
                  AND (title LIKE ? ESCAPE '\' OR subtitle LIKE ? ESCAPE '\')
            """.trimIndent()
        )
        args.addAll(userIds.map { it.id })
        args.add(likePattern)
        args.add(likePattern)

        if (!includeHidden) {
            sb.append(" AND is_hidden = 0")
        }

        // Filter by itemState
        val stateValue = itemState?.toInt() ?: ItemState.Active.toInt()
        sb.append(" AND item_state = ?")
        args.add(stateValue)

        // Filter by shareIds
        if (!shareIds.isNullOrEmpty()) {
            val placeholders = shareIds.joinToString(",") { "?" }
            sb.append(" AND share_id IN ($placeholders)")
            args.addAll(shareIds.map { it.id })
        }

        if (!folderIds.isNullOrEmpty()) {
            val placeholders = folderIds.joinToString(",") { "?" }
            sb.append(" AND folder_id IN ($placeholders)")
            args.addAll(folderIds.map { it.id })
        }

        // Filter by shared type
        when (itemSharedType) {
            ItemSharedType.SharedByMe -> sb.append(" AND is_shared_by_me = 1")
            ItemSharedType.SharedWithMe -> sb.append(" AND is_shared_with_me = 1")
            null -> { /* No filter */ }
        }

        // Filter by item type
        appendItemTypeFilter(sb, args, itemTypeFilter, "")

        appendCrossShareDedupe(
            sb = sb,
            args = args,
            outerTable = SearchItemEntity.TABLE,
            scope = DedupeScope(
                userIds = userIds,
                shareIds = shareIds,
                folderIds = folderIds,
                rootOnly = false,
                stateValue = stateValue,
                itemSharedType = itemSharedType,
                includeHidden = includeHidden
            )
        )

        // Add sorting (no bm25 relevance available for a plain LIKE scan)
        sb.append(getSortClause(sortBy))

        return QueryParts(sb.toString(), args.toTypedArray())
    }

    private fun List<*>.placeholders(): String = joinToString(",") { "?" }

    private fun appendCrossShareDedupe(
        sb: StringBuilder,
        args: MutableList<Any>,
        outerTable: String,
        scope: DedupeScope
    ) {
        val userIds = scope.userIds
        if (userIds.size < 2) return

        sb.append(" AND NOT EXISTS (SELECT 1 FROM search_items dup")
        sb.append(" WHERE dup.item_id = $outerTable.item_id")
        sb.append(" AND dup.user_id IN (${userIds.placeholders()})")
        args.addAll(userIds.map { it.id })
        sb.append(" AND dup.item_state = ?")
        args.add(scope.stateValue)
        if (!scope.includeHidden) {
            sb.append(" AND dup.is_hidden = 0")
        }
        scope.shareIds?.takeIf { it.isNotEmpty() }?.let { shareIds ->
            sb.append(" AND dup.share_id IN (${shareIds.placeholders()})")
            args.addAll(shareIds.map { it.id })
        }
        val folderIds = scope.folderIds
        if (!folderIds.isNullOrEmpty()) {
            sb.append(" AND dup.folder_id IN (${folderIds.placeholders()})")
            args.addAll(folderIds.map { it.id })
        } else if (scope.rootOnly) {
            sb.append(" AND dup.folder_id IS NULL")
        }
        when (scope.itemSharedType) {
            ItemSharedType.SharedByMe -> sb.append(" AND dup.is_shared_by_me = 1")
            ItemSharedType.SharedWithMe -> sb.append(" AND dup.is_shared_with_me = 1")
            null -> { /* No filter */ }
        }
        sb.append(" AND (dup.is_shared_with_me < $outerTable.is_shared_with_me")
        sb.append(" OR (dup.is_shared_with_me = $outerTable.is_shared_with_me AND dup.rowId < $outerTable.rowId)))")
    }

    private fun String.escapeLikePattern(): String = this
        .replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_")

    private data class DedupeScope(
        val userIds: List<UserId>,
        val shareIds: List<ShareId>?,
        val folderIds: List<FolderId>?,
        val rootOnly: Boolean,
        val stateValue: Int,
        val itemSharedType: ItemSharedType?,
        val includeHidden: Boolean
    )

    internal data class QueryParts(
        val queryString: String,
        val args: Array<Any>
    )

    companion object {
        private const val TAG = "SearchIndexRepositoryImpl"
        private const val REBUILD_PAGE_SIZE = 50
        private const val REMOVE_FOLDERS_CHUNK_SIZE = 500

        // Item type constants matching ItemCategory values
        private const val ITEM_TYPE_LOGIN = 0
        private const val ITEM_TYPE_ALIAS = 1
        private const val ITEM_TYPE_NOTE = 2
        private const val ITEM_TYPE_CREDIT_CARD = 4
        private const val ITEM_TYPE_IDENTITY = 5
        private const val ITEM_TYPE_CUSTOM = 6
        private const val ITEM_TYPE_WIFI_NETWORK = 7
        private const val ITEM_TYPE_SSH_KEY = 8
        private const val PAGE_SIZE = 30
        private const val PREFETCH_DISTANCE = 10
        private const val INITIAL_LOAD_SIZE = 60

        private const val FOLDER_ACTIVITY_SQL =
            "COALESCE((WITH RECURSIVE sub(fid) AS (" +
                "SELECT f.folder_id UNION " +
                "SELECT c.folder_id FROM search_folders c JOIN sub ON c.parent_folder_id = sub.fid " +
                "AND c.share_id = f.share_id) " +
                "SELECT MAX(t) FROM (" +
                "SELECT i.modify_time AS t FROM search_items i " +
                "WHERE i.share_id = f.share_id AND i.item_state = 0 " +
                "AND i.folder_id IN (SELECT fid FROM sub) " +
                "UNION ALL " +
                "SELECT s.create_time AS t FROM search_folders s " +
                "WHERE s.share_id = f.share_id AND s.create_time > 0 " +
                "AND s.folder_id IN (SELECT fid FROM sub))), " +
                "9223372036854775807)"
    }
}
