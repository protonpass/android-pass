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

package proton.android.pass.features.item.details.detail.presentation

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonpresentation.api.items.details.domain.ItemDetailsFieldType
import proton.android.pass.commonpresentation.fakes.FakeItemDetailsHandler
import proton.android.pass.commonui.fakes.FakeSavedStateHandleProvider
import proton.android.pass.data.fakes.usecases.FakeGetItemActions
import proton.android.pass.data.fakes.usecases.FakeGetItemById
import proton.android.pass.data.fakes.usecases.FakeGetUserPlan
import proton.android.pass.data.fakes.usecases.shares.FakeObserveShare
import proton.android.pass.domain.ItemFlag
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ShareId
import proton.android.pass.navigation.api.CommonNavArgId
import proton.android.pass.telemetry.api.events.ItemViewed
import proton.android.pass.telemetry.fakes.FakeTelemetryManager
import proton.android.pass.test.MainDispatcherRule
import proton.android.pass.test.domain.ItemTestFactory

internal class ItemDetailsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @get:Rule
    internal val dispatcherRule = MainDispatcherRule(testDispatcher)

    private lateinit var savedStateHandleProvider: FakeSavedStateHandleProvider
    private lateinit var getItemById: FakeGetItemById
    private lateinit var telemetryManager: FakeTelemetryManager
    private lateinit var observeShare: FakeObserveShare
    private lateinit var itemDetailsHandler: FakeItemDetailsHandler

    private val shareId = ShareId("share-id")
    private val itemId = ItemId("item-id")

    @Before
    internal fun setUp() {
        savedStateHandleProvider = FakeSavedStateHandleProvider().apply {
            get()[CommonNavArgId.ShareId.key] = shareId.id
            get()[CommonNavArgId.ItemId.key] = itemId.id
        }
        getItemById = FakeGetItemById()
        telemetryManager = FakeTelemetryManager()
        observeShare = FakeObserveShare()
        itemDetailsHandler = FakeItemDetailsHandler()
    }

    @Test
    internal fun `WHEN item is not found THEN telemetry is not sent`() = runTest {
        getItemById.emit(Result.failure(IllegalStateException("Item not found")))

        createViewModel()
        advanceUntilIdle()

        assertThat(telemetryManager.getMemory()).isEmpty()
    }

    @Test
    internal fun `WHEN pinned state changes THEN refresh re-emits the item with the new pinned state`() = runTest {
        val unpinned = ItemTestFactory.create(itemId = itemId, shareId = shareId)
        getItemById.emit(Result.success(unpinned))
        val viewModel = createViewModel()
        subscribe(viewModel)
        advanceUntilIdle()

        getItemById.emit(Result.success(unpinned.copy(isPinned = true)))
        viewModel.onRefresh()
        advanceUntilIdle()

        assertThat(itemDetailsHandler.getObservedItems().map { it.isPinned })
            .containsExactly(false, true)
            .inOrder()
    }

    @Test
    internal fun `WHEN resubscribing after the sharing timeout THEN a stale refreshed item is not replayed`() =
        runTest(testDispatcher) {
            val unpinned = ItemTestFactory.create(itemId = itemId, shareId = shareId)
            getItemById.emit(Result.success(unpinned))
            val viewModel = createViewModel()
            val firstCollector = backgroundScope.launch { viewModel.state.collect {} }
            advanceUntilIdle()

            getItemById.emit(Result.success(unpinned.copy(isPinned = true)))
            viewModel.onRefresh()
            advanceUntilIdle()
            assertThat(itemDetailsHandler.getObservedItems().last().isPinned).isTrue()

            firstCollector.cancel()
            advanceTimeBy(SHARING_TIMEOUT_MS + 1)
            val readsBeforeResubscribing = getItemById.invocationCount

            getItemById.emit(Result.success(unpinned))
            subscribe(viewModel)
            advanceUntilIdle()

            assertThat(getItemById.invocationCount).isGreaterThan(readsBeforeResubscribing)
            assertThat(itemDetailsHandler.getObservedItems().map { it.isPinned })
                .containsExactly(false, true, false)
                .inOrder()
        }

    @Test
    internal fun `WHEN refresh finds no pinned change THEN item is not re-emitted`() = runTest {
        val unpinned = ItemTestFactory.create(itemId = itemId, shareId = shareId)
        getItemById.emit(Result.success(unpinned))
        val viewModel = createViewModel()
        subscribe(viewModel)
        advanceUntilIdle()

        viewModel.onRefresh()
        advanceUntilIdle()

        assertThat(itemDetailsHandler.getObservedItems()).hasSize(1)
    }

    @Test
    internal fun `WHEN pinned state is refreshed THEN telemetry is sent only on the first load`() = runTest {
        val unpinned = ItemTestFactory.create(itemId = itemId, shareId = shareId)
        getItemById.emit(Result.success(unpinned))
        val viewModel = createViewModel()
        subscribe(viewModel)
        advanceUntilIdle()
        assertThat(telemetryManager.getMemory().filterIsInstance<ItemViewed>()).hasSize(1)

        getItemById.emit(Result.success(unpinned.copy(isPinned = true)))
        viewModel.onRefresh()
        advanceUntilIdle()

        assertThat(itemDetailsHandler.getObservedItems()).hasSize(2)
        assertThat(telemetryManager.getMemory().filterIsInstance<ItemViewed>()).hasSize(1)
        assertThat(telemetryManager.getMemory().filterIsInstance<ItemRead>()).hasSize(1)
    }

    @Test
    internal fun `WHEN alias is toggled THEN the item is re-read with the new enabled state`() = runTest {
        val enabled = ItemTestFactory.createAlias(itemId = itemId, shareId = shareId)
        getItemById.emit(Result.success(enabled))
        val viewModel = createViewModel()
        subscribe(viewModel)
        advanceUntilIdle()

        getItemById.emit(
            Result.success(
                ItemTestFactory.createAlias(
                    itemId = itemId,
                    shareId = shareId,
                    flags = ItemFlag.AliasDisabled.value
                )
            )
        )
        viewModel.onItemFieldClicked(
            ItemDetailsFieldType.AliasItemAction.ToggleAlias(
                shareId = shareId,
                itemId = itemId,
                value = false
            )
        )
        advanceUntilIdle()

        assertThat(itemDetailsHandler.getObservedItems().last().itemFlags.isAliasDisabled()).isTrue()
    }

    private fun TestScope.subscribe(viewModel: ItemDetailsViewModel) {
        backgroundScope.launch { viewModel.state.collect {} }
    }

    private fun createViewModel(): ItemDetailsViewModel = ItemDetailsViewModel(
        savedStateHandleProvider = savedStateHandleProvider,
        getItemActions = FakeGetItemActions(),
        getItemById = getItemById,
        getUserPlan = FakeGetUserPlan(),
        observeShare = observeShare,
        telemetryManager = telemetryManager,
        itemDetailsHandler = itemDetailsHandler
    )

    private companion object {

        private const val SHARING_TIMEOUT_MS = 5_000L
    }
}
