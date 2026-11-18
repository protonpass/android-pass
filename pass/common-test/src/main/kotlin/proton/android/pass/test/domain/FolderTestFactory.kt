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

package proton.android.pass.test.domain

import kotlinx.datetime.Instant
import proton.android.pass.domain.Folder
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.UserId
import proton.android.pass.domain.VaultId

object FolderTestFactory {

    fun create(
        userId: UserId = UserId("user-id"),
        shareId: ShareId = ShareId("share-id"),
        vaultId: VaultId = VaultId("vault-id"),
        folderId: FolderId = FolderId("folder-id"),
        parentFolderId: FolderId? = null,
        folderKey: String = "folder-key",
        name: String = "Folder ${folderId.id}",
        createTime: Instant = Instant.fromEpochSeconds(0),
        modifyTime: Instant = Instant.fromEpochSeconds(0)
    ): Folder = Folder(
        userId = userId,
        shareId = shareId,
        vaultId = vaultId,
        folderId = folderId,
        parentFolderId = parentFolderId,
        folderKey = folderKey,
        name = name,
        createTime = createTime,
        modifyTime = modifyTime
    )
}
