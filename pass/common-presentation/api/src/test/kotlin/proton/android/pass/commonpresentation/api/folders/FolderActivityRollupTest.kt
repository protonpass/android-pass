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

package proton.android.pass.commonpresentation.api.folders

import com.google.common.truth.Truth.assertThat
import kotlinx.datetime.Instant
import org.junit.Test
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.FolderItemStats
import proton.android.pass.test.domain.FolderTestFactory

class FolderActivityRollupTest {

    private fun folder(
        id: String,
        parent: String? = null,
        createdAt: Long = 0
    ) = FolderTestFactory.create(
        folderId = FolderId(id),
        parentFolderId = parent?.let { FolderId(it) },
        createTime = Instant.fromEpochSeconds(createdAt)
    )

    private fun stats(count: Long, seconds: Long) = FolderItemStats(count, Instant.fromEpochSeconds(seconds))

    @Test
    fun `empty input returns empty map`() {
        assertThat(FolderActivityRollup.compute(emptyList(), emptyMap())).isEmpty()
    }

    @Test
    fun `folder without items has no activity`() {
        val result = FolderActivityRollup.compute(listOf(folder("a")), emptyMap())

        assertThat(result[FolderId("a")]).isEqualTo(FolderActivity(0, null))
    }

    @Test
    fun `leaf folder reports its own stats`() {
        val result = FolderActivityRollup.compute(
            listOf(folder("a")),
            mapOf(FolderId("a") to stats(3, 100))
        )

        assertThat(result[FolderId("a")]).isEqualTo(FolderActivity(3, Instant.fromEpochSeconds(100)))
    }

    @Test
    fun `parent aggregates descendants recursively`() {
        val folders = listOf(folder("a"), folder("b", "a"), folder("c", "b"))
        val result = FolderActivityRollup.compute(
            folders,
            mapOf(
                FolderId("a") to stats(1, 10),
                FolderId("c") to stats(2, 500)
            )
        )

        assertThat(result[FolderId("a")]).isEqualTo(FolderActivity(3, Instant.fromEpochSeconds(500)))
        assertThat(result[FolderId("b")]).isEqualTo(FolderActivity(2, Instant.fromEpochSeconds(500)))
        assertThat(result[FolderId("c")]).isEqualTo(FolderActivity(2, Instant.fromEpochSeconds(500)))
    }

    @Test
    fun `parent keeps its own later date over older children`() {
        val folders = listOf(folder("a"), folder("b", "a"))
        val result = FolderActivityRollup.compute(
            folders,
            mapOf(
                FolderId("a") to stats(1, 900),
                FolderId("b") to stats(1, 5)
            )
        )

        assertThat(result[FolderId("a")]).isEqualTo(FolderActivity(2, Instant.fromEpochSeconds(900)))
    }

    @Test
    fun `siblings do not affect each other`() {
        val folders = listOf(folder("a"), folder("b"))
        val result = FolderActivityRollup.compute(
            folders,
            mapOf(FolderId("a") to stats(1, 10), FolderId("b") to stats(4, 20))
        )

        assertThat(result[FolderId("a")]?.itemCount).isEqualTo(1)
        assertThat(result[FolderId("b")]?.itemCount).isEqualTo(4)
    }

    @Test
    fun `circular references terminate`() {
        val folders = listOf(folder("a", "b"), folder("b", "a"))
        val result = FolderActivityRollup.compute(
            folders,
            mapOf(FolderId("a") to stats(1, 10), FolderId("b") to stats(1, 20))
        )

        assertThat(result.keys).containsExactly(FolderId("a"), FolderId("b"))
    }

    @Test
    fun `orphan folder is treated as its own root`() {
        val result = FolderActivityRollup.compute(
            listOf(folder("a", "missing")),
            mapOf(FolderId("a") to stats(2, 7))
        )

        assertThat(result[FolderId("a")]).isEqualTo(FolderActivity(2, Instant.fromEpochSeconds(7)))
    }

    @Test
    fun `empty folder falls back to its creation time`() {
        val result = FolderActivityRollup.compute(listOf(folder("a", createdAt = 40)), emptyMap())

        assertThat(result[FolderId("a")]).isEqualTo(FolderActivity(0, Instant.fromEpochSeconds(40)))
    }

    @Test
    fun `item activity newer than creation time wins`() {
        val result = FolderActivityRollup.compute(
            listOf(folder("a", createdAt = 40)),
            mapOf(FolderId("a") to stats(1, 90))
        )

        assertThat(result[FolderId("a")]?.lastActivity).isEqualTo(Instant.fromEpochSeconds(90))
    }

    @Test
    fun `creation time newer than item activity wins`() {
        val result = FolderActivityRollup.compute(
            listOf(folder("a", createdAt = 90)),
            mapOf(FolderId("a") to stats(1, 40))
        )

        assertThat(result[FolderId("a")]?.lastActivity).isEqualTo(Instant.fromEpochSeconds(90))
    }

    @Test
    fun `newer empty subfolder bumps its parent`() {
        val result = FolderActivityRollup.compute(
            listOf(folder("a", createdAt = 10), folder("b", parent = "a", createdAt = 70)),
            emptyMap()
        )

        assertThat(result[FolderId("a")]?.lastActivity).isEqualTo(Instant.fromEpochSeconds(70))
    }
}
