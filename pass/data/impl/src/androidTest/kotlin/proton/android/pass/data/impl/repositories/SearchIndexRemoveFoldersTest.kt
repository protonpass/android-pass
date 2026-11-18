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
import proton.android.pass.data.impl.fakes.FakeLocalFolderDataSource
import proton.android.pass.data.impl.fakes.FakeLocalItemDataSource
import proton.android.pass.data.impl.fakes.FakeLocalShareDataSource
import proton.android.pass.data.impl.local.search.SearchDao
import proton.android.pass.data.impl.local.search.SearchDatabase
import proton.android.pass.data.impl.local.search.SearchFolderEntity
import proton.android.pass.data.impl.local.search.SearchFtsCallback
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ShareId
import proton.android.pass.preferences.FakeInternalSettingsRepository
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import javax.crypto.KeyGenerator

@RunWith(AndroidJUnit4::class)
class SearchIndexRemoveFoldersTest {

    private lateinit var database: SearchDatabase
    private lateinit var dao: SearchDao
    private lateinit var repository: SearchIndexRepositoryImpl
    private val callbackExecutor = Executors.newSingleThreadExecutor()
    private val deleteByIdsArgCounts = CopyOnWriteArrayList<Int>()

    @Before
    fun setup() {
        System.loadLibrary("sqlcipher")
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey().encoded
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SearchDatabase::class.java
        )
            .openHelperFactory(SupportOpenHelperFactory(key))
            .fallbackToDestructiveMigration()
            .addCallback(SearchFtsCallback)
            .setQueryCallback(
                { sql, args ->
                    if (sql.contains("DELETE FROM search_folders") && sql.contains("folder_id IN")) {
                        deleteByIdsArgCounts.add(args.size)
                    }
                },
                callbackExecutor
            )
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
    }

    @After
    fun tearDown() {
        database.close()
        callbackExecutor.shutdown()
    }

    @Test
    fun deleteFoldersByIdsRemovesOnlyTheRequestedFoldersOfTheShare() = runTest {
        dao.upsertFolders(
            listOf(
                folder(SHARE, "keep"),
                folder(SHARE, "drop-1"),
                folder(SHARE, "drop-2"),
                folder(OTHER_SHARE, "drop-1")
            )
        )

        dao.deleteFoldersByIds(SHARE, listOf("drop-1", "drop-2"))

        assertThat(dao.getFoldersForShare(SHARE).map { it.folderId }).containsExactly("keep")
        assertThat(dao.getFoldersForShare(OTHER_SHARE).map { it.folderId }).containsExactly("drop-1")
    }

    @Test
    fun removeFoldersSplitsTheIdsIntoChunksOfAtMostFiveHundred() = runTest {
        val dropped = (0 until MANY_FOLDERS).map { "drop-$it" }
        dao.upsertFolders(dropped.map { folder(SHARE, it) } + folder(SHARE, "keep") + folder(OTHER_SHARE, "drop-0"))
        deleteByIdsArgCounts.clear()

        repository.removeFolders(ShareId(SHARE), dropped.map { FolderId(it) })

        awaitQueryCallbacks()
        assertThat(deleteByIdsArgCounts.sorted()).containsExactly(
            SHARE_ARG + 200,
            SHARE_ARG + 500,
            SHARE_ARG + 500
        ).inOrder()
        assertThat(dao.getFoldersForShare(SHARE).map { it.folderId }).containsExactly("keep")
        assertThat(dao.getFoldersForShare(OTHER_SHARE).map { it.folderId }).containsExactly("drop-0")
    }

    @Test
    fun deleteFoldersNotInWithAnEmptyKeepListClearsTheShareOnly() = runTest {
        dao.upsertFolders(listOf(folder(SHARE, "a"), folder(SHARE, "b"), folder(OTHER_SHARE, "a")))

        dao.deleteFoldersNotIn(SHARE, emptyList())

        assertThat(dao.getFoldersForShare(SHARE)).isEmpty()
        assertThat(dao.getFoldersForShare(OTHER_SHARE).map { it.folderId }).containsExactly("a")
    }

    @Test
    fun removeFoldersWithAnEmptyListLeavesTheIndexUntouched() = runTest {
        dao.upsertFolders(listOf(folder(SHARE, "keep")))

        repository.removeFolders(ShareId(SHARE), emptyList())

        assertThat(dao.getFoldersForShare(SHARE).map { it.folderId }).containsExactly("keep")
    }

    private fun awaitQueryCallbacks() {
        callbackExecutor.submit {}.get()
    }

    private fun folder(shareId: String, id: String) = SearchFolderEntity(
        userId = USER,
        shareId = shareId,
        folderId = id,
        parentFolderId = null,
        name = id,
        createTime = 0L
    )

    private companion object {
        const val USER = "user-a"
        const val SHARE = "share-a"
        const val OTHER_SHARE = "share-b"
        const val MANY_FOLDERS = 1_200
        const val SHARE_ARG = 1
    }
}
