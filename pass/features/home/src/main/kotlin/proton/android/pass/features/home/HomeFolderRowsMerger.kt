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

package proton.android.pass.features.home

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import proton.android.pass.commonui.api.AlphabeticalKeyComparator
import proton.android.pass.commonui.api.DateFormatUtils
import proton.android.pass.commonui.api.GroupedItemList
import proton.android.pass.commonui.api.GroupingKeys
import proton.android.pass.commonui.api.IndexedFolderRow
import proton.android.pass.commonui.api.MostRecentKeyComparator
import proton.android.pass.commonuimodels.api.FolderRowUiModel
import proton.android.pass.commonuimodels.api.ItemUiModel
import proton.android.pass.searchoptions.api.SearchSortingType

internal object HomeFolderRowsMerger {

    private val recentFormats = listOf(
        DateFormatUtils.Format.Today,
        DateFormatUtils.Format.Yesterday,
        DateFormatUtils.Format.ThisWeek,
        DateFormatUtils.Format.LastTwoWeeks,
        DateFormatUtils.Format.Last30Days,
        DateFormatUtils.Format.Last60Days,
        DateFormatUtils.Format.Last90Days,
        DateFormatUtils.Format.LastYear,
        DateFormatUtils.Format.MoreThan1Year
    )

    private val noActivityInstant = Instant.fromEpochSeconds(0)

    fun leadingOrder(folders: List<FolderRowUiModel>, sortingType: SearchSortingType): List<FolderRowUiModel> {
        val byName = folders.sortedBy { it.name.lowercase() }
        return when (sortingType) {
            SearchSortingType.TitleDesc -> byName.reversed()
            SearchSortingType.MostRecent -> byName.sortedByDescending { it.lastActivity ?: noActivityInstant }
            SearchSortingType.TitleAsc,
            SearchSortingType.CreationAsc,
            SearchSortingType.CreationDesc -> byName
        }
    }

    fun mergeSearchMatches(groups: List<GroupedItemList>, folders: List<FolderRowUiModel>): List<GroupedItemList> {
        if (folders.isEmpty()) return groups
        return mergeAsLeadingBlock(groups, folders)
    }

    fun merge(
        groups: List<GroupedItemList>,
        folders: List<FolderRowUiModel>,
        sortingType: SearchSortingType,
        now: Instant,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): List<GroupedItemList> {
        if (folders.isEmpty()) return groups
        if (!groups.keysMatch(sortingType)) return mergeAsLeadingBlock(groups, folders)
        return when (sortingType) {
            SearchSortingType.MostRecent -> {
                val (withActivity, withoutActivity) = folders.partition { it.lastActivity != null }
                val merged = mergeMostRecent(groups, withActivity, now, timeZone)
                if (withoutActivity.isEmpty()) merged else mergeAsLeadingBlock(merged, withoutActivity)
            }
            SearchSortingType.TitleAsc -> mergeByTitle(groups, folders, descending = false)
            SearchSortingType.TitleDesc -> mergeByTitle(groups, folders, descending = true)
            SearchSortingType.CreationAsc,
            SearchSortingType.CreationDesc -> mergeAsLeadingBlock(groups, folders)
        }
    }

    private fun List<GroupedItemList>.keysMatch(sortingType: SearchSortingType): Boolean = all { group ->
        when (sortingType) {
            SearchSortingType.MostRecent -> group.key is GroupingKeys.MostRecentKey
            SearchSortingType.TitleAsc,
            SearchSortingType.TitleDesc -> group.key is GroupingKeys.AlphabeticalKey
            SearchSortingType.CreationAsc,
            SearchSortingType.CreationDesc -> true
        }
    }

    private fun mergeAsLeadingBlock(
        groups: List<GroupedItemList>,
        folders: List<FolderRowUiModel>
    ): List<GroupedItemList> {
        val block = GroupedItemList(
            key = GroupingKeys.NoGrouping,
            items = emptyList(),
            folders = folders.sortedBy { it.name.lowercase() }.map { folder ->
                IndexedFolderRow(index = 0, folder = folder)
            }
        )
        return listOf(block) + groups
    }

    private fun mergeByTitle(
        groups: List<GroupedItemList>,
        folders: List<FolderRowUiModel>,
        descending: Boolean
    ): List<GroupedItemList> {
        val nameComparator = compareBy<FolderRowUiModel> { it.name.lowercase() }
            .let { if (descending) it.reversed() else it }
        val foldersByKey = folders.groupBy { it.name.alphabeticalKey() }
        val groupsByKey = groups.mapNotNull { group ->
            (group.key as? GroupingKeys.AlphabeticalKey)?.let { it to group }
        }.toMap()
        val keyComparator = if (descending) AlphabeticalKeyComparator.reversed() else AlphabeticalKeyComparator

        return (groupsByKey.keys + foldersByKey.keys)
            .sortedWith(keyComparator)
            .map { key ->
                val group = groupsByKey[key] ?: GroupedItemList(key, emptyList())
                val sortedFolders = foldersByKey[key].orEmpty().sortedWith(nameComparator)
                group.copy(
                    folders = placeFolders(group.items, sortedFolders) { item, folder ->
                        val comparison = item.contents.title.lowercase().compareTo(folder.name.lowercase())
                        if (descending) comparison > 0 else comparison < 0
                    }
                )
            }
    }

    private fun mergeMostRecent(
        groups: List<GroupedItemList>,
        folders: List<FolderRowUiModel>,
        now: Instant,
        timeZone: TimeZone
    ): List<GroupedItemList> {
        val folderComparator = compareByDescending<FolderRowUiModel> { it.lastActivity ?: noActivityInstant }
            .thenBy { it.name.lowercase() }
        val foldersByFormat = folders.groupBy { folder ->
            folder.lastActivity?.let { activity ->
                DateFormatUtils.getFormat(
                    now = now,
                    toFormat = activity,
                    acceptedFormats = recentFormats,
                    timeZone = timeZone
                )
            } ?: DateFormatUtils.Format.MoreThan1Year
        }
        val groupsByFormat = groups.mapNotNull { group ->
            (group.key as? GroupingKeys.MostRecentKey)?.let { it.formatResultKey to group }
        }.toMap()

        return (groupsByFormat.keys + foldersByFormat.keys)
            .map { format ->
                val sortedFolders = foldersByFormat[format].orEmpty().sortedWith(folderComparator)
                val existing = groupsByFormat[format]
                val group = existing ?: GroupedItemList(
                    key = GroupingKeys.MostRecentKey(
                        formatResultKey = format,
                        instant = sortedFolders.firstOrNull()?.lastActivity ?: noActivityInstant
                    ),
                    items = emptyList()
                )
                group.copy(
                    folders = placeFolders(group.items, sortedFolders) { item, folder ->
                        val activity = folder.lastActivity
                        activity == null || recentDate(item) >= activity
                    }
                )
            }
            .sortedWith { first, second ->
                MostRecentKeyComparator.reversed().compare(
                    first.key as GroupingKeys.MostRecentKey,
                    second.key as GroupingKeys.MostRecentKey
                )
            }
    }

    private fun placeFolders(
        items: List<ItemUiModel>,
        sortedFolders: List<FolderRowUiModel>,
        itemPrecedesFolder: (ItemUiModel, FolderRowUiModel) -> Boolean
    ): List<IndexedFolderRow> {
        var pointer = 0
        return sortedFolders.map { folder ->
            while (pointer < items.size && itemPrecedesFolder(items[pointer], folder)) {
                pointer++
            }
            IndexedFolderRow(index = pointer, folder = folder)
        }
    }

    private fun recentDate(item: ItemUiModel): Instant =
        item.lastAutofillTime?.let { maxOf(it, item.modificationTime) } ?: item.modificationTime

    private fun String.alphabeticalKey(): GroupingKeys.AlphabeticalKey = GroupingKeys.AlphabeticalKey(
        firstOrNull()?.takeIf { it.isLetter() }?.uppercaseChar() ?: '#'
    )
}
