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

import com.google.common.truth.Truth.assertThat
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import org.junit.Test
import proton.android.pass.commonui.api.DateFormatUtils
import proton.android.pass.commonui.api.GroupedItemList
import proton.android.pass.commonui.api.GroupingKeys
import proton.android.pass.commonui.api.IndexedFolderRow
import proton.android.pass.commonuimodels.api.FolderRowUiModel
import proton.android.pass.commonuimodels.api.ItemUiModel
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ItemContents
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.ShareType
import proton.android.pass.domain.UserId
import proton.android.pass.searchoptions.api.SearchSortingType

class HomeFolderRowsMergerTest {

    private val now = Instant.fromEpochSeconds(NOW_SECONDS)

    private fun item(
        title: String,
        modifiedSecondsAgo: Long = 0,
        id: String = title
    ) = ItemUiModel(
        id = ItemId(id),
        shareId = ShareId("share"),
        userId = UserId("user"),
        contents = ItemContents.Note(title = title, note = "", customFields = emptyList()),
        state = 0,
        createTime = now,
        modificationTime = Instant.fromEpochSeconds(NOW_SECONDS - modifiedSecondsAgo),
        lastAutofillTime = null,
        isPinned = false,
        pinTime = null,
        revision = 1,
        shareCount = 0,
        shareType = ShareType.Vault
    )

    private fun folder(name: String, activitySecondsAgo: Long? = null) = FolderRowUiModel(
        shareId = ShareId("share"),
        folderId = FolderId(name),
        name = name,
        itemCount = 1,
        lastActivity = activitySecondsAgo?.let { Instant.fromEpochSeconds(NOW_SECONDS - it) }
    )

    private fun merge(
        groups: List<GroupedItemList>,
        folders: List<FolderRowUiModel>,
        sorting: SearchSortingType
    ) = HomeFolderRowsMerger.merge(groups, folders, sorting, now, TimeZone.UTC)

    private fun List<GroupedItemList>.folderNames(): List<List<String>> = map { group ->
        group.folders.map { it.folder.name }
    }

    @Test
    fun `no folders returns the groups untouched`() {
        val groups = listOf(GroupedItemList(GroupingKeys.AlphabeticalKey('A'), listOf(item("apple"))))

        assertThat(merge(groups, emptyList(), SearchSortingType.TitleAsc)).isEqualTo(groups)
    }

    @Test
    fun `search matches lead above the items ordered by name in every sorting`() {
        val groups = listOf(GroupedItemList(GroupingKeys.AlphabeticalKey('A'), listOf(item("apple"))))

        val result = HomeFolderRowsMerger.mergeSearchMatches(groups, listOf(folder("beta"), folder("Alpha")))

        assertThat(result).hasSize(2)
        assertThat(result[0].key).isEqualTo(GroupingKeys.NoGrouping)
        assertThat(result[0].items).isEmpty()
        assertThat(result.take(1).folderNames()).containsExactly(listOf("Alpha", "beta"))
        assertThat(result[1]).isEqualTo(groups[0])
    }

    @Test
    fun `search matches with no folders return the groups untouched`() {
        val groups = listOf(GroupedItemList(GroupingKeys.AlphabeticalKey('A'), listOf(item("apple"))))

        assertThat(HomeFolderRowsMerger.mergeSearchMatches(groups, emptyList())).isEqualTo(groups)
    }

    @Test
    fun `title asc places folder between items by lowercase name`() {
        val groups = listOf(
            GroupedItemList(
                GroupingKeys.AlphabeticalKey('A'),
                listOf(item("alpha"), item("Alps"), item("azure"))
            )
        )

        val result = merge(groups, listOf(folder("Alpine")), SearchSortingType.TitleAsc)

        assertThat(result).hasSize(1)
        assertThat(result[0].folders).containsExactly(IndexedFolderRow(1, folder("Alpine")))
        assertThat(result[0].items.map { it.contents.title }).containsExactly("alpha", "Alps", "azure").inOrder()
    }

    @Test
    fun `title asc creates a group when no item shares the letter and keeps key order`() {
        val groups = listOf(
            GroupedItemList(GroupingKeys.AlphabeticalKey('A'), listOf(item("apple"))),
            GroupedItemList(GroupingKeys.AlphabeticalKey('Z'), listOf(item("zebra")))
        )

        val result = merge(groups, listOf(folder("Mail")), SearchSortingType.TitleAsc)

        assertThat(result.map { it.key }).containsExactly(
            GroupingKeys.AlphabeticalKey('A'),
            GroupingKeys.AlphabeticalKey('M'),
            GroupingKeys.AlphabeticalKey('Z')
        ).inOrder()
        assertThat(result[1].items).isEmpty()
        assertThat(result[1].folders.map { it.folder.name }).containsExactly("Mail")
    }

    @Test
    fun `title asc puts non letter names under hash`() {
        val groups = listOf(GroupedItemList(GroupingKeys.AlphabeticalKey('A'), listOf(item("apple"))))

        val result = merge(groups, listOf(folder("123")), SearchSortingType.TitleAsc)

        assertThat(result.map { it.key }).containsExactly(
            GroupingKeys.AlphabeticalKey('#'),
            GroupingKeys.AlphabeticalKey('A')
        ).inOrder()
    }

    @Test
    fun `title desc orders groups and folders descending`() {
        val groups = listOf(
            GroupedItemList(GroupingKeys.AlphabeticalKey('B'), listOf(item("bz"), item("bb"), item("ba")))
        )

        val result = merge(
            groups,
            listOf(folder("bc"), folder("bd")),
            SearchSortingType.TitleDesc
        )

        assertThat(result[0].folders.map { it.folder.name to it.index })
            .containsExactly("bd" to 1, "bc" to 1)
            .inOrder()
    }

    @Test
    fun `most recent places folder by last activity among items`() {
        val groups = listOf(
            GroupedItemList(
                GroupingKeys.MostRecentKey(DateFormatUtils.Format.Today, now),
                listOf(item("new", modifiedSecondsAgo = 10), item("old", modifiedSecondsAgo = 5000))
            )
        )

        val result = merge(groups, listOf(folder("f", activitySecondsAgo = 100)), SearchSortingType.MostRecent)

        assertThat(result).hasSize(1)
        assertThat(result[0].folders).containsExactly(IndexedFolderRow(1, folder("f", 100)))
    }

    @Test
    fun `most recent folder with fresher activity goes first`() {
        val groups = listOf(
            GroupedItemList(
                GroupingKeys.MostRecentKey(DateFormatUtils.Format.Today, now),
                listOf(item("a", modifiedSecondsAgo = 100))
            )
        )

        val result = merge(groups, listOf(folder("f", activitySecondsAgo = 1)), SearchSortingType.MostRecent)

        assertThat(result[0].folders.map { it.index }).containsExactly(0)
    }

    @Test
    fun `most recent creates a group for the folder bucket in descending order`() {
        val monthAgo = 40L * SECONDS_PER_DAY
        val groups = listOf(
            GroupedItemList(
                GroupingKeys.MostRecentKey(DateFormatUtils.Format.Today, now),
                listOf(item("a", modifiedSecondsAgo = 10))
            ),
            GroupedItemList(
                GroupingKeys.MostRecentKey(
                    DateFormatUtils.Format.LastYear,
                    Instant.fromEpochSeconds(NOW_SECONDS - 200L * SECONDS_PER_DAY)
                ),
                listOf(item("b", modifiedSecondsAgo = 200L * SECONDS_PER_DAY))
            )
        )

        val result = merge(groups, listOf(folder("f", activitySecondsAgo = monthAgo)), SearchSortingType.MostRecent)

        val formats = result.map { (it.key as GroupingKeys.MostRecentKey).formatResultKey }
        assertThat(formats).containsExactly(
            DateFormatUtils.Format.Today,
            DateFormatUtils.Format.Last60Days,
            DateFormatUtils.Format.LastYear
        ).inOrder()
        assertThat(result[1].items).isEmpty()
        assertThat(result[1].folders.map { it.folder.name }).containsExactly("f")
    }

    @Test
    fun `most recent folder without activity goes in a leading block without date`() {
        val groups = listOf(
            GroupedItemList(
                GroupingKeys.MostRecentKey(DateFormatUtils.Format.Today, now),
                listOf(item("a", modifiedSecondsAgo = 10))
            )
        )

        val folders = listOf(folder("empty"), folder("beta", activitySecondsAgo = 5))
        val result = merge(groups, folders, SearchSortingType.MostRecent)

        assertThat(result).hasSize(2)
        assertThat(result[0].key).isEqualTo(GroupingKeys.NoGrouping)
        assertThat(result[0].folders.map { it.folder.name }).containsExactly("empty")
        assertThat(result[1].folders.map { it.folder.name }).containsExactly("beta")
    }

    @Test
    fun `most recent ties between folders are broken by name`() {
        val result = merge(
            emptyList(),
            listOf(folder("b", activitySecondsAgo = 10), folder("a", activitySecondsAgo = 10)),
            SearchSortingType.MostRecent
        )

        assertThat(result.folderNames()).containsExactly(listOf("a", "b"))
    }

    @Test
    fun `creation sorts put folders in a leading block ordered by name`() {
        val groups = listOf(
            GroupedItemList(GroupingKeys.MonthlyKey("January 2026", now), listOf(item("a")))
        )

        listOf(SearchSortingType.CreationAsc, SearchSortingType.CreationDesc).forEach { sorting ->
            val result = merge(groups, listOf(folder("Zed"), folder("alpha")), sorting)

            assertThat(result).hasSize(2)
            assertThat(result[0].key).isEqualTo(GroupingKeys.NoGrouping)
            assertThat(result[0].items).isEmpty()
            assertThat(result[0].folders.map { it.folder.name }).containsExactly("alpha", "Zed").inOrder()
            assertThat(result[1]).isEqualTo(groups[0])
        }
    }

    @Test
    fun `groups keyed for another sort fall back to a leading folder block`() {
        val groups = listOf(GroupedItemList(GroupingKeys.MonthlyKey("January 2026", now), listOf(item("a"))))

        val result = merge(groups, listOf(folder("Docs")), SearchSortingType.TitleAsc)

        assertThat(result).hasSize(2)
        assertThat(result[0].key).isEqualTo(GroupingKeys.NoGrouping)
        assertThat(result[1]).isEqualTo(groups[0])
    }

    @Test
    fun `folder only input produces non empty groups`() {
        val result = merge(emptyList(), listOf(folder("Docs")), SearchSortingType.TitleAsc)

        assertThat(result).hasSize(1)
        assertThat(result[0].items).isEmpty()
        assertThat(result[0].folders).hasSize(1)
    }

    @Test
    fun `leading order sorts by lowercase name for title asc`() {
        val result = HomeFolderRowsMerger.leadingOrder(
            listOf(folder("Zed"), folder("alpha")),
            SearchSortingType.TitleAsc
        )

        assertThat(result.map { it.name }).containsExactly("alpha", "Zed").inOrder()
    }

    @Test
    fun `leading order reverses names for title desc`() {
        val result = HomeFolderRowsMerger.leadingOrder(
            listOf(folder("alpha"), folder("Zed")),
            SearchSortingType.TitleDesc
        )

        assertThat(result.map { it.name }).containsExactly("Zed", "alpha").inOrder()
    }

    @Test
    fun `leading order puts fresher activity first and no activity last for most recent`() {
        val result = HomeFolderRowsMerger.leadingOrder(
            listOf(folder("empty"), folder("old", 500), folder("new", 5)),
            SearchSortingType.MostRecent
        )

        assertThat(result.map { it.name }).containsExactly("new", "old", "empty").inOrder()
    }

    @Test
    fun `leading order sorts by name for creation sorts`() {
        listOf(SearchSortingType.CreationAsc, SearchSortingType.CreationDesc).forEach { sorting ->
            val result = HomeFolderRowsMerger.leadingOrder(listOf(folder("b"), folder("a")), sorting)

            assertThat(result.map { it.name }).containsExactly("a", "b").inOrder()
        }
    }

    private companion object {
        const val NOW_SECONDS = 1_800_000_000L
        const val SECONDS_PER_DAY = 86_400L
    }
}
