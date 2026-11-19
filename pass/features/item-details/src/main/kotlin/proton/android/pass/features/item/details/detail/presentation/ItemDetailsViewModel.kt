/*
 * Copyright (c) 2024-2026 Proton AG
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

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import proton.android.pass.common.api.FlowUtils.oneShot
import proton.android.pass.common.api.safeRunCatching
import proton.android.pass.commonpresentation.api.items.details.domain.ItemDetailsFieldType
import proton.android.pass.commonpresentation.api.items.details.handlers.ItemDetailsHandler
import proton.android.pass.commonpresentation.api.items.details.handlers.ItemDetailsSource
import proton.android.pass.commonui.api.ClassHolder
import proton.android.pass.commonui.api.SavedStateHandleProvider
import proton.android.pass.features.item.details.detail.navigation.ItemDetailScopeNavArgId
import proton.android.pass.commonuimodels.api.items.ItemDetailNavScope
import proton.android.pass.commonui.api.require
import proton.android.pass.commonuimodels.api.items.DetailEvent
import proton.android.pass.commonuimodels.api.items.ItemDetailState
import proton.android.pass.commonuimodels.api.items.MonitorCheck
import proton.android.pass.data.api.usecases.GetItemActions
import proton.android.pass.data.api.usecases.GetItemById
import proton.android.pass.data.api.usecases.ObserveUserAccessData
import proton.android.pass.data.api.usecases.shares.ObserveShare
import proton.android.pass.domain.Item
import proton.android.pass.domain.ItemFlags
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ItemSection
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.attachments.Attachment
import proton.android.pass.log.api.PassLogger
import proton.android.pass.navigation.api.CommonNavArgId
import proton.android.pass.telemetry.api.EventItemType
import proton.android.pass.telemetry.api.TelemetryManager
import proton.android.pass.telemetry.api.events.ItemViewed
import javax.inject.Inject

@HiltViewModel
class ItemDetailsViewModel @Inject constructor(
    savedStateHandleProvider: SavedStateHandleProvider,
    getItemActions: GetItemActions,
    private val getItemById: GetItemById,
    observeUserAccessData: ObserveUserAccessData,
    observeShare: ObserveShare,
    telemetryManager: TelemetryManager,
    private val itemDetailsHandler: ItemDetailsHandler
) : ViewModel() {

    private val shareId: ShareId = savedStateHandleProvider.get()
        .require<String>(CommonNavArgId.ShareId.key)
        .let(::ShareId)

    private val itemId: ItemId = savedStateHandleProvider.get()
        .require<String>(CommonNavArgId.ItemId.key)
        .let(::ItemId)

    private val eventFlow = MutableStateFlow<ItemDetailsEvent>(ItemDetailsEvent.Idle)

    private val savedStateEntries: Map<String, Any?> = savedStateHandleProvider.get().let {
        it.keys().associateWith { key -> it[key] }
    }

    internal val navScope: ItemDetailNavScope = savedStateEntries[ItemDetailScopeNavArgId.key]
        ?.let { it as? ItemDetailNavScope }
        ?: ItemDetailNavScope.Default

    private val refreshedItemFlow = MutableSharedFlow<Item>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    private var lastKnownSnapshot: DetailItemSnapshot? = null

    private val itemFlow = merge(
        oneShot { getItemById(shareId = shareId, itemId = itemId) }
            .onEach { item ->
                lastKnownSnapshot = item.toDetailSnapshot()
                val eventItemType: EventItemType = EventItemType.from(item.itemType)
                telemetryManager.sendEvent(ItemRead(eventItemType))
                telemetryManager.sendEvent(ItemViewed(shareId, itemId))
            },
        refreshedItemFlow
    )
        .catch { error ->
            PassLogger.w(TAG, "There was an error getting item")
            PassLogger.w(TAG, error)
            eventFlow.update { ItemDetailsEvent.OnItemNotFound }
        }

    private val revealedHiddenFieldsFlow = MutableStateFlow(
        emptyMap<ItemSection, Set<ItemDetailsFieldType.HiddenCopyable>>()
    )

    private val itemDetailsStateFlow = itemFlow.flatMapLatest { item ->
        combine(
            revealedHiddenFieldsFlow,
            itemDetailsHandler.observeItemDetails(item, ItemDetailsSource.DETAIL, savedStateEntries)
        ) { revealedHiddenFields, itemDetailState: ItemDetailState ->
            itemDetailState.update(
                itemContents = itemDetailsHandler.updateItemDetailsContent(
                    revealedHiddenFields = revealedHiddenFields,
                    itemCategory = itemDetailState.itemCategory,
                    itemContents = itemDetailState.itemContents
                )
            )
        }
    }

    private val itemFeaturesFlow: Flow<IdentityItemFeatures> = observeUserAccessData().map { userAccessData ->
        IdentityItemFeatures(
            isHistoryEnabled = userAccessData?.itemHistory == true
        )
    }

    internal val state: StateFlow<ItemDetailsState> = combine(
        itemDetailsStateFlow,
        oneShot { getItemActions(shareId, itemId) },
        itemFeaturesFlow,
        eventFlow,
        oneShot { observeShare(shareId = shareId).first() }
    ) { itemDetailsState, itemActions, itemFeatures, event, share ->
        ItemDetailsState.Success(
            shareId = shareId,
            itemId = itemId,
            itemDetailState = itemDetailsState,
            itemActions = itemActions,
            itemFeatures = itemFeatures,
            event = event,
            share = share
        ) as ItemDetailsState
    }.catch { error ->
        PassLogger.w(TAG, "There was an error loading item state")
        PassLogger.w(TAG, error)
        emit(ItemDetailsState.Error(event = ItemDetailsEvent.OnItemNotFound))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ItemDetailsState.Loading
    )

    internal fun onRefresh() {
        itemDetailsHandler.onRefreshMonitorState()
        refreshItemIfChanged()
    }

    private fun refreshItemIfChanged() {
        if (lastKnownSnapshot == null) return
        viewModelScope.launch {
            safeRunCatching { getItemById(shareId = shareId, itemId = itemId) }
                .onSuccess { item ->
                    val snapshot = item.toDetailSnapshot()
                    if (snapshot != lastKnownSnapshot) {
                        lastKnownSnapshot = snapshot
                        refreshedItemFlow.tryEmit(item)
                    }
                }
                .onFailure { error ->
                    PassLogger.w(TAG, "There was an error refreshing item state")
                    PassLogger.w(TAG, error)
                }
        }
    }

    internal fun onConsumeEvent(event: ItemDetailsEvent) {
        eventFlow.compareAndSet(event, ItemDetailsEvent.Idle)
    }

    internal fun onConsumeInternalEvent(event: DetailEvent) {
        itemDetailsHandler.consumeEvent(event)
    }

    internal fun onItemFieldClicked(fieldType: ItemDetailsFieldType) {
        viewModelScope.launch {
            itemDetailsHandler.onItemDetailsFieldClicked(fieldType)
            if (fieldType is ItemDetailsFieldType.AliasItemAction.ToggleAlias) {
                refreshItemIfChanged()
            }
        }
    }

    internal fun onAttachmentOpen(context: ClassHolder<Context>, attachment: Attachment) {
        viewModelScope.launch {
            itemDetailsHandler.onAttachmentOpen(context, attachment)
        }
    }

    internal fun onToggleItemHiddenField(
        isVisible: Boolean,
        hiddenFieldType: ItemDetailsFieldType.HiddenCopyable,
        hiddenFieldSection: ItemSection
    ) {
        when (state.value) {
            is ItemDetailsState.Error,
            ItemDetailsState.Loading -> return

            is ItemDetailsState.Success -> {
                if (isVisible) {
                    revealedHiddenFieldsFlow.update {
                        it.toMutableMap().apply {
                            this[hiddenFieldSection] =
                                (this[hiddenFieldSection] ?: emptySet()) + hiddenFieldType
                        }
                    }
                } else {
                    revealedHiddenFieldsFlow.update {
                        it.toMutableMap().apply {
                            this[hiddenFieldSection] =
                                (this[hiddenFieldSection] ?: emptySet()) - hiddenFieldType
                            if (this[hiddenFieldSection]?.isEmpty() == true) remove(
                                hiddenFieldSection
                            )
                        }
                    }
                }
            }
        }
    }

    internal fun onToggleMonitorCheck(
        shareId: ShareId,
        itemId: ItemId,
        check: MonitorCheck,
        skip: Boolean
    ) {
        viewModelScope.launch {
            itemDetailsHandler.onToggleMonitorCheck(
                shareId = shareId,
                itemId = itemId,
                check = check,
                skip = skip
            )
        }
    }

    private companion object {

        private const val TAG = "ItemDetailsViewModel"

    }

}

private data class DetailItemSnapshot(
    val isPinned: Boolean,
    val itemFlags: ItemFlags,
    val revision: Long
)

private fun Item.toDetailSnapshot() = DetailItemSnapshot(
    isPinned = isPinned,
    itemFlags = itemFlags,
    revision = revision
)
