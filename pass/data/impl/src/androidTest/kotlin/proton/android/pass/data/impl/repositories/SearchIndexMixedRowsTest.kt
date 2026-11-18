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

import androidx.room.Room
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import proton.android.pass.common.fakes.FakeAppDispatchers
import proton.android.pass.commonrust.fakes.FakeItemContentSerializer
import proton.android.pass.crypto.fakes.context.FakeEncryptionContextProvider
import proton.android.pass.data.api.repositories.SearchSortBy
import proton.android.pass.data.impl.fakes.FakeLocalFolderDataSource
import proton.android.pass.data.impl.fakes.FakeLocalItemDataSource
import proton.android.pass.data.impl.fakes.FakeLocalShareDataSource
import proton.android.pass.data.impl.local.search.SearchDao
import proton.android.pass.data.impl.local.search.SearchDatabase
import proton.android.pass.data.impl.local.search.SearchFolderEntity
import proton.android.pass.data.impl.local.search.SearchFtsCallback
import proton.android.pass.data.impl.local.search.SearchItemEntity
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.UserId
import proton.android.pass.preferences.FakeInternalSettingsRepository
import javax.crypto.KeyGenerator

@RunWith(AndroidJUnit4::class)
class SearchIndexMixedRowsTest {

    private lateinit var database: SearchDatabase
    private lateinit var dao: SearchDao
    private lateinit var repository: SearchIndexRepositoryImpl

    @Before
    fun setup() = runTest {
        System.loadLibrary("sqlcipher")
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey().encoded
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SearchDatabase::class.java
        )
            .openHelperFactory(SupportOpenHelperFactory(key))
            .fallbackToDestructiveMigration()
            .addCallback(SearchFtsCallback)
            .build()
        dao = database.searchDao()
        repository = SearchIndexRepositoryImpl(
            searchInvalidationTracker = database.invalidationTracker,
            searchDao = dao,
            localItemDataSource = FakeLocalItemDataSource(),
            localShareDataSource = FakeLocalShareDataSource(),
            encryptionContextProvider = FakeEncryptionContextProvider(),
            internalSettingsRepository = FakeInternalSettingsRepository(),
            appDispatchers = FakeAppDispatchers(),
            localFolderDataSource = FakeLocalFolderDataSource(),
            itemContentSerializer = FakeItemContentSerializer()
        )
        seed()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun rootTitleAscendingInterleavesFoldersAndItems() = runTest {
        assertThat(rows(SearchSortBy.TITLE_ASC, null)).containsExactly(
            ITEM_ALPHA,
            FOLDER_APPLE,
            FOLDER_BANANA,
            ITEM_BETA,
            FOLDER_EEL,
            FOLDER_ZED
        ).inOrder()
    }

    @Test
    fun rootTitleDescendingReversesTheInterleaving() = runTest {
        assertThat(rows(SearchSortBy.TITLE_DESC, null)).containsExactly(
            FOLDER_ZED,
            FOLDER_EEL,
            ITEM_BETA,
            FOLDER_BANANA,
            FOLDER_APPLE,
            ITEM_ALPHA
        ).inOrder()
    }

    @Test
    fun rootCreationAscendingPutsFoldersFirstThenItemsByDate() = runTest {
        assertThat(rows(SearchSortBy.CREATION_DATE_ASC, null)).containsExactly(
            FOLDER_APPLE,
            FOLDER_BANANA,
            FOLDER_EEL,
            FOLDER_ZED,
            ITEM_BETA,
            ITEM_ALPHA
        ).inOrder()
    }

    @Test
    fun rootCreationDescendingPutsFoldersFirstThenItemsByDate() = runTest {
        assertThat(rows(SearchSortBy.CREATION_DATE_DESC, null)).containsExactly(
            FOLDER_APPLE,
            FOLDER_BANANA,
            FOLDER_EEL,
            FOLDER_ZED,
            ITEM_ALPHA,
            ITEM_BETA
        ).inOrder()
    }

    @Test
    fun rootMostRecentUsesActiveSubtreeActivityAndIgnoresTrashedItems() = runTest {
        assertThat(rows(SearchSortBy.MOST_RECENT, null)).containsExactly(
            FOLDER_BANANA,
            FOLDER_EEL,
            FOLDER_ZED,
            FOLDER_APPLE,
            ITEM_ALPHA,
            ITEM_BETA
        ).inOrder()
    }

    @Test
    fun rootScopeIncludesFoldersWhoseParentIsMissing() = runTest {
        assertThat(rows(SearchSortBy.TITLE_ASC, null)).contains(FOLDER_ZED)
        assertThat(rows(SearchSortBy.TITLE_ASC, null)).containsNoneOf(FOLDER_CHERRY, FOLDER_DATE)
    }

    @Test
    fun rootScopeExcludesItemsStoredInsideFolders() = runTest {
        assertThat(rows(SearchSortBy.TITLE_ASC, null))
            .containsNoneOf(ITEM_IN_APPLE, ITEM_IN_DATE, ITEM_TRASHED_IN_BANANA)
    }

    @Test
    fun subfolderScopeListsDirectChildrenOnly() = runTest {
        assertThat(rows(SearchSortBy.TITLE_ASC, FolderId(FOLDER_APPLE))).containsExactly(
            FOLDER_CHERRY,
            ITEM_IN_APPLE
        ).inOrder()
        assertThat(rows(SearchSortBy.TITLE_ASC, FolderId(FOLDER_CHERRY)))
            .containsExactly(FOLDER_DATE)
    }

    @Test
    fun subfolderMostRecentRollsDescendantActivityIntoParentFolder() = runTest {
        assertThat(rows(SearchSortBy.MOST_RECENT, FolderId(FOLDER_APPLE))).containsExactly(
            FOLDER_CHERRY,
            ITEM_IN_APPLE
        ).inOrder()
    }

    @Test
    fun mostRecentTerminatesWhenFoldersFormACycle() = runTest {
        dao.upsertFolders(
            listOf(
                folder(id = "cycle-a", name = "CycleA", parent = "cycle-b"),
                folder(id = "cycle-b", name = "CycleB", parent = "cycle-a")
            )
        )

        assertThat(rows(SearchSortBy.MOST_RECENT, FolderId("cycle-a"))).containsExactly("cycle-b")
    }

    @Test
    fun mostRecentFallsBackToFolderCreationTimeWhenSubtreeHasNoItems() = runTest {
        dao.upsertFolders(
            listOf(
                folder(id = "fresh", name = "Fresh", create = 800),
                folder(id = "stale", name = "Stale", create = 150)
            )
        )

        assertThat(rows(SearchSortBy.MOST_RECENT, null)).containsAtLeast(
            "fresh",
            ITEM_ALPHA,
            "stale",
            ITEM_BETA
        ).inOrder()
    }

    @Test
    fun mostRecentIgnoresCreationTimeOlderThanSubtreeItems() = runTest {
        dao.upsertFolders(listOf(folder(id = FOLDER_APPLE, name = "Apple", create = 10)))

        val ids = rows(SearchSortBy.MOST_RECENT, null)
        assertThat(ids.indexOf(FOLDER_APPLE)).isLessThan(ids.indexOf(ITEM_ALPHA))
    }

    @Test
    fun mostRecentRollsDescendantCreationTimeIntoParent() = runTest {
        dao.upsertFolders(
            listOf(
                folder(id = "parent", name = "Parent", create = 100),
                folder(id = "child", name = "Child", parent = "parent", create = 700)
            )
        )

        val ids = rows(SearchSortBy.MOST_RECENT, null)
        assertThat(ids.indexOf("parent")).isLessThan(ids.indexOf(ITEM_ALPHA))
    }

    @Test
    fun trashedItemsNeverAppear() = runTest {
        assertThat(rows(SearchSortBy.TITLE_ASC, FolderId(FOLDER_BANANA))).isEmpty()
    }

    @Test
    fun otherSharesAreNotMixedIn() = runTest {
        dao.upsertFolders(listOf(folder(shareId = OTHER_SHARE, id = "foreign-folder", name = "Foreign")))
        dao.upsert(item(shareId = OTHER_SHARE, id = "foreign-item", title = "Foreign item"))

        assertThat(rows(SearchSortBy.TITLE_ASC, null))
            .containsNoneOf("foreign-folder", "foreign-item")
    }

    private suspend fun rows(sortBy: SearchSortBy, parent: FolderId?): List<String> {
        val parts = repository.buildPagingMixedQueryParts(
            userId = UserId(USER),
            shareId = ShareId(SHARE),
            parentFolderId = parent,
            sortBy = sortBy
        )
        return dao.searchRowsPage(SimpleSQLiteQuery(parts.queryString, parts.args)).map { it.id }
    }

    private suspend fun seed() {
        dao.upsertFolders(
            listOf(
                folder(id = FOLDER_APPLE, name = "Apple"),
                folder(id = FOLDER_BANANA, name = "Banana"),
                folder(id = FOLDER_EEL, name = "Eel"),
                folder(id = FOLDER_ZED, name = "Zed", parent = "ghost-parent"),
                folder(id = FOLDER_CHERRY, name = "Cherry", parent = FOLDER_APPLE),
                folder(id = FOLDER_DATE, name = "Date", parent = FOLDER_CHERRY)
            )
        )
        dao.upsertAll(
            listOf(
                item(id = ITEM_BETA, title = "Beta", create = 100, modify = 100),
                item(id = ITEM_ALPHA, title = "alpha", create = 300, modify = 300),
                item(id = ITEM_IN_APPLE, title = "x", folder = FOLDER_APPLE, create = 50, modify = 500),
                item(id = ITEM_IN_DATE, title = "y", folder = FOLDER_DATE, create = 60, modify = 900),
                item(
                    id = ITEM_TRASHED_IN_BANANA,
                    title = "t",
                    folder = FOLDER_BANANA,
                    create = 70,
                    modify = 2000,
                    state = 1
                )
            )
        )
    }

    private fun folder(
        shareId: String = SHARE,
        id: String,
        name: String,
        parent: String? = null,
        create: Long = 0L
    ) = SearchFolderEntity(
        userId = USER,
        shareId = shareId,
        folderId = id,
        parentFolderId = parent,
        name = name,
        createTime = create
    )

    private fun item(
        shareId: String = SHARE,
        id: String,
        title: String,
        folder: String? = null,
        create: Long = 0L,
        modify: Long = 0L,
        state: Int = 0
    ) = SearchItemEntity(
        userId = USER,
        shareId = shareId,
        folderId = folder,
        itemId = id,
        title = title,
        subtitle = null,
        itemType = 1,
        createTime = create,
        modifyTime = modify,
        itemState = state
    )

    private companion object {
        const val USER = "user-a"
        const val SHARE = "share-a"
        const val OTHER_SHARE = "share-b"

        const val FOLDER_APPLE = "folder-apple"
        const val FOLDER_BANANA = "folder-banana"
        const val FOLDER_CHERRY = "folder-cherry"
        const val FOLDER_DATE = "folder-date"
        const val FOLDER_EEL = "folder-eel"
        const val FOLDER_ZED = "folder-zed"

        const val ITEM_ALPHA = "item-alpha"
        const val ITEM_BETA = "item-beta"
        const val ITEM_IN_APPLE = "item-in-apple"
        const val ITEM_IN_DATE = "item-in-date"
        const val ITEM_TRASHED_IN_BANANA = "item-trashed-in-banana"
    }
}
