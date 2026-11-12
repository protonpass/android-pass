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

package proton.android.pass.data.impl.local.attachments

import kotlinx.coroutines.flow.Flow
import proton.android.pass.data.impl.db.entities.attachments.AttachmentEntity
import proton.android.pass.data.impl.db.entities.attachments.AttachmentWithChunks
import proton.android.pass.data.impl.db.entities.attachments.ChunkEntity
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.UserId
import proton.android.pass.domain.attachments.AttachmentDownloadStatus
import proton.android.pass.domain.attachments.AttachmentId

@Suppress("TooManyFunctions", "ComplexInterface")
interface LocalAttachmentsDataSource {

    suspend fun removeAttachmentsForItem(shareId: ShareId, itemId: ItemId)

    suspend fun getActiveAttachmentIds(shareId: ShareId, itemId: ItemId): List<AttachmentId>

    suspend fun removeAttachmentsById(
        userId: UserId,
        shareId: ShareId,
        itemId: ItemId,
        attachmentIdList: List<AttachmentId>
    ): List<String>

    @Suppress("FunctionMaxLength")
    fun observeActiveAttachmentsWithChunksForItem(shareId: ShareId, itemId: ItemId): Flow<List<AttachmentWithChunks>>

    @Suppress("FunctionMaxLength")
    fun observeAllAttachmentsWithChunksForItemRevisions(
        shareId: ShareId,
        itemId: ItemId
    ): Flow<List<AttachmentWithChunks>>

    suspend fun saveAttachmentsWithChunks(attachmentEntities: List<AttachmentEntity>, chunkEntities: List<ChunkEntity>)

    suspend fun getAttachmentById(
        shareId: ShareId,
        itemId: ItemId,
        attachmentId: AttachmentId
    ): AttachmentEntity?

    suspend fun getChunksForAttachment(
        shareId: ShareId,
        itemId: ItemId,
        attachmentId: AttachmentId
    ): List<ChunkEntity>

    suspend fun updateAttachment(attachmentEntity: AttachmentEntity)

    fun observeAllActiveAttachments(userId: UserId, shareIds: List<ShareId>): Flow<List<AttachmentWithChunks>>

    fun observePendingDownloads(
        userId: UserId,
        shareIds: List<ShareId>,
        includeFailed: Boolean
    ): Flow<List<AttachmentWithChunks>>

    suspend fun updateDownloadStatus(
        userId: UserId,
        shareId: ShareId,
        itemId: ItemId,
        attachmentId: AttachmentId,
        status: AttachmentDownloadStatus
    )

    suspend fun resetDownloadingToPending(userId: UserId, shareIds: List<ShareId>)

    suspend fun resetDownloadingToIdle(userId: UserId, shareIds: List<ShareId>)

    suspend fun resetDownloadedToIdle(userId: UserId, shareIds: List<ShareId>)

    suspend fun resetAllDownloadingToIdle(userId: UserId)

    suspend fun resetAllDownloadedToIdle(userId: UserId)

    suspend fun resetIdleToPending(userId: UserId, shareIds: List<ShareId>)

    suspend fun resetPausedToPending(userId: UserId, shareIds: List<ShareId>)

    fun observeDownloadedCount(userId: UserId, shareIds: List<ShareId>): Flow<Int>

    fun observeTotalCount(userId: UserId, shareIds: List<ShareId>): Flow<Int>

    fun observeAttachmentById(
        userId: UserId,
        shareId: ShareId,
        itemId: ItemId,
        attachmentId: AttachmentId
    ): Flow<AttachmentWithChunks?>
}
