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

package proton.android.pass.data.impl.local.search

import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.room.InvalidationTracker
import androidx.sqlite.db.SimpleSQLiteQuery
import kotlinx.coroutines.withContext
import proton.android.pass.common.api.AppDispatchers
import proton.android.pass.commonrust.api.ItemContentSerializer
import proton.android.pass.crypto.api.context.EncryptionContextProvider
import proton.android.pass.data.api.repositories.IndexedRow
import proton.android.pass.data.impl.extensions.toDomain
import proton.android.pass.data.impl.local.LocalItemDataSource
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ShareId
import proton.android.pass.log.api.PassLogger
import java.util.concurrent.atomic.AtomicBoolean

class SearchRowsPagingSource(
    private val itemContentSerializer: ItemContentSerializer,
    private val searchDbInvalidationTracker: InvalidationTracker,
    private val searchDao: SearchDao,
    private val localItemDataSource: LocalItemDataSource,
    private val encryptionContextProvider: EncryptionContextProvider,
    private val baseQuery: String,
    private val queryArgs: Array<Any>,
    private val pageSize: Int,
    private val initialLoadSize: Int,
    private val appDispatchers: AppDispatchers
) : PagingSource<Int, IndexedRow>() {

    private val observer = object : InvalidationTracker.Observer(OBSERVED_TABLES) {
        override fun onInvalidated(tables: Set<String>) {
            invalidate()
        }
    }

    private val observerRegistered = AtomicBoolean(false)

    init {
        registerInvalidatedCallback {
            searchDbInvalidationTracker.removeObserver(observer)
        }
    }

    private suspend fun registerObserverOnce() {
        if (observerRegistered.get()) return
        withContext(appDispatchers.io) {
            if (observerRegistered.compareAndSet(false, true)) {
                searchDbInvalidationTracker.addObserver(observer)
                if (invalid) {
                    searchDbInvalidationTracker.removeObserver(observer)
                }
            }
        }
    }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, IndexedRow> {
        registerObserverOnce()
        val page = params.key ?: 0
        val offset = if (page == 0) 0 else initialLoadSize + (page - 1) * pageSize

        return runCatching {
            val sqlQuery = SimpleSQLiteQuery(
                "$baseQuery LIMIT ${params.loadSize} OFFSET $offset",
                queryArgs
            )
            val rows = searchDao.searchRowsPage(sqlQuery)

            if (rows.isEmpty()) {
                return@runCatching LoadResult.Page<Int, IndexedRow>(
                    data = emptyList(),
                    prevKey = if (page == 0) null else page - 1,
                    nextKey = null
                )
            }

            val itemRows = rows.filter { it.kind == KIND_ITEM }
                .map { SearchIdRow(it.userId, it.shareId, it.id) }
            val entities = if (itemRows.isEmpty()) {
                emptyList()
            } else {
                localItemDataSource.getOrderedEntities(itemRows)
            }
            val itemsByKey = encryptionContextProvider.withEncryptionContext {
                entities.toDomain(this, itemContentSerializer)
            }.associateBy { Triple(it.userId.id, it.shareId.id, it.id.id) }

            val data = rows.mapNotNull { row ->
                if (row.kind == KIND_FOLDER) {
                    IndexedRow.FolderRow(ShareId(row.shareId), FolderId(row.id))
                } else {
                    itemsByKey[Triple(row.userId, row.shareId, row.id)]?.let(IndexedRow::ItemRow)
                }
            }

            LoadResult.Page(
                data = data,
                prevKey = if (page == 0) null else page - 1,
                nextKey = if (rows.size < params.loadSize) null else page + 1
            )
        }.getOrElse { e ->
            PassLogger.w(TAG, "Error loading page")
            PassLogger.w(TAG, e)
            LoadResult.Error(e)
        }
    }

    override fun getRefreshKey(state: PagingState<Int, IndexedRow>): Int? {
        return state.anchorPosition?.let { anchorPosition ->
            state.closestPageToPosition(anchorPosition)?.prevKey?.plus(1)
                ?: state.closestPageToPosition(anchorPosition)?.nextKey?.minus(1)
        }
    }

    companion object {
        const val KIND_ITEM = 0
        const val KIND_FOLDER = 1
        private const val TAG = "SearchRowsPagingSource"
        private val OBSERVED_TABLES = arrayOf("search_items", "search_folders")
    }
}
