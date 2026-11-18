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

package proton.android.pass.data.impl.fakes.mother

import proton.android.pass.data.impl.responses.FolderApiModel

object FolderApiModelTestFactory {

    fun create(
        vaultId: String = "vault-id",
        folderId: String = "folder-id",
        parentFolderId: String? = null,
        keyRotation: Long = 1,
        folderKey: String = "folder-key",
        contentFormatVersion: Int = 1,
        content: String = "server-content",
        createTime: Long = 1_000L,
        modifyTime: Long = 1_000L
    ): FolderApiModel = FolderApiModel(
        vaultId = vaultId,
        folderId = folderId,
        parentFolderId = parentFolderId,
        keyRotation = keyRotation,
        folderKey = folderKey,
        contentFormatVersion = contentFormatVersion,
        content = content,
        createTime = createTime,
        modifyTime = modifyTime
    )
}
