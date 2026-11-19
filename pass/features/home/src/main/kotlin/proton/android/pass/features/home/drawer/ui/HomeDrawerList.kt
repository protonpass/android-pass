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

package proton.android.pass.features.home.drawer.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import proton.android.pass.common.api.toOption
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.commonui.api.Spacing
import proton.android.pass.commonuimodels.api.FolderUiModel
import proton.android.pass.composecomponents.impl.extension.toColor
import proton.android.pass.composecomponents.impl.extension.toResource
import proton.android.pass.composecomponents.impl.folders.NamespacedExpandedState
import proton.android.pass.composecomponents.impl.folders.folderTreeItems
import proton.android.pass.composecomponents.impl.folders.allFolderIds
import proton.android.pass.composecomponents.impl.folders.containsFolderId
import proton.android.pass.composecomponents.impl.folders.expandAncestors
import proton.android.pass.composecomponents.impl.folders.flattenVisibleFolders
import proton.android.pass.composecomponents.impl.folders.foldersToExpand
import proton.android.pass.composecomponents.impl.form.PassDivider
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.VaultWithItemCount
import proton.android.pass.features.home.R
import proton.android.pass.searchoptions.api.VaultSelectionOption
import me.proton.core.presentation.R as CoreR
import proton.android.pass.composecomponents.impl.R as CompR

private const val LEADING_ITEMS_COUNT = 2

object HomeDrawerTestTag {
    const val LIST = "homeDrawerList"

    fun vault(shareId: ShareId): String = "homeDrawerVault_${shareId.id}"
}

private fun booleanMapSaver() = mapSaver<MutableMap<String, Boolean>>(
    save = { it },
    restore = { map ->
        val restored = mutableStateMapOf<String, Boolean>()
        map.forEach { (key, value) -> if (value is Boolean) restored[key] = value }
        restored
    }
)

@Composable
internal fun HomeDrawerList(
    modifier: Modifier = Modifier,
    vaultShares: List<VaultWithItemCount>,
    vaultFolders: Map<ShareId, List<FolderUiModel>>,
    vaultFolderAtLimit: Set<ShareId> = emptySet(),
    vaultSelectionOption: VaultSelectionOption,
    allItemsCount: Int,
    canCreateFolderShareIds: Set<ShareId>,
    canCreateFolderNeedsUpgradeShareIds: Set<ShareId>,
    canManageFolderShareIds: Set<ShareId>,
    hasSharedWithMeItems: Boolean,
    sharedWithMeItemsCount: Int,
    hasSharedByMeItems: Boolean,
    sharedByMeItemsCount: Int,
    trashedItemsCount: Int,
    revealSelectedFolderKey: Int = 0,
    onUiEvent: (HomeDrawerUiEvent) -> Unit
) {
    val listState = rememberLazyListState()
    val vaultShowFoldersMap = rememberSaveable(saver = booleanMapSaver()) { mutableStateMapOf() }
    val folderExpandedMap = rememberSaveable(saver = booleanMapSaver()) { mutableStateMapOf() }
    val knownFolderIdsMap = remember { mutableMapOf<String, Set<String>>() }
    var pendingCreateShareId by remember { mutableStateOf<ShareId?>(null) }
    var isRevealing by remember {
        mutableStateOf(revealSelectedFolderKey != 0 && vaultSelectionOption is VaultSelectionOption.Folder)
    }

    LaunchedEffect(revealSelectedFolderKey) {
        try {
            if (revealSelectedFolderKey == 0) return@LaunchedEffect
            val selection = vaultSelectionOption as? VaultSelectionOption.Folder ?: return@LaunchedEffect
            val targetVaultIndex = vaultShares.indexOfFirst { it.vault.shareId == selection.shareId }
            val targetFolders = vaultFolders[selection.shareId].orEmpty()
            if (targetVaultIndex < 0 || !containsFolderId(targetFolders, selection.folderId)) {
                return@LaunchedEffect
            }

            val targetExpandedState = NamespacedExpandedState(folderExpandedMap, selection.shareId.id)
            vaultShowFoldersMap[selection.shareId.id] = true
            expandAncestors(targetFolders, selection.folderId, targetExpandedState)

            var index = LEADING_ITEMS_COUNT
            vaultShares.take(targetVaultIndex).forEach { vaultShare ->
                val shareId = vaultShare.vault.shareId
                val folders = vaultFolders[shareId].orEmpty()
                index += 1
                if (vaultShowFoldersMap[shareId.id] == true) {
                    index += if (folders.isEmpty()) {
                        val canCreate = canCreateFolderShareIds.contains(shareId) &&
                            !vaultFolderAtLimit.contains(shareId)
                        if (canCreate || canCreateFolderNeedsUpgradeShareIds.contains(shareId)) 1 else 0
                    } else {
                        flattenVisibleFolders(folders, NamespacedExpandedState(folderExpandedMap, shareId.id)).size
                    }
                }
                index += 1
            }
            index += 1
            index += flattenVisibleFolders(targetFolders, targetExpandedState)
                .indexOfFirst { it.folder.id == selection.folderId }
                .coerceAtLeast(0)

            withFrameNanos { }
            listState.scrollToItem(index)
        } finally {
            isRevealing = false
        }
    }

    LazyColumn(state = listState, modifier = modifier.testTag(HomeDrawerTestTag.LIST)) {
        item {
            HomeDrawerRow(
                shareIconRes = CompR.drawable.ic_brand_pass,
                iconColor = PassTheme.colors.interactionNormMajor2,
                iconBackgroundColor = PassTheme.colors.interactionNormMinor1,
                name = stringResource(id = R.string.home_drawer_all_items),
                itemsCount = allItemsCount,
                isSelected = vaultSelectionOption is VaultSelectionOption.AllVaults,
                onClick = { onUiEvent(HomeDrawerUiEvent.OnAllVaultsClick) }
            )
        }

        item {
            PassDivider(modifier = Modifier.padding(horizontal = Spacing.medium))
        }

        vaultShares.forEach { vaultShare ->
            val shareId = vaultShare.vault.shareId
            val shareIdStr = shareId.id
            val selectedFolderIdForVault: FolderId? =
                (vaultSelectionOption as? VaultSelectionOption.Folder)
                    ?.takeIf { it.shareId == shareId }
                    ?.folderId
            val loadedFolders = vaultFolders[shareId]
            val folders = loadedFolders ?: emptyList()
            val effectiveCanCreate = canCreateFolderShareIds.contains(shareId) && !vaultFolderAtLimit.contains(shareId)
            val vaultNeedsUpgrade = canCreateFolderNeedsUpgradeShareIds.contains(shareId)
            val shouldShowFolderContent = folders.isNotEmpty() || effectiveCanCreate || vaultNeedsUpgrade
            val isShowingFolders = vaultShowFoldersMap[shareIdStr] ?: false
            val vaultFolderExpandedMap = NamespacedExpandedState(folderExpandedMap, shareIdStr)

            item(key = shareIdStr) {
                LaunchedEffect(loadedFolders) {
                    if (loadedFolders == null) return@LaunchedEffect
                    val previousIds = knownFolderIdsMap[shareIdStr]
                    val currentIds = allFolderIds(folders)
                    val hasNewFolders = previousIds != null && !previousIds.containsAll(currentIds)
                    if (hasNewFolders && pendingCreateShareId == shareId) {
                        pendingCreateShareId = null
                        vaultShowFoldersMap[shareIdStr] = true
                        foldersToExpand(previousIds, currentIds, folders)
                            .forEach { id -> vaultFolderExpandedMap[id] = true }
                    }
                    knownFolderIdsMap[shareIdStr] = currentIds
                    folders.forEach { folder ->
                        if (!vaultFolderExpandedMap.contains(folder.id.id)) {
                            vaultFolderExpandedMap[folder.id.id] = false
                        }
                    }
                }

                LaunchedEffect(selectedFolderIdForVault) {
                    if (selectedFolderIdForVault != null &&
                        containsFolderId(folders, selectedFolderIdForVault)
                    ) {
                        vaultShowFoldersMap[shareIdStr] = true
                        expandAncestors(folders, selectedFolderIdForVault, vaultFolderExpandedMap)
                    }
                }

                HomeDrawerRow(
                    modifier = (if (isRevealing) Modifier else Modifier.animateItem())
                        .testTag(HomeDrawerTestTag.vault(shareId)),
                    shareIconRes = vaultShare.vault.icon.toResource(),
                    iconColor = vaultShare.vault.color.toColor(),
                    iconBackgroundColor = vaultShare.vault.color.toColor(isBackground = true),
                    name = vaultShare.vault.name,
                    itemsCount = vaultShare.activeItemCount.toInt(),
                    membersCount = vaultShare.vault.members,
                    isSelected = vaultSelectionOption == VaultSelectionOption.Vault(shareId) ||
                        vaultSelectionOption is VaultSelectionOption.Folder &&
                        vaultSelectionOption.shareId == shareId,
                    onClick = {
                        HomeDrawerUiEvent.OnVaultClick(shareId = vaultShare.vault.shareId)
                            .also(onUiEvent)
                    },
                    onShareClick = {
                        vaultShare.vault.shareClickEvent().also(onUiEvent)
                    },
                    onMenuOptionsClick = {
                        pendingCreateShareId = shareId
                        HomeDrawerUiEvent.OnVaultOptionsClick(shareId = vaultShare.vault.shareId)
                            .also(onUiEvent)
                    },
                    foldersEnabled = true,
                    hasFolderContent = shouldShowFolderContent,
                    showFolders = isShowingFolders && shouldShowFolderContent,
                    onShowFoldersToggle = if (shouldShowFolderContent) {
                        { vaultShowFoldersMap[shareIdStr] = !isShowingFolders }
                    } else null
                )
            }

            if (shouldShowFolderContent && isShowingFolders) {
                folderTreeItems(
                    folders = folders,
                    expandedState = vaultFolderExpandedMap,
                    selectedFolderId = selectedFolderIdForVault.toOption(),
                    startPadding = Spacing.large,
                    canCreateFolder = effectiveCanCreate || vaultNeedsUpgrade,
                    needsToUpgrade = vaultNeedsUpgrade,
                    keyPrefix = "${shareIdStr}_",
                    animatePlacement = !isRevealing,
                    createButtonModifier = Modifier
                        .padding(start = 20.dp)
                        .padding(bottom = Spacing.medium),
                    onThreeDotsClick = if (canManageFolderShareIds.contains(shareId)) {
                        {
                            pendingCreateShareId = shareId
                            HomeDrawerUiEvent.OnFolderOptionsClick(shareId, it).also(onUiEvent)
                        }
                    } else null,
                    onFolderClick = {
                        HomeDrawerUiEvent.OnFolderClick(shareId, it).also(onUiEvent)
                    },
                    onCreateFolderClick = if (effectiveCanCreate || vaultNeedsUpgrade) {
                        {
                            if (vaultNeedsUpgrade) onUiEvent(HomeDrawerUiEvent.OnUpgradeClick)
                            else {
                                pendingCreateShareId = shareId
                                HomeDrawerUiEvent.OnCreateFolderClick(shareId).also(onUiEvent)
                            }
                        }
                    } else null
                )
            }

            item(key = "divider_$shareIdStr") {
                PassDivider(
                    modifier = (if (isRevealing) Modifier else Modifier.animateItem())
                        .padding(horizontal = Spacing.medium)
                )
            }
        }

        if (hasSharedWithMeItems) {
            item {
                HomeDrawerRow(
                    shareIconRes = CoreR.drawable.ic_proton_user_arrow_left,
                    iconColor = PassTheme.colors.interactionNormMajor2,
                    iconBackgroundColor = PassTheme.colors.interactionNormMinor1,
                    name = stringResource(id = R.string.item_type_filter_items_shared_with_me),
                    itemsCount = sharedWithMeItemsCount,
                    isSelected = vaultSelectionOption is VaultSelectionOption.SharedWithMe,
                    onClick = { onUiEvent(HomeDrawerUiEvent.OnSharedWithMeClick) }
                )
            }

            item {
                PassDivider(modifier = Modifier.padding(horizontal = Spacing.medium))
            }
        }

        if (hasSharedByMeItems) {
            item {
                HomeDrawerRow(
                    shareIconRes = CoreR.drawable.ic_proton_user_arrow_right,
                    iconColor = PassTheme.colors.interactionNormMajor2,
                    iconBackgroundColor = PassTheme.colors.interactionNormMinor1,
                    name = stringResource(id = R.string.item_type_filter_items_shared_by_me),
                    itemsCount = sharedByMeItemsCount,
                    isSelected = vaultSelectionOption is VaultSelectionOption.SharedByMe,
                    onClick = { onUiEvent(HomeDrawerUiEvent.OnSharedByMeClick) }
                )
            }

            item {
                PassDivider(modifier = Modifier.padding(horizontal = Spacing.medium))
            }
        }

        item {
            HomeDrawerRow(
                shareIconRes = CoreR.drawable.ic_proton_trash,
                iconColor = PassTheme.colors.textWeak,
                iconBackgroundColor = PassTheme.colors.textDisabled,
                name = stringResource(id = R.string.vault_drawer_item_trash),
                itemsCount = trashedItemsCount,
                isSelected = vaultSelectionOption is VaultSelectionOption.Trash,
                onClick = { onUiEvent(HomeDrawerUiEvent.OnTrashClick) }
            )
        }
    }
}
