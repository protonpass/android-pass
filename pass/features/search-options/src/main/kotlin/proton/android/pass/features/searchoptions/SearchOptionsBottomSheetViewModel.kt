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

package proton.android.pass.features.searchoptions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.zip
import proton.android.pass.common.api.safeRunCatching
import proton.android.pass.commonui.api.SavedStateHandleProvider
import proton.android.pass.commonui.api.require
import proton.android.pass.data.api.usecases.ObserveItemCount
import proton.android.pass.data.api.usecases.ObservePinnedItemCount
import proton.android.pass.data.api.usecases.capabilities.CanCreateFolder
import proton.android.pass.data.api.usecases.folders.GetFolder
import proton.android.pass.data.api.usecases.folders.ObserveFolderLimits
import proton.android.pass.data.api.usecases.folders.ObserveFoldersByParentId
import proton.android.pass.data.api.usecases.items.ObserveSharedItemCountSummary
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.ItemState
import proton.android.pass.domain.ShareSelection
import proton.android.pass.domain.items.ItemSharedType
import proton.android.pass.log.api.PassLogger
import proton.android.pass.preferences.FeatureFlag
import proton.android.pass.preferences.FeatureFlagsPreferencesRepository
import proton.android.pass.searchoptions.api.FilterOption
import proton.android.pass.searchoptions.api.HomeSearchOptionsRepository
import proton.android.pass.searchoptions.api.SearchFilterType
import proton.android.pass.searchoptions.api.SearchSortingType
import proton.android.pass.searchoptions.api.SortingOption
import proton.android.pass.searchoptions.api.VaultSelectionOption
import javax.inject.Inject

@HiltViewModel
class SearchOptionsBottomSheetViewModel @Inject constructor(
    private val homeSearchOptionsRepository: HomeSearchOptionsRepository,
    observeItemCount: ObserveItemCount,
    observePinnedItemCount: ObservePinnedItemCount,
    observeSharedItemCountSummary: ObserveSharedItemCountSummary,
    private val canCreateFolder: CanCreateFolder,
    private val getFolder: GetFolder,
    private val observeFoldersByParentId: ObserveFoldersByParentId,
    private val observeFolderLimits: ObserveFolderLimits,
    private val featureFlagsPreferencesRepository: FeatureFlagsPreferencesRepository,
    savedStateHandleProvider: SavedStateHandleProvider
) : ViewModel() {

    private val bulkActionsEnabled: Boolean =
        savedStateHandleProvider.get().require(EnableBulkActionsNavArgId.key)

    private val searchOptionsEventFlow: MutableStateFlow<SearchOptionsEvent> =
        MutableStateFlow(SearchOptionsEvent.Idle)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val itemCountAndSearchOptionsFlow = combine(
        homeSearchOptionsRepository.observeSearchOptions(),
        homeSearchOptionsRepository.observeIsInSeeAllPinsMode()
    ) { searchOptions, isInSeeAllPinsMode ->
        searchOptions to isInSeeAllPinsMode
    }
        .flatMapLatest { (searchOptions, isInSeeAllPinsMode) ->
            val countFlow = if (isInSeeAllPinsMode) {
                observePinnedItemCount()
            } else {
                when (val vault = searchOptions.vaultSelectionOption) {
                    VaultSelectionOption.AllVaults -> observeItemCount(
                        shareSelection = ShareSelection.AllShares,
                        includeHiddenVault = false
                    )

                    VaultSelectionOption.SharedByMe -> observeSharedItemCountSummary(
                        itemSharedType = ItemSharedType.SharedByMe,
                        includeHiddenVault = false
                    )

                    VaultSelectionOption.SharedWithMe -> observeSharedItemCountSummary(
                        itemSharedType = ItemSharedType.SharedWithMe,
                        includeHiddenVault = false
                    )

                    VaultSelectionOption.Trash -> observeItemCount(
                        itemState = ItemState.Trashed,
                        shareSelection = ShareSelection.AllShares,
                        includeHiddenVault = false
                    )

                    is VaultSelectionOption.Vault -> observeItemCount(
                        shareSelection = ShareSelection.Share(vault.shareId),
                        includeHiddenVault = false,
                        restrictToRootFolder = true
                    )
                    is VaultSelectionOption.Folder -> observeItemCount(
                        shareSelection = ShareSelection.Folder(vault.shareId, vault.folderId),
                        includeHiddenVault = false
                    )
                }
            }
            countFlow.zip(flowOf(searchOptions)) { itemCount, options ->
                itemCount to options
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val folderActionsFlow: Flow<FolderActions> = combine(
        homeSearchOptionsRepository.observeSearchOptions().map { it.vaultSelectionOption },
        featureFlagsPreferencesRepository.get<Boolean>(FeatureFlag.PASS_FOLDER_NAVIGATION)
    ) { selection, isEnabled -> selection.takeIf { isEnabled } }
        .distinctUntilChanged()
        .flatMapLatest { selection ->
            when (selection) {
                is VaultSelectionOption.Vault -> observeVaultFolderActions(selection.shareId)
                is VaultSelectionOption.Folder -> observeFolderActions(selection.shareId, selection.folderId)
                else -> flowOf(FolderActions.None)
            }
        }
        .catch {
            PassLogger.w(TAG, "Failed to observe folder actions")
            PassLogger.w(TAG, it)
            emit(FolderActions.None)
        }

    val state: StateFlow<SearchOptionsUIState> = combine(
        itemCountAndSearchOptionsFlow,
        searchOptionsEventFlow,
        folderActionsFlow
    ) { (summary, options), event, folderActions ->
        SearchOptionsUIState(
            filterType = options.filterOption.searchFilterType,
            sortingType = options.sortingOption.searchSortingType,
            count = when (options.filterOption.searchFilterType) {
                SearchFilterType.All -> summary.total
                SearchFilterType.Login -> summary.login
                SearchFilterType.Alias -> summary.alias
                SearchFilterType.Note -> summary.note
                SearchFilterType.CreditCard -> summary.creditCard
                SearchFilterType.Identity -> summary.identities
                SearchFilterType.Custom -> summary.custom
                SearchFilterType.LoginMFA -> summary.loginWithMFA
                SearchFilterType.SharedWithMe -> summary.sharedWithMe
                SearchFilterType.SharedByMe -> summary.sharedByMe
            }.toInt(),
            showBulkActionsOption = bulkActionsEnabled,
            event = event,
            vaultSelectionOption = options.vaultSelectionOption,
            folderActions = folderActions
        )
    }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = SearchOptionsUIState.Empty
        )

    private fun observeVaultFolderActions(shareId: ShareId): Flow<FolderActions> = combine(
        canCreateFolder(shareId),
        observeFoldersByParentId(shareId),
        observeFolderLimits()
    ) { canCreate, folders, limits ->
        FolderActions(
            canCreate = canCreate.isAllowed && folders.size < limits.maxCount,
            canManage = false,
            canDelete = false
        )
    }

    private fun observeFolderActions(shareId: ShareId, folderId: FolderId): Flow<FolderActions> = flow {
        val depth = safeRunCatching { computeFolderDepth(shareId, folderId) }.getOrElse {
            PassLogger.w(TAG, "Failed to compute folder depth")
            PassLogger.w(TAG, it)
            emit(FolderActions.None)
            return@flow
        }
        emitAll(
            combine(
                canCreateFolder(shareId),
                observeFoldersByParentId(shareId, folderId),
                observeFoldersByParentId(shareId),
                observeFolderLimits()
            ) { canCreate, children, folders, limits ->
                FolderActions(
                    canCreate = canCreate.isAllowed &&
                        depth < limits.maxDepth &&
                        children.size < limits.maxChildren &&
                        folders.size < limits.maxCount,
                    canManage = canCreate.planAllows && canCreate.roleAllows,
                    canDelete = canCreate.roleAllows
                )
            }
        )
    }

    private suspend fun computeFolderDepth(shareId: ShareId, folderId: FolderId): Int {
        var depth = 1
        var currentFolderId: FolderId? = folderId
        val visited = mutableSetOf<FolderId>()
        while (currentFolderId != null) {
            if (!visited.add(currentFolderId)) break
            currentFolderId = getFolder(shareId, currentFolderId).parentFolderId
            if (currentFolderId != null) depth++
        }
        return depth
    }

    fun onEventConsumed(event: SearchOptionsEvent) {
        searchOptionsEventFlow.compareAndSet(event, SearchOptionsEvent.Idle)
    }

    fun resetFilters() {
        homeSearchOptionsRepository.setFilterOption(FilterOption(SearchFilterType.All))
        homeSearchOptionsRepository.setSortingOption(SortingOption(SearchSortingType.MostRecent))
        searchOptionsEventFlow.update { SearchOptionsEvent.Close }
    }

    private companion object {
        private const val TAG = "SearchOptionsBottomSheetViewModel"
    }
}

data class FolderActions(
    val canCreate: Boolean,
    val canManage: Boolean,
    val canDelete: Boolean
) {
    companion object {
        val None = FolderActions(canCreate = false, canManage = false, canDelete = false)
    }
}

sealed interface SearchOptionsEvent {
    data object Idle : SearchOptionsEvent
    data object Close : SearchOptionsEvent
}

data class SearchOptionsUIState(
    val filterType: SearchFilterType,
    val sortingType: SearchSortingType,
    val count: Int,
    val showBulkActionsOption: Boolean,
    val event: SearchOptionsEvent = SearchOptionsEvent.Idle,
    val vaultSelectionOption: VaultSelectionOption,
    val folderActions: FolderActions = FolderActions.None
) {
    val showResetAction =
        filterType != SearchFilterType.All || sortingType != SearchSortingType.MostRecent

    companion object {
        val Empty = SearchOptionsUIState(
            filterType = SearchFilterType.All,
            sortingType = SearchSortingType.MostRecent,
            count = 0,
            showBulkActionsOption = false,
            vaultSelectionOption = VaultSelectionOption.AllVaults
        )
    }
}
