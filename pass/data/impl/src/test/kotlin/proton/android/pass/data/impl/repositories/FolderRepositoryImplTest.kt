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

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import me.proton.core.crypto.common.keystore.EncryptedByteArray
import org.junit.Before
import org.junit.Test
import proton.android.pass.common.fakes.FakeAppDispatchers
import kotlin.test.assertFailsWith
import proton.android.pass.commonrust.fakes.FakeItemContentSerializer
import proton.android.pass.crypto.api.Base64
import proton.android.pass.crypto.fakes.context.FakeEncryptionContext
import proton.android.pass.crypto.fakes.context.FakeEncryptionContextProvider
import proton.android.pass.crypto.fakes.usecases.folders.FakeCreateFolder
import proton.android.pass.crypto.fakes.usecases.folders.FakeMoveFolder
import proton.android.pass.crypto.fakes.usecases.folders.FakeOpenFolder
import proton.android.pass.crypto.fakes.usecases.folders.FakeUpdateFolder
import proton.android.pass.data.impl.fakes.FakeLocalFolderDataSource
import proton.android.pass.data.impl.fakes.FakeLocalFolderKeyDataSource
import proton.android.pass.data.impl.fakes.FakeLocalShareKeyDataSource
import proton.android.pass.data.impl.fakes.FakePassDatabase
import proton.android.pass.data.impl.fakes.FakeRemoteFolderDataSource
import proton.android.pass.data.impl.fakes.FakeShareKeyRepository
import proton.android.pass.data.impl.fakes.mother.FolderApiModelTestFactory
import proton.android.pass.data.impl.fakes.mother.FolderEntityTestFactory
import proton.android.pass.data.impl.fakes.mother.FolderKeyEntityTestFactory
import proton.android.pass.data.fakes.repositories.FakeSearchIndexRepository
import proton.android.pass.data.impl.remote.RemoteFolderDataSource
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.UserId
import proton.android.pass.test.domain.ShareKeyTestFactory

internal class FolderRepositoryImplTest {

    private val userId = UserId("user-id")
    private val shareId = ShareId("share-id")

    private lateinit var localFolderDataSource: FakeLocalFolderDataSource
    private lateinit var localFolderKeyDataSource: FakeLocalFolderKeyDataSource
    private lateinit var localShareKeyDataSource: FakeLocalShareKeyDataSource
    private lateinit var remoteFolderDataSource: FakeRemoteFolderDataSource
    private lateinit var createFolder: FakeCreateFolder
    private lateinit var updateFolder: FakeUpdateFolder
    private lateinit var moveFolder: FakeMoveFolder
    private lateinit var openFolder: FakeOpenFolder
    private lateinit var shareKeyRepository: FakeShareKeyRepository
    private lateinit var searchIndexRepository: FakeSearchIndexRepository
    private lateinit var repository: FolderRepositoryImpl

    @Before
    fun setup() {
        localFolderDataSource = FakeLocalFolderDataSource()
        localFolderKeyDataSource = FakeLocalFolderKeyDataSource()
        localShareKeyDataSource = FakeLocalShareKeyDataSource()
        remoteFolderDataSource = FakeRemoteFolderDataSource()
        createFolder = FakeCreateFolder()
        searchIndexRepository = FakeSearchIndexRepository()
        updateFolder = FakeUpdateFolder()
        moveFolder = FakeMoveFolder()
        openFolder = FakeOpenFolder()
        shareKeyRepository = FakeShareKeyRepository()

        repository = FolderRepositoryImpl(
            itemContentSerializer = FakeItemContentSerializer(),
            appDispatchers = FakeAppDispatchers(),
            localFolderDataSource = localFolderDataSource,
            localFolderKeyDataSource = localFolderKeyDataSource,
            localShareKeyDataSource = localShareKeyDataSource,
            remoteFolderDataSource = remoteFolderDataSource,
            encryptionContextProvider = FakeEncryptionContextProvider(),
            createFolder = createFolder,
            updateFolder = updateFolder,
            moveFolder = moveFolder,
            openFolder = openFolder,
            shareKeyRepository = shareKeyRepository,
            database = FakePassDatabase(),
            searchIndexRepository = searchIndexRepository
        )
    }

    @Test
    fun `observeFoldersByParentId decrypts encrypted content into domain names`() = runTest {
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "root-1",
                name = "Personal",
                parentFolderId = null
            )
        )
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "child-1",
                name = "Nested",
                parentFolderId = "root-1"
            )
        )

        val result = repository.observeFoldersByParentId(userId, shareId, parentFolderId = null).first()

        assertThat(result).hasSize(1)
        assertThat(result.first().folderId.id).isEqualTo("root-1")
        assertThat(result.first().name).isEqualTo("Personal")
    }

    @Test
    fun `observeAllFolders returns root and nested folders`() = runTest {
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "root-1",
                name = "Personal",
                parentFolderId = null
            )
        )
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "child-1",
                name = "Nested",
                parentFolderId = "root-1"
            )
        )

        val result = repository.observeAllFolders(userId, shareId).first()

        assertThat(result.map { it.folderId.id }).containsExactly("root-1", "child-1")
    }

    @Test
    fun `observeFolder returns decrypted folder when present`() = runTest {
        val entity = folderEntity(
            folderId = "folder-1",
            name = "Finance",
            parentFolderId = null
        )
        localFolderDataSource.upsertFolder(entity)

        val result = repository.observeFolder(userId, shareId, FolderId("folder-1")).first()

        assertThat(result?.name).isEqualTo("Finance")
        assertThat(result?.folderId?.id).isEqualTo("folder-1")
    }

    @Test
    fun `getFolderHierarchy returns folders ordered from root to leaf`() = runTest {
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "root",
                name = "Root",
                parentFolderId = null
            )
        )
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "child",
                name = "Child",
                parentFolderId = "root"
            )
        )
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "leaf",
                name = "Leaf",
                parentFolderId = "child"
            )
        )

        val result = repository.getFolderHierarchy(
            userId = userId,
            shareId = shareId,
            folderId = FolderId("leaf")
        )

        assertThat(result.map { it.folderId.id }).containsExactly("root", "child", "leaf").inOrder()
        assertThat(result.map { it.name }).containsExactly("Root", "Child", "Leaf").inOrder()
    }

    @Test
    fun `createFolder uses local share key for root folder decryption`() = runTest {
        shareKeyRepository.emitGetLatestKeyForShare(
            ShareKeyTestFactory.create(rotation = 3, keyBytes = byteArrayOf(10))
        )
        createFolder.setResult(
            keyRotation = 3,
            contentFormatVersion = 1,
            content = "payload",
            folderKey = "folder-key"
        )
        remoteFolderDataSource.createFolderResponse = FolderApiModelTestFactory.create(
            folderId = "created-root",
            parentFolderId = null,
            keyRotation = 3,
            folderKey = "remote-folder-key"
        )
        openFolder.setOutput(
            folderId = "created-root",
            folderName = "Root Name",
            reencryptedFolderKey = encryptedBytes(99)
        )

        val result = repository.createFolder(
            userId = userId,
            shareId = shareId,
            parentFolderId = null,
            folderName = "Root Name"
        )

        assertThat(createFolder.memory()).hasSize(1)
        assertThat(createFolder.memory().single().folderName).isEqualTo("Root Name")
        assertThat(openFolder.calls).hasSize(1)
        assertThat(result.name).isEqualTo("Root Name")
        assertThat(localFolderDataSource.memory.single().id).isEqualTo("created-root")
        assertThat(localFolderKeyDataSource.memory.single().encryptedKey.array.toList())
            .isEqualTo(encryptedBytes(99).array.toList())

        val request = remoteFolderDataSource.createFolderCalls.single().request
        assertThat(request.parentFolderId).isNull()
        assertThat(request.keyRotation).isEqualTo(3)
        assertThat(request.content).isEqualTo("payload")
        assertThat(request.folderKey).isEqualTo("folder-key")
    }

    @Test
    fun `createFolder upserts the new folder in the search index without a full refresh`() = runTest {
        shareKeyRepository.emitGetLatestKeyForShare(
            ShareKeyTestFactory.create(rotation = 3, keyBytes = byteArrayOf(10))
        )
        createFolder.setResult(
            keyRotation = 3,
            contentFormatVersion = 1,
            content = "payload",
            folderKey = "folder-key"
        )
        remoteFolderDataSource.createFolderResponse = FolderApiModelTestFactory.create(
            folderId = "created-root",
            parentFolderId = null,
            keyRotation = 3,
            folderKey = "remote-folder-key"
        )
        openFolder.setOutput(
            folderId = "created-root",
            folderName = "Root Name",
            reencryptedFolderKey = encryptedBytes(99)
        )

        repository.createFolder(
            userId = userId,
            shareId = shareId,
            parentFolderId = null,
            folderName = "Root Name"
        )

        val upserted = searchIndexRepository.upsertFolderCalls.single()
        assertThat(upserted.first).isEqualTo(userId)
        assertThat(upserted.second.folderId.id).isEqualTo("created-root")
        assertThat(upserted.second.name).isEqualTo("Root Name")
        assertThat(searchIndexRepository.refreshFoldersCalls).isEmpty()
    }

    @Test
    fun `createFolder clears transient open folder key after use`() = runTest {
        shareKeyRepository.emitGetLatestKeyForShare(
            ShareKeyTestFactory.create(rotation = 3, keyBytes = byteArrayOf(10))
        )
        createFolder.setResult(
            keyRotation = 3,
            contentFormatVersion = 1,
            content = "payload",
            folderKey = "folder-key"
        )
        remoteFolderDataSource.createFolderResponse = FolderApiModelTestFactory.create(
            folderId = "created-root",
            parentFolderId = null,
            keyRotation = 3,
            folderKey = "remote-folder-key"
        )
        openFolder.setOutput(
            folderId = "created-root",
            folderName = "Root Name",
            reencryptedFolderKey = encryptedBytes(99)
        )

        repository.createFolder(
            userId = userId,
            shareId = shareId,
            parentFolderId = null,
            folderName = "Root Name"
        )

        assertThat(openFolder.keyReferences).hasSize(1)
        assertFailsWith<IllegalStateException> {
            openFolder.keyReferences.single().value()
        }
    }

    @Test
    fun `createFolder uses parent folder key for nested folder decryption`() = runTest {
        shareKeyRepository.emitGetLatestKeyForShare(
            ShareKeyTestFactory.create(rotation = 7, keyBytes = byteArrayOf(77))
        )
        createFolder.setResult(
            keyRotation = 7,
            contentFormatVersion = 1,
            content = "payload",
            folderKey = "child-folder-key"
        )
        localFolderKeyDataSource.upsertKey(
            FolderKeyEntityTestFactory.create(
                folderId = "parent-folder",
                userId = userId.id,
                shareId = shareId.id,
                keyRotation = 1,
                encryptedKey = encryptedBytes(44)
            )
        )
        remoteFolderDataSource.createFolderResponse = FolderApiModelTestFactory.create(
            folderId = "created-child",
            parentFolderId = "parent-folder",
            keyRotation = 7,
            folderKey = "nested-key"
        )
        openFolder.setOutput(
            folderId = "created-child",
            folderName = "Nested Name",
            reencryptedFolderKey = encryptedBytes(12)
        )

        repository.createFolder(
            userId = userId,
            shareId = shareId,
            parentFolderId = FolderId("parent-folder"),
            folderName = "Nested Name"
        )

        assertThat(openFolder.calls.single().parentKey.toList()).isEqualTo(listOf(44.toByte()))
    }

    @Test
    fun `createFolder uses share key repository for encryption`() = runTest {
        shareKeyRepository.emitGetLatestKeyForShare(
            ShareKeyTestFactory.create(rotation = 8, keyBytes = byteArrayOf(77))
        )
        createFolder.setResult(
            keyRotation = 8,
            contentFormatVersion = 1,
            content = "content",
            folderKey = "folder-key"
        )
        remoteFolderDataSource.createFolderResponse = FolderApiModelTestFactory.create(
            folderId = "created-root",
            parentFolderId = null,
            keyRotation = 8,
            folderKey = "root-key"
        )
        openFolder.setOutput(
            folderId = "created-root",
            folderName = "Root",
            reencryptedFolderKey = encryptedBytes(5)
        )

        repository.createFolder(
            userId = userId,
            shareId = shareId,
            parentFolderId = null,
            folderName = "Root"
        )

        assertThat(createFolder.memory()).hasSize(1)
        assertThat(createFolder.memory().single().keyRotation).isEqualTo(8L)
    }

    @Test
    fun `refreshFolders decrypts root and child using resolved keys`() = runTest {
        localShareKeyDataSource.setShareKey(
            userId = userId,
            shareId = shareId,
            rotation = 2,
            keyBytes = byteArrayOf(21)
        )
        val encryptedChildKey = Base64.encodeBase64String(encryptedBytes(55).array)
        remoteFolderDataSource.retrieveFoldersResponses.add(
            RemoteFolderDataSource.FoldersPage(
                folders = listOf(
                    FolderApiModelTestFactory.create(
                        folderId = "root",
                        parentFolderId = null,
                        keyRotation = 2,
                        folderKey = encryptedChildKey
                    ),
                    FolderApiModelTestFactory.create(
                        folderId = "child",
                        parentFolderId = "root",
                        keyRotation = 2,
                        folderKey = "unused"
                    )
                ),
                lastToken = null
            )
        )
        openFolder.setOutput("root", "Root Folder", encryptedBytes(31))
        openFolder.setOutput("child", "Child Folder", encryptedBytes(32))

        repository.refreshFolders(userId, shareId)

        assertThat(openFolder.calls).hasSize(2)
        assertThat(openFolder.calls[0].folderId).isEqualTo("root")
        assertThat(openFolder.calls[0].parentKey.toList()).isEqualTo(listOf(21.toByte()))
        assertThat(openFolder.calls[1].folderId).isEqualTo("child")
        assertThat(openFolder.calls[1].parentKey.toList()).isEqualTo(listOf(55.toByte()))
        assertThat(localFolderDataSource.memory.map { decryptFolderName(it.encryptedContent) })
            .containsExactly("Root Folder", "Child Folder")
    }

    @Test
    fun `refreshFolders clears transient open folder keys after use`() = runTest {
        localShareKeyDataSource.setShareKey(
            userId = userId,
            shareId = shareId,
            rotation = 2,
            keyBytes = byteArrayOf(21)
        )
        val encryptedChildKey = Base64.encodeBase64String(encryptedBytes(55).array)
        remoteFolderDataSource.retrieveFoldersResponses.add(
            RemoteFolderDataSource.FoldersPage(
                folders = listOf(
                    FolderApiModelTestFactory.create(
                        folderId = "root",
                        parentFolderId = null,
                        keyRotation = 2,
                        folderKey = encryptedChildKey
                    ),
                    FolderApiModelTestFactory.create(
                        folderId = "child",
                        parentFolderId = "root",
                        keyRotation = 2,
                        folderKey = "unused"
                    )
                ),
                lastToken = null
            )
        )
        openFolder.setOutput("root", "Root Folder", encryptedBytes(31))
        openFolder.setOutput("child", "Child Folder", encryptedBytes(32))

        repository.refreshFolders(userId, shareId)

        assertThat(openFolder.keyReferences).hasSize(2)
        openFolder.keyReferences.forEach { key ->
            assertFailsWith<IllegalStateException> {
                key.value()
            }
        }
    }

    @Test
    fun `refreshFolders decrypts orphaned child using local parent key`() = runTest {
        localFolderKeyDataSource.upsertKey(
            FolderKeyEntityTestFactory.create(
                folderId = "missing-parent",
                userId = userId.id,
                shareId = shareId.id,
                keyRotation = 1,
                encryptedKey = encryptedBytes(90)
            )
        )
        remoteFolderDataSource.retrieveFoldersResponses.add(
            RemoteFolderDataSource.FoldersPage(
                folders = listOf(
                    FolderApiModelTestFactory.create(
                        folderId = "orphan",
                        parentFolderId = "missing-parent",
                        keyRotation = 1,
                        folderKey = "orphan-key"
                    )
                ),
                lastToken = null
            )
        )
        openFolder.setOutput("orphan", "Recovered Child", encryptedBytes(8))

        repository.refreshFolders(userId, shareId)

        assertThat(openFolder.calls).hasSize(1)
        assertThat(openFolder.calls.single().parentKey.toList()).isEqualTo(listOf(90.toByte()))
        assertThat(localFolderDataSource.memory.single().id).isEqualTo("orphan")
    }

    @Test
    fun `refreshFolders deduplicates duplicate folder ids before decryption`() = runTest {
        localShareKeyDataSource.setShareKey(
            userId = userId,
            shareId = shareId,
            rotation = 2,
            keyBytes = byteArrayOf(21)
        )
        remoteFolderDataSource.retrieveFoldersResponses.add(
            RemoteFolderDataSource.FoldersPage(
                folders = listOf(
                    FolderApiModelTestFactory.create(folderId = "duplicate", parentFolderId = null, keyRotation = 2),
                    FolderApiModelTestFactory.create(folderId = "duplicate", parentFolderId = null, keyRotation = 2),
                    FolderApiModelTestFactory.create(folderId = "other", parentFolderId = null, keyRotation = 2)
                ),
                lastToken = null
            )
        )
        openFolder.setOutput("duplicate", "Duplicate", encryptedBytes(31))
        openFolder.setOutput("other", "Other", encryptedBytes(32))

        repository.refreshFolders(userId, shareId)

        assertThat(openFolder.calls.map { it.folderId }).containsExactly("duplicate", "other")
        assertThat(localFolderDataSource.memory.map { it.id }).containsExactly("duplicate", "other")
    }

    @Test
    fun `refreshFolders continues when one folder decryption fails`() = runTest {
        localShareKeyDataSource.setShareKey(
            userId = userId,
            shareId = shareId,
            rotation = 2,
            keyBytes = byteArrayOf(21)
        )
        remoteFolderDataSource.retrieveFoldersResponses.add(
            RemoteFolderDataSource.FoldersPage(
                folders = listOf(
                    FolderApiModelTestFactory.create(folderId = "will-fail", parentFolderId = null, keyRotation = 2),
                    FolderApiModelTestFactory.create(folderId = "will-succeed", parentFolderId = null, keyRotation = 2)
                ),
                lastToken = null
            )
        )
        openFolder.setOutput("will-succeed", "Recovered", encryptedBytes(32))

        repository.refreshFolders(userId, shareId)

        assertThat(openFolder.calls.map { it.folderId }).containsExactly("will-fail", "will-succeed")
        assertThat(localFolderDataSource.memory.map { it.id }).containsExactly("will-succeed")
    }

    @Test
    fun `refreshFolders stops traversal when decryption circuit breaker is hit`() = runTest {
        localShareKeyDataSource.setShareKey(
            userId = userId,
            shareId = shareId,
            rotation = 2,
            keyBytes = byteArrayOf(21)
        )

        val folderCount = 1_100
        val folders = (1..folderCount).map { index ->
            FolderApiModelTestFactory.create(
                folderId = "folder-$index",
                parentFolderId = null,
                keyRotation = 2
            )
        }
        remoteFolderDataSource.retrieveFoldersResponses.add(
            RemoteFolderDataSource.FoldersPage(
                folders = folders,
                lastToken = null
            )
        )
        folders.forEachIndexed { index, folder ->
            openFolder.setOutput(folder.folderId, "Folder $index", encryptedBytes(60))
        }

        repository.refreshFolders(userId, shareId)

        assertThat(openFolder.calls.size).isLessThan(folderCount)
        assertThat(localFolderDataSource.memory).hasSize(openFolder.calls.size)
    }

    @Test
    fun `refreshFolders removes locally stored folder that server no longer returns`() = runTest {
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "kept",
                name = "Kept",
                parentFolderId = null
            )
        )
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "deleted-by-other-member",
                name = "Deleted",
                parentFolderId = null
            )
        )
        localShareKeyDataSource.setShareKey(
            userId = userId,
            shareId = shareId,
            rotation = 2,
            keyBytes = byteArrayOf(21)
        )
        remoteFolderDataSource.retrieveFoldersResponses.add(
            RemoteFolderDataSource.FoldersPage(
                folders = listOf(
                    FolderApiModelTestFactory.create(folderId = "kept", parentFolderId = null, keyRotation = 2)
                ),
                lastToken = null
            )
        )
        openFolder.setOutput("kept", "Kept", encryptedBytes(31))

        repository.refreshFolders(userId, shareId)

        assertThat(localFolderDataSource.memory.map { it.id }).containsExactly("kept")
    }

    @Test
    fun `refreshFolders refreshes the search index folders of the share`() = runTest {
        remoteFolderDataSource.retrieveFoldersResponses.add(
            RemoteFolderDataSource.FoldersPage(
                folders = emptyList(),
                lastToken = null
            )
        )

        repository.refreshFolders(userId, shareId)

        assertThat(searchIndexRepository.refreshFoldersCalls).containsExactly(userId to shareId)
        assertThat(searchIndexRepository.upsertFolderCalls).isEmpty()
    }

    @Test
    fun `refreshFolders removes all locally stored folders when server returns none`() = runTest {
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "deleted-by-other-member",
                name = "Deleted",
                parentFolderId = null
            )
        )
        remoteFolderDataSource.retrieveFoldersResponses.add(
            RemoteFolderDataSource.FoldersPage(
                folders = emptyList(),
                lastToken = null
            )
        )

        repository.refreshFolders(userId, shareId)

        assertThat(localFolderDataSource.memory).isEmpty()
    }

    @Test
    fun `updateFolder successfully updates folder name`() = runTest {
        // Setup share key for root folder
        localShareKeyDataSource.setShareKey(
            userId = userId,
            shareId = shareId,
            rotation = 1,
            keyBytes = byteArrayOf(55)
        )

        // Setup existing folder
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "folder-to-update",
                name = "Old Name",
                parentFolderId = null
            )
        )
        localFolderKeyDataSource.upsertKey(
            FolderKeyEntityTestFactory.create(
                folderId = "folder-to-update",
                userId = userId.id,
                shareId = shareId.id,
                keyRotation = 1,
                encryptedKey = encryptedBytes(100)
            )
        )

        updateFolder.setResult(
            keyRotation = 1,
            contentFormatVersion = 1,
            content = "updated-content"
        )
        remoteFolderDataSource.updateFolderResponse = FolderApiModelTestFactory.create(
            folderId = "folder-to-update",
            parentFolderId = null,
            keyRotation = 1,
            folderKey = "updated-key"
        )
        openFolder.setOutput(
            folderId = "folder-to-update",
            folderName = "New Name",
            reencryptedFolderKey = encryptedBytes(101)
        )

        val result = repository.updateFolder(
            userId = userId,
            shareId = shareId,
            folderId = FolderId("folder-to-update"),
            folderName = "New Name"
        )

        assertThat(result.name).isEqualTo("New Name")
        assertThat(updateFolder.memory()).hasSize(1)
        assertThat(updateFolder.memory().single().folderName).isEqualTo("New Name")
        assertThat(remoteFolderDataSource.updateFolderCalls).hasSize(1)
    }

    @Test
    fun `updateFolder upserts the renamed folder in the search index without a full refresh`() = runTest {
        localShareKeyDataSource.setShareKey(
            userId = userId,
            shareId = shareId,
            rotation = 1,
            keyBytes = byteArrayOf(55)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "folder-to-update",
                name = "Old Name",
                parentFolderId = null
            )
        )
        localFolderKeyDataSource.upsertKey(
            FolderKeyEntityTestFactory.create(
                folderId = "folder-to-update",
                userId = userId.id,
                shareId = shareId.id,
                keyRotation = 1,
                encryptedKey = encryptedBytes(100)
            )
        )
        updateFolder.setResult(
            keyRotation = 1,
            contentFormatVersion = 1,
            content = "updated-content"
        )
        remoteFolderDataSource.updateFolderResponse = FolderApiModelTestFactory.create(
            folderId = "folder-to-update",
            parentFolderId = null,
            keyRotation = 1,
            folderKey = "updated-key"
        )
        openFolder.setOutput(
            folderId = "folder-to-update",
            folderName = "New Name",
            reencryptedFolderKey = encryptedBytes(101)
        )

        repository.updateFolder(
            userId = userId,
            shareId = shareId,
            folderId = FolderId("folder-to-update"),
            folderName = "New Name"
        )

        val upserted = searchIndexRepository.upsertFolderCalls.single()
        assertThat(upserted.first).isEqualTo(userId)
        assertThat(upserted.second.folderId.id).isEqualTo("folder-to-update")
        assertThat(upserted.second.name).isEqualTo("New Name")
        assertThat(searchIndexRepository.refreshFoldersCalls).isEmpty()
    }

    @Test
    fun `updateFolder uses existing folder key`() = runTest {
        // Setup share key for root folder
        localShareKeyDataSource.setShareKey(
            userId = userId,
            shareId = shareId,
            rotation = 5,
            keyBytes = byteArrayOf(66)
        )

        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "folder-1",
                name = "Original",
                parentFolderId = null
            )
        )
        localFolderKeyDataSource.upsertKey(
            FolderKeyEntityTestFactory.create(
                folderId = "folder-1",
                userId = userId.id,
                shareId = shareId.id,
                keyRotation = 5,
                encryptedKey = encryptedBytes(50)
            )
        )

        updateFolder.setResult(
            keyRotation = 5,
            contentFormatVersion = 1,
            content = "content"
        )
        remoteFolderDataSource.updateFolderResponse = FolderApiModelTestFactory.create(
            folderId = "folder-1",
            parentFolderId = null,
            keyRotation = 5,
            folderKey = "key"
        )
        openFolder.setOutput(
            folderId = "folder-1",
            folderName = "Updated",
            reencryptedFolderKey = encryptedBytes(51)
        )

        repository.updateFolder(
            userId = userId,
            shareId = shareId,
            folderId = FolderId("folder-1"),
            folderName = "Updated"
        )

        assertThat(updateFolder.memory().single().keyRotation).isEqualTo(5L)
    }

    @Test
    fun `moveFolder successfully moves folder to new parent`() = runTest {
        // Setup folder to move
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "folder-to-move",
                name = "Moving Folder",
                parentFolderId = "old-parent"
            )
        )
        localFolderKeyDataSource.upsertKey(
            FolderKeyEntityTestFactory.create(
                folderId = "folder-to-move",
                userId = userId.id,
                shareId = shareId.id,
                keyRotation = 1,
                encryptedKey = encryptedBytes(200)
            )
        )
        // Setup old parent
        localFolderKeyDataSource.upsertKey(
            FolderKeyEntityTestFactory.create(
                folderId = "old-parent",
                userId = userId.id,
                shareId = shareId.id,
                keyRotation = 1,
                encryptedKey = encryptedBytes(201)
            )
        )
        // Setup new parent
        localFolderKeyDataSource.upsertKey(
            FolderKeyEntityTestFactory.create(
                folderId = "new-parent",
                userId = userId.id,
                shareId = shareId.id,
                keyRotation = 1,
                encryptedKey = encryptedBytes(202)
            )
        )

        moveFolder.setResult("reencrypted-key")
        remoteFolderDataSource.moveFolderResponse = FolderApiModelTestFactory.create(
            folderId = "folder-to-move",
            parentFolderId = "new-parent",
            keyRotation = 1,
            folderKey = "moved-key"
        )
        openFolder.setOutput(
            folderId = "folder-to-move",
            folderName = "Moving Folder",
            reencryptedFolderKey = encryptedBytes(203)
        )

        val result = repository.moveFolder(
            userId = userId,
            shareId = shareId,
            folderId = FolderId("folder-to-move"),
            newParentFolderId = FolderId("new-parent")
        )

        assertThat(result.name).isEqualTo("Moving Folder")
        assertThat(moveFolder.memory()).hasSize(1)
        assertThat(remoteFolderDataSource.moveFolderCalls).hasSize(1)
        assertThat(remoteFolderDataSource.moveFolderCalls.single().folderId.id).isEqualTo("folder-to-move")
    }

    @Test
    fun `moveFolder successfully moves folder to root`() = runTest {
        // Setup folder to move (currently has a parent)
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "folder-to-root",
                name = "To Root",
                parentFolderId = "current-parent"
            )
        )
        localFolderKeyDataSource.upsertKey(
            FolderKeyEntityTestFactory.create(
                folderId = "folder-to-root",
                userId = userId.id,
                shareId = shareId.id,
                keyRotation = 2,
                encryptedKey = encryptedBytes(300)
            )
        )
        // Setup current parent
        localFolderKeyDataSource.upsertKey(
            FolderKeyEntityTestFactory.create(
                folderId = "current-parent",
                userId = userId.id,
                shareId = shareId.id,
                keyRotation = 2,
                encryptedKey = encryptedBytes(301)
            )
        )
        // Setup share key for root
        shareKeyRepository.emitGetLatestKeyForShare(
            ShareKeyTestFactory.create(rotation = 2, keyBytes = byteArrayOf(88))
        )

        moveFolder.setResult("reencrypted-for-root")
        remoteFolderDataSource.moveFolderResponse = FolderApiModelTestFactory.create(
            folderId = "folder-to-root",
            parentFolderId = null,
            keyRotation = 2,
            folderKey = "root-key"
        )
        openFolder.setOutput(
            folderId = "folder-to-root",
            folderName = "To Root",
            reencryptedFolderKey = encryptedBytes(302)
        )

        val result = repository.moveFolder(
            userId = userId,
            shareId = shareId,
            folderId = FolderId("folder-to-root"),
            newParentFolderId = null
        )

        assertThat(result.name).isEqualTo("To Root")
        assertThat(remoteFolderDataSource.moveFolderCalls.single().request.parentFolderId).isNull()
    }

    @Test
    fun `moveFolder re-encrypts folder key with new parent key`() = runTest {
        localFolderDataSource.upsertFolder(
            folderEntity(
                folderId = "folder-x",
                name = "Folder X",
                parentFolderId = "parent-a"
            )
        )
        localFolderKeyDataSource.upsertKey(
            FolderKeyEntityTestFactory.create(
                folderId = "folder-x",
                userId = userId.id,
                shareId = shareId.id,
                keyRotation = 3,
                encryptedKey = encryptedBytes(400)
            )
        )
        localFolderKeyDataSource.upsertKey(
            FolderKeyEntityTestFactory.create(
                folderId = "parent-a",
                userId = userId.id,
                shareId = shareId.id,
                keyRotation = 3,
                encryptedKey = encryptedBytes(401)
            )
        )
        localFolderKeyDataSource.upsertKey(
            FolderKeyEntityTestFactory.create(
                folderId = "parent-b",
                userId = userId.id,
                shareId = shareId.id,
                keyRotation = 3,
                encryptedKey = encryptedBytes(402)
            )
        )

        moveFolder.setResult("reencrypted-with-parent-b")
        remoteFolderDataSource.moveFolderResponse = FolderApiModelTestFactory.create(
            folderId = "folder-x",
            parentFolderId = "parent-b",
            keyRotation = 3,
            folderKey = "key-b"
        )
        openFolder.setOutput(
            folderId = "folder-x",
            folderName = "Folder X",
            reencryptedFolderKey = encryptedBytes(403)
        )

        repository.moveFolder(
            userId = userId,
            shareId = shareId,
            folderId = FolderId("folder-x"),
            newParentFolderId = FolderId("parent-b")
        )

        assertThat(moveFolder.memory()).hasSize(1)
        // Just verify moveFolder was called with the correct parameters
        assertThat(remoteFolderDataSource.moveFolderCalls).hasSize(1)
        assertThat(remoteFolderDataSource.moveFolderCalls.single().request.folderKeys).hasSize(1)
    }

    @Test
    fun `deleteFolders sends remote request and deletes locally`() = runTest {
        repository.deleteFolders(
            userId = userId,
            shareId = shareId,
            folderIds = listOf(FolderId("f1"), FolderId("f2"))
        )

        assertThat(remoteFolderDataSource.deleteFolderCalls).hasSize(1)
        assertThat(remoteFolderDataSource.deleteFolderCalls.single().request.folderIds)
            .containsExactly("f1", "f2")
        assertThat(localFolderDataSource.deleteCalls).hasSize(1)
        assertThat(localFolderDataSource.deleteCalls.single().folderIds.map { it.id })
            .containsExactly("f1", "f2")
    }

    @Test
    fun `deleteFolders removes the folders and their descendants from the search index without a full refresh`() =
        runTest {
            localFolderDataSource.upsertFolder(
                folderEntity(folderId = "parent", name = "Parent", parentFolderId = null)
            )
            localFolderDataSource.upsertFolder(
                folderEntity(folderId = "child", name = "Child", parentFolderId = "parent")
            )

            repository.deleteFolders(
                userId = userId,
                shareId = shareId,
                folderIds = listOf(FolderId("parent"))
            )

            val removed = searchIndexRepository.removeFoldersCalls.single()
            assertThat(removed.first).isEqualTo(shareId)
            assertThat(removed.second.map { it.id }).containsExactly("parent", "child")
            assertThat(searchIndexRepository.refreshFoldersCalls).isEmpty()
        }

    @Test
    fun `deleteFoldersLocally removes the folders from the search index without a full refresh`() = runTest {
        repository.deleteFoldersLocally(
            userId = userId,
            shareId = shareId,
            folderIds = listOf(FolderId("f1"), FolderId("f2"))
        )

        val removed = searchIndexRepository.removeFoldersCalls.single()
        assertThat(removed.first).isEqualTo(shareId)
        assertThat(removed.second.map { it.id }).containsExactly("f1", "f2")
        assertThat(searchIndexRepository.refreshFoldersCalls).isEmpty()
    }

    @Test
    fun `deleteFolders keeps the search index untouched when the local deletion fails`() = runTest {
        localFolderDataSource.deleteFoldersResult = false

        repository.deleteFolders(
            userId = userId,
            shareId = shareId,
            folderIds = listOf(FolderId("f1"))
        )

        assertThat(searchIndexRepository.removeFoldersCalls).isEmpty()
        assertThat(searchIndexRepository.refreshFoldersCalls).isEmpty()
    }

    @Test
    fun `deleteFoldersLocally skips deletion when folder list is empty`() = runTest {
        repository.deleteFoldersLocally(
            userId = userId,
            shareId = shareId,
            folderIds = emptyList()
        )

        assertThat(localFolderDataSource.deleteCalls).isEmpty()
    }

    @Test
    fun `deleteFolders cascades to direct children`() = runTest {
        val parentId = "parent-folder"
        val child1Id = "child-1"
        val child2Id = "child-2"

        localFolderDataSource.upsertFolder(
            folderEntity(folderId = parentId, name = "Parent", parentFolderId = null)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = child1Id, name = "Child 1", parentFolderId = parentId)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = child2Id, name = "Child 2", parentFolderId = parentId)
        )

        repository.deleteFolders(
            userId = userId,
            shareId = shareId,
            folderIds = listOf(FolderId(parentId))
        )

        assertThat(localFolderDataSource.memory).isEmpty()
        assertThat(remoteFolderDataSource.deleteFolderCalls.single().request.folderIds)
            .containsExactly(parentId, child1Id, child2Id)
    }

    @Test
    fun `deleteFolders cascades to multiple nesting levels`() = runTest {
        val rootId = "root"
        val child1Id = "child-1"
        val grandchild1Id = "grandchild-1"
        val greatGrandchildId = "great-grandchild-1"

        localFolderDataSource.upsertFolder(
            folderEntity(folderId = rootId, name = "Root", parentFolderId = null)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = child1Id, name = "Child 1", parentFolderId = rootId)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = grandchild1Id, name = "Grandchild 1", parentFolderId = child1Id)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = greatGrandchildId, name = "Great-grandchild", parentFolderId = grandchild1Id)
        )

        repository.deleteFolders(
            userId = userId,
            shareId = shareId,
            folderIds = listOf(FolderId(rootId))
        )

        assertThat(localFolderDataSource.memory).isEmpty()
        assertThat(remoteFolderDataSource.deleteFolderCalls.single().request.folderIds)
            .containsExactly(rootId, child1Id, grandchild1Id, greatGrandchildId)
    }

    @Test
    fun `deleteFolders sends expanded IDs to remote including all descendants`() = runTest {
        val parentId = "parent"
        val child1Id = "child-1"
        val child2Id = "child-2"
        val grandchildId = "grandchild-1"

        localFolderDataSource.upsertFolder(
            folderEntity(folderId = parentId, name = "Parent", parentFolderId = null)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = child1Id, name = "Child 1", parentFolderId = parentId)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = child2Id, name = "Child 2", parentFolderId = parentId)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = grandchildId, name = "Grandchild", parentFolderId = child1Id)
        )

        repository.deleteFolders(
            userId = userId,
            shareId = shareId,
            folderIds = listOf(FolderId(parentId))
        )

        val sentIds = remoteFolderDataSource.deleteFolderCalls.single().request.folderIds
        assertThat(sentIds).hasSize(4)
        assertThat(sentIds).containsExactly(parentId, child1Id, child2Id, grandchildId)
    }

    @Test
    fun `deleteFolders deduplicates overlapping subtrees when deleting multiple IDs`() = runTest {
        val parentId = "parent"
        val child1Id = "child-1"
        val child2Id = "child-2"
        val grandchildId = "grandchild-1"

        localFolderDataSource.upsertFolder(
            folderEntity(folderId = parentId, name = "Parent", parentFolderId = null)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = child1Id, name = "Child 1", parentFolderId = parentId)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = child2Id, name = "Child 2", parentFolderId = parentId)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = grandchildId, name = "Grandchild", parentFolderId = child1Id)
        )

        repository.deleteFolders(
            userId = userId,
            shareId = shareId,
            folderIds = listOf(FolderId(parentId), FolderId(child1Id), FolderId(grandchildId))
        )

        val sentIds = remoteFolderDataSource.deleteFolderCalls.single().request.folderIds
        assertThat(sentIds).containsExactly(parentId, child1Id, child2Id, grandchildId)
        assertThat(sentIds.distinct()).hasSize(sentIds.size)
    }

    @Test
    fun `deleteFoldersLocally cascades to descendants via sync event`() = runTest {
        val parentId = "parent-sync"
        val child1Id = "child-sync-1"
        val child2Id = "child-sync-2"
        val grandchildId = "grandchild-sync-1"

        localFolderDataSource.upsertFolder(
            folderEntity(folderId = parentId, name = "Parent", parentFolderId = null)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = child1Id, name = "Child 1", parentFolderId = parentId)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = child2Id, name = "Child 2", parentFolderId = parentId)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = grandchildId, name = "Grandchild", parentFolderId = child1Id)
        )

        repository.deleteFoldersLocally(
            userId = userId,
            shareId = shareId,
            folderIds = listOf(FolderId(parentId))
        )

        assertThat(localFolderDataSource.memory).isEmpty()
        val deleteCall = localFolderDataSource.deleteCalls.single()
        assertThat(deleteCall.folderIds.map { it.id })
            .containsExactly(parentId, child1Id, child2Id, grandchildId)
    }

    @Test
    fun `deleteFolders with single child folder removes entire subtree locally`() = runTest {
        val parentId = "parent-single"
        val childId = "child-single"

        localFolderDataSource.upsertFolder(
            folderEntity(folderId = parentId, name = "Parent", parentFolderId = null)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = childId, name = "Child", parentFolderId = parentId)
        )

        repository.deleteFolders(
            userId = userId,
            shareId = shareId,
            folderIds = listOf(FolderId(parentId))
        )

        assertThat(localFolderDataSource.memory).isEmpty()
    }

    @Test
    fun `deleteFolders with multiple independent subtrees removes all folders`() = runTest {
        val root1Id = "root-1"
        val root2Id = "root-2"
        val child1Id = "child-1-subtree1"
        val child2Id = "child-1-subtree2"

        localFolderDataSource.upsertFolder(
            folderEntity(folderId = root1Id, name = "Root 1", parentFolderId = null)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = child1Id, name = "Child 1", parentFolderId = root1Id)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = root2Id, name = "Root 2", parentFolderId = null)
        )
        localFolderDataSource.upsertFolder(
            folderEntity(folderId = child2Id, name = "Child 2", parentFolderId = root2Id)
        )

        repository.deleteFolders(
            userId = userId,
            shareId = shareId,
            folderIds = listOf(FolderId(root1Id), FolderId(root2Id))
        )

        assertThat(localFolderDataSource.memory).isEmpty()
        val sentIds = remoteFolderDataSource.deleteFolderCalls.single().request.folderIds
        assertThat(sentIds).containsExactly(root1Id, child1Id, root2Id, child2Id)
    }

    private fun folderEntity(
        folderId: String,
        name: String,
        parentFolderId: String?
    ) = FolderEntityTestFactory.create(
        id = folderId,
        userId = userId.id,
        shareId = shareId.id,
        parentFolderId = parentFolderId,
        encryptedContent = encryptFolderName(name)
    )

    private fun encryptFolderName(name: String): EncryptedByteArray {
        val serializer = FakeItemContentSerializer()
        val bytes = serializer.serializeFolder(name)
        return FakeEncryptionContext.encrypt(bytes)
    }

    private fun decryptFolderName(content: EncryptedByteArray): String {
        val serializer = FakeItemContentSerializer()
        val decrypted = FakeEncryptionContext.decrypt(content)
        return serializer.deserializeFolder(decrypted)
    }

    private fun encryptedBytes(value: Int): EncryptedByteArray =
        FakeEncryptionContext.encrypt(byteArrayOf(value.toByte()))

}
