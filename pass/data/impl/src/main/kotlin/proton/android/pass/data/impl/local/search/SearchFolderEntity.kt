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

package proton.android.pass.data.impl.local.search

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = SearchFolderEntity.TABLE,
    primaryKeys = [SearchFolderEntity.Columns.SHARE_ID, SearchFolderEntity.Columns.FOLDER_ID],
    indices = [
        Index(value = [SearchFolderEntity.Columns.USER_ID]),
        Index(
            value = [
                SearchFolderEntity.Columns.USER_ID,
                SearchFolderEntity.Columns.SHARE_ID,
                SearchFolderEntity.Columns.PARENT_FOLDER_ID
            ]
        )
    ]
)
data class SearchFolderEntity(
    @ColumnInfo(name = Columns.USER_ID)
    val userId: String,

    @ColumnInfo(name = Columns.SHARE_ID)
    val shareId: String,

    @ColumnInfo(name = Columns.FOLDER_ID)
    val folderId: String,

    @ColumnInfo(name = Columns.PARENT_FOLDER_ID)
    val parentFolderId: String?,

    @ColumnInfo(name = Columns.NAME)
    val name: String,

    @ColumnInfo(name = Columns.CREATE_TIME, defaultValue = "0")
    val createTime: Long = 0L
) {
    object Columns {
        const val USER_ID = "user_id"
        const val SHARE_ID = "share_id"
        const val FOLDER_ID = "folder_id"
        const val PARENT_FOLDER_ID = "parent_folder_id"
        const val NAME = "name"
        const val CREATE_TIME = "create_time"
    }

    companion object {
        const val TABLE = "search_folders"
    }
}
