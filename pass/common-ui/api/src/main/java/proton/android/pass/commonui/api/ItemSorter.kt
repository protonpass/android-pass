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

package proton.android.pass.commonui.api

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toLocalDateTime
import proton.android.pass.commonui.api.DateFormatUtils.Format.Last30Days
import proton.android.pass.commonui.api.DateFormatUtils.Format.Last60Days
import proton.android.pass.commonui.api.DateFormatUtils.Format.Last90Days
import proton.android.pass.commonui.api.DateFormatUtils.Format.LastTwoWeeks
import proton.android.pass.commonui.api.DateFormatUtils.Format.LastYear
import proton.android.pass.commonui.api.DateFormatUtils.Format.MoreThan1Year
import proton.android.pass.commonui.api.DateFormatUtils.Format.ThisWeek
import proton.android.pass.commonui.api.DateFormatUtils.Format.Today
import proton.android.pass.commonui.api.DateFormatUtils.Format.Yesterday
import proton.android.pass.commonuimodels.api.FolderRowUiModel
import proton.android.pass.commonuimodels.api.ItemUiModel
import java.time.format.DateTimeFormatter

data class IndexedFolderRow(
    val index: Int,
    val folder: FolderRowUiModel
)

data class GroupedItemList(
    val key: GroupingKeys,
    val items: List<ItemUiModel>,
    val folders: List<IndexedFolderRow> = emptyList()
)

sealed interface GroupingKeys {
    data class AlphabeticalKey(val character: Char) : GroupingKeys
    data class MonthlyKey(
        val monthKey: String,
        val instant: Instant
    ) : GroupingKeys

    data class MostRecentKey(
        val formatResultKey: DateFormatUtils.Format,
        val instant: Instant
    ) : GroupingKeys

    data object NoGrouping : GroupingKeys
}

object AlphabeticalKeyComparator : Comparator<GroupingKeys.AlphabeticalKey> {
    override fun compare(o1: GroupingKeys.AlphabeticalKey?, o2: GroupingKeys.AlphabeticalKey?): Int {
        if (o1 == null || o2 == null) {
            return 0
        }
        return o1.character.compareTo(o2.character)
    }
}

object MonthlyKeyComparator : Comparator<GroupingKeys.MonthlyKey> {
    override fun compare(o1: GroupingKeys.MonthlyKey?, o2: GroupingKeys.MonthlyKey?): Int {
        if (o1 == null || o2 == null) {
            return 0
        }
        return o1.instant.compareTo(o2.instant)
    }
}

object MostRecentKeyComparator : Comparator<GroupingKeys.MostRecentKey> {
    override fun compare(o1: GroupingKeys.MostRecentKey?, o2: GroupingKeys.MostRecentKey?): Int {
        if (o1 == null || o2 == null) {
            return 0
        }
        return o1.instant.compareTo(o2.instant)
    }
}

object ItemSorter {
    private val monthlyFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", java.util.Locale.ENGLISH)

    private fun List<ItemUiModel>.groupByFirstChar(): Map<GroupingKeys.AlphabeticalKey, List<ItemUiModel>> = groupBy {
        it.contents.title.firstOrNull()?.takeIf { char -> char.isLetter() }?.uppercaseChar()
            ?: '#'
    }
        .mapKeys { GroupingKeys.AlphabeticalKey(it.key) }

    fun List<ItemUiModel>.groupAndSortByTitleAsc(): List<GroupedItemList> = groupByFirstChar()
        .toSortedMap(AlphabeticalKeyComparator)
        .map { entry ->
            GroupedItemList(entry.key, entry.value.sortByTitleAsc())
        }

    fun List<ItemUiModel>.sortByTitleAsc(): List<ItemUiModel> = sortedBy { it.contents.title.lowercase() }

    fun List<ItemUiModel>.groupAndSortByTitleDesc(): List<GroupedItemList> = groupByFirstChar()
        .toSortedMap(AlphabeticalKeyComparator.reversed())
        .map { entry ->
            GroupedItemList(entry.key, entry.value.sortByTitleDesc())
        }

    fun List<ItemUiModel>.sortByTitleDesc(): List<ItemUiModel> = sortedByDescending { it.contents.title.lowercase() }

    private fun List<ItemUiModel>.groupByMonthAndYear(timeZone: TimeZone) = groupBy {
        monthlyFormatter.format(
            it.createTime.toLocalDateTime(timeZone).toJavaLocalDateTime()
        )
    }.mapKeys { GroupingKeys.MonthlyKey(it.key, it.value.first().createTime) }

    fun List<ItemUiModel>.groupAndSortByCreationAsc(
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): List<GroupedItemList> = groupByMonthAndYear(timeZone)
        .toSortedMap(MonthlyKeyComparator)
        .map { entry -> GroupedItemList(entry.key, entry.value.sortByCreationAsc()) }

    fun List<ItemUiModel>.sortByCreationAsc(): List<ItemUiModel> = sortedBy { it.createTime }

    fun List<ItemUiModel>.groupAndSortByCreationDesc(
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): List<GroupedItemList> = groupByMonthAndYear(timeZone)
        .toSortedMap(MonthlyKeyComparator.reversed())
        .map { entry ->
            GroupedItemList(entry.key, entry.value.sortByCreationDesc())
        }

    fun List<ItemUiModel>.sortByCreationDesc(): List<ItemUiModel> = sortedByDescending { it.createTime }

    fun List<ItemUiModel>.groupAndSortByMostRecent(
        now: Instant,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): List<GroupedItemList> = groupBy { item ->
        DateFormatUtils.getFormat(
            now = now,
            toFormat = recentDate(item.modificationTime, item.lastAutofillTime),
            timeZone = timeZone,
            acceptedFormats = listOf(
                Today,
                Yesterday,
                ThisWeek,
                LastTwoWeeks,
                Last30Days,
                Last60Days,
                Last90Days,
                LastYear,
                MoreThan1Year
            )
        )
    }
        .mapKeys { entry ->
            GroupingKeys.MostRecentKey(
                entry.key,
                entry.value.first().let { recentDate(it.modificationTime, it.lastAutofillTime) }
            )
        }
        .toSortedMap(MostRecentKeyComparator.reversed())
        .map { entry ->
            GroupedItemList(entry.key, entry.value.sortMostRecent())
        }

    fun List<ItemUiModel>.sortMostRecent(): List<ItemUiModel> =
        sortedByDescending { recentDate(it.modificationTime, it.lastAutofillTime) }

    fun List<ItemUiModel>.sortSuggestionsByMostRecent(): List<ItemUiModel> =
        sortedByDescending { recentDate(it.modificationTime, it.lastAutofillTime) }

    fun List<ItemUiModel>.sortRecentPinTime(): List<ItemUiModel> = sortedByDescending { itemModel ->
        itemModel.pinTime ?: recentDate(itemModel.modificationTime, itemModel.lastAutofillTime)
    }

    private fun recentDate(modificationTime: Instant, lastAutofillTime: Instant?): Instant =
        lastAutofillTime?.let { maxOf(it, modificationTime) } ?: modificationTime
}
