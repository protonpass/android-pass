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

package proton.android.pass.data.impl.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import me.proton.core.network.domain.ApiResult
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertFailsWith
import proton.android.pass.data.impl.network.RemoteApiException
import proton.android.pass.data.impl.network.RemoteResult
import proton.android.pass.data.impl.network.toRemoteResult
import proton.android.pass.data.fakes.usecases.FakeGetPrimaryUserId
import proton.android.pass.data.fakes.usecases.FakeGetReadyAccounts
import proton.android.pass.account.fakes.FakeUserAddressRepository
import proton.android.pass.common.fakes.FakeAppDispatchers
import proton.android.pass.crypto.api.usecases.OpenItemOutput
import proton.android.pass.crypto.fakes.context.FakeEncryptionContextProvider
import proton.android.pass.crypto.fakes.usecases.FakeCreateItem
import proton.android.pass.crypto.fakes.usecases.FakeMigrateItem
import proton.android.pass.crypto.fakes.usecases.FakeOpenItem
import proton.android.pass.crypto.fakes.usecases.FakeUpdateItem
import proton.android.pass.data.fakes.crypto.FakeGetShareAndItemKey
import proton.android.pass.data.fakes.repositories.FakeSearchIndexRepository
import proton.android.pass.data.impl.fakes.FakeFolderKeyRepository
import proton.android.pass.data.impl.fakes.FakeGetUserAddressForShare
import proton.android.pass.data.impl.fakes.FakeLocalItemDataSource
import proton.android.pass.data.impl.fakes.FakePassDatabase
import proton.android.pass.data.impl.fakes.FakeRemoteItemDataSource
import proton.android.pass.data.impl.fakes.FakeShareKeyRepository
import proton.android.pass.data.impl.fakes.FakeShareRepository
import proton.android.pass.data.impl.repositories.ItemRefreshFailureTracker
import proton.android.pass.data.impl.repositories.ItemRepositoryImpl
import proton.android.pass.domain.UserId
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.events.EventToken
import proton.android.pass.domain.events.SyncEventShareItem
import proton.android.pass.test.MainDispatcherRule
import proton.android.pass.test.domain.AccountTestFactory
import proton.android.pass.test.domain.ItemTestFactory
import proton.android.pass.test.domain.ShareKeyTestFactory
import proton.android.pass.test.domain.ShareTestFactory

class ItemRepositoryImplRefreshItemsTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private lateinit var repository: ItemRepositoryImpl
    private lateinit var openItem: FakeOpenItem
    private lateinit var localItemDataSource: FakeLocalItemDataSource
    private lateinit var remoteItemDataSource: FakeRemoteItemDataSource
    private lateinit var shareKeyRepository: FakeShareKeyRepository
    private lateinit var shareRepository: FakeShareRepository
    private lateinit var userAddressRepository: FakeUserAddressRepository
    private lateinit var searchIndexRepository: FakeSearchIndexRepository

    private val userId = UserId("test-123")
    private lateinit var share: proton.android.pass.domain.Share

    @Before
    fun setUp() {
        openItem = FakeOpenItem()
        localItemDataSource = FakeLocalItemDataSource()
        remoteItemDataSource = FakeRemoteItemDataSource()
        shareKeyRepository = FakeShareKeyRepository()
        shareRepository = FakeShareRepository()
        userAddressRepository = FakeUserAddressRepository()
        searchIndexRepository = FakeSearchIndexRepository()

        share = ShareTestFactory.random()
        val userAddress = userAddressRepository.generateAddress("test1", userId)
        shareRepository.setGetByIdResult(Result.success(share))
        shareKeyRepository.emitGetShareKeys(listOf(ShareKeyTestFactory.createPrivate()))

        repository = ItemRepositoryImpl(
            itemContentSerializer = proton.android.pass.commonrust.fakes.FakeItemContentSerializer(),
            database = FakePassDatabase(),
            getPrimaryUserId = FakeGetPrimaryUserId(),
            userAddressRepository = userAddressRepository.apply { setAddresses(listOf(userAddress)) },
            shareRepository = shareRepository,
            createItem = FakeCreateItem(),
            updateItem = FakeUpdateItem(),
            localItemDataSource = localItemDataSource,
            remoteItemDataSource = remoteItemDataSource,
            openItem = openItem,
            encryptionContextProvider = FakeEncryptionContextProvider(),
            shareKeyRepository = shareKeyRepository,
            migrateItem = FakeMigrateItem(),
            getShareAndItemKey = FakeGetShareAndItemKey(),
            getUserAddressForShare = FakeGetUserAddressForShare().apply { setResult(Result.success(userAddress)) },
            folderKeyRepository = FakeFolderKeyRepository(),
            appDispatchers = FakeAppDispatchers(),
            searchIndexRepository = searchIndexRepository,
            getReadyAccounts = FakeGetReadyAccounts().apply {
                setResult(listOf(AccountTestFactory.DEFAULT_ACCOUNT))
            },
            refreshFailureTracker = ItemRefreshFailureTracker()
        )
    }

    @Test
    fun `refreshItems writes all successfully fetched items to database in one batch`() = runTest {
        val item1 = ItemTestFactory.random()
        val item2 = ItemTestFactory.random()
        remoteItemDataSource.addGetItemResponse { FakeRemoteItemDataSource.createItemRevision(item1) }
        remoteItemDataSource.addGetItemResponse { FakeRemoteItemDataSource.createItemRevision(item2) }
        openItem.setOutput(OpenItemOutput(item = item1, itemKey = null))

        repository.refreshItems(
            userId,
            listOf(
                SyncEventShareItem(share.id, ItemId("item-1"), EventToken("t")),
                SyncEventShareItem(share.id, ItemId("item-2"), EventToken("t"))
            )
        )

        assertThat(localItemDataSource.getMemory()).hasSize(2)
    }

    @Test
    fun `refreshItems skips items that fail to fetch and still writes the rest`() = runTest {
        val item = ItemTestFactory.random()
        remoteItemDataSource.addGetItemResponse { throw IllegalStateException("network error") }
        remoteItemDataSource.addGetItemResponse { FakeRemoteItemDataSource.createItemRevision(item) }
        openItem.setOutput(OpenItemOutput(item = item, itemKey = null))

        repository.refreshItems(
            userId,
            listOf(
                SyncEventShareItem(share.id, ItemId("item-fail"), EventToken("t")),
                SyncEventShareItem(share.id, ItemId("item-ok"), EventToken("t"))
            )
        )

        assertThat(remoteItemDataSource.getGetItemCallCount()).isEqualTo(2)
        assertThat(localItemDataSource.getMemory()).hasSize(1)
    }

    @Test
    fun `refreshItems indexes the items it wrote so they appear in the paginated list`() = runTest {
        val item = ItemTestFactory.random()
        remoteItemDataSource.addGetItemResponse { FakeRemoteItemDataSource.createItemRevision(item) }
        openItem.setOutput(OpenItemOutput(item = item, itemKey = null))

        repository.refreshItems(
            userId,
            listOf(SyncEventShareItem(share.id, ItemId("item-1"), EventToken("t")))
        )

        val indexed = localItemDataSource.getMemory().single()
        assertThat(searchIndexRepository.isItemIndexed(ShareId(indexed.shareId), ItemId(indexed.id))).isTrue()
    }

    @Test
    fun `refreshItems does not index items that failed to fetch`() = runTest {
        remoteItemDataSource.addGetItemResponse { throw IllegalStateException("network error") }

        repository.refreshItems(
            userId,
            listOf(SyncEventShareItem(share.id, ItemId("item-fail"), EventToken("t")))
        )

        assertThat(searchIndexRepository.isItemIndexed(share.id, ItemId("item-fail"))).isFalse()
    }

    @Test
    fun `refreshItems writes the items that succeeded and rethrows when a retryable fetch fails`() = runTest {
        val item = ItemTestFactory.random()
        remoteItemDataSource.addGetItemResponse { throw remoteFailure(HTTP_BAD_GATEWAY) }
        remoteItemDataSource.addGetItemResponse { throw remoteFailure(HTTP_SERVICE_UNAVAILABLE) }
        remoteItemDataSource.addGetItemResponse { FakeRemoteItemDataSource.createItemRevision(item) }
        openItem.setOutput(OpenItemOutput(item = item, itemKey = null))

        assertFailsWith<RemoteApiException> {
            repository.refreshItems(
                userId,
                listOf(
                    SyncEventShareItem(share.id, ItemId("item-502"), EventToken("t")),
                    SyncEventShareItem(share.id, ItemId("item-503"), EventToken("t")),
                    SyncEventShareItem(share.id, ItemId("item-ok"), EventToken("t"))
                )
            )
        }

        assertThat(remoteItemDataSource.getGetItemCallCount()).isEqualTo(3)
        assertThat(localItemDataSource.getMemory()).hasSize(1)
    }

    @Test
    fun `refreshItems skips an item after reaching the consecutive failure limit`() = runTest {
        val failing = SyncEventShareItem(share.id, ItemId("item-502"), EventToken("t"))
        repeat(ItemRefreshFailureTracker.MAX_CONSECUTIVE_FAILURES - 1) {
            remoteItemDataSource.addGetItemResponse { throw remoteFailure(HTTP_BAD_GATEWAY) }
            assertFailsWith<RemoteApiException> { repository.refreshItems(userId, listOf(failing)) }
        }

        val item = ItemTestFactory.random()
        remoteItemDataSource.addGetItemResponse { throw remoteFailure(HTTP_BAD_GATEWAY) }
        remoteItemDataSource.addGetItemResponse { FakeRemoteItemDataSource.createItemRevision(item) }
        openItem.setOutput(OpenItemOutput(item = item, itemKey = null))

        repository.refreshItems(
            userId,
            listOf(failing, SyncEventShareItem(share.id, ItemId("item-ok"), EventToken("t")))
        )

        assertThat(localItemDataSource.getMemory()).hasSize(1)
    }

    @Test
    fun `refreshItems advances when items with staggered failure counts both reach the limit`() = runTest {
        val itemA = SyncEventShareItem(share.id, ItemId("item-a"), EventToken("t"))
        val itemB = SyncEventShareItem(share.id, ItemId("item-b"), EventToken("t"))
        repeat(ItemRefreshFailureTracker.MAX_CONSECUTIVE_FAILURES - 1) {
            remoteItemDataSource.addGetItemResponse { throw remoteFailure(HTTP_BAD_GATEWAY) }
            assertFailsWith<RemoteApiException> { repository.refreshItems(userId, listOf(itemA)) }
        }
        repeat(ItemRefreshFailureTracker.MAX_CONSECUTIVE_FAILURES - 2) {
            remoteItemDataSource.addGetItemResponse { throw remoteFailure(HTTP_BAD_GATEWAY) }
            assertFailsWith<RemoteApiException> { repository.refreshItems(userId, listOf(itemB)) }
        }

        repeat(2) { remoteItemDataSource.addGetItemResponse { throw remoteFailure(HTTP_BAD_GATEWAY) } }
        assertFailsWith<RemoteApiException> { repository.refreshItems(userId, listOf(itemA, itemB)) }

        repeat(2) { remoteItemDataSource.addGetItemResponse { throw remoteFailure(HTTP_BAD_GATEWAY) } }
        repository.refreshItems(userId, listOf(itemA, itemB))
    }

    @Test
    fun `refreshItems resets the failure count of an item after a success`() = runTest {
        val flaky = SyncEventShareItem(share.id, ItemId("item-flaky"), EventToken("t"))
        val item = ItemTestFactory.random()
        openItem.setOutput(OpenItemOutput(item = item, itemKey = null))

        repeat(ItemRefreshFailureTracker.MAX_CONSECUTIVE_FAILURES - 1) {
            remoteItemDataSource.addGetItemResponse { throw remoteFailure(HTTP_BAD_GATEWAY) }
            assertFailsWith<RemoteApiException> { repository.refreshItems(userId, listOf(flaky)) }
        }
        remoteItemDataSource.addGetItemResponse { FakeRemoteItemDataSource.createItemRevision(item) }
        repository.refreshItems(userId, listOf(flaky))

        remoteItemDataSource.addGetItemResponse { throw remoteFailure(HTTP_BAD_GATEWAY) }
        assertFailsWith<RemoteApiException> { repository.refreshItems(userId, listOf(flaky)) }
    }

    @Test
    fun `refreshItems skips an item that no longer exists without failing`() = runTest {
        val item = ItemTestFactory.random()
        remoteItemDataSource.addGetItemResponse { throw remoteFailure(HTTP_NOT_FOUND) }
        remoteItemDataSource.addGetItemResponse { FakeRemoteItemDataSource.createItemRevision(item) }
        openItem.setOutput(OpenItemOutput(item = item, itemKey = null))

        repository.refreshItems(
            userId,
            listOf(
                SyncEventShareItem(share.id, ItemId("item-404"), EventToken("t")),
                SyncEventShareItem(share.id, ItemId("item-ok"), EventToken("t"))
            )
        )

        assertThat(localItemDataSource.getMemory()).hasSize(1)
    }

    @Test
    fun `refreshItems does nothing when all items fail to fetch`() = runTest {
        remoteItemDataSource.addGetItemResponse { throw IllegalStateException("network error") }

        repository.refreshItems(
            userId,
            listOf(SyncEventShareItem(share.id, ItemId("item-1"), EventToken("t")))
        )

        assertThat(localItemDataSource.getMemory()).isEmpty()
    }

    private fun remoteFailure(httpCode: Int): RemoteApiException = RemoteApiException(
        ApiResult.Error.Http(httpCode = httpCode, message = "m").toRemoteResult() as RemoteResult.Error
    )

    private companion object {
        private const val HTTP_NOT_FOUND = 404
        private const val HTTP_BAD_GATEWAY = 502
        private const val HTTP_SERVICE_UNAVAILABLE = 503
    }
}
