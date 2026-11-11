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

package proton.android.pass.data.fakes.repositories

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import proton.android.pass.data.api.repositories.DraftAttachmentRepository
import proton.android.pass.domain.attachments.DraftAttachment
import proton.android.pass.domain.attachments.FileMetadata
import proton.android.pass.domain.attachments.PendingAttachmentId
import java.net.URI
import javax.inject.Inject

class FakeDraftAttachmentRepository @Inject constructor() : DraftAttachmentRepository {

    private val addedStates = mutableListOf<DraftAttachment>()

    val added: List<DraftAttachment> get() = addedStates.toList()

    override fun add(state: DraftAttachment) {
        addedStates.add(state)
    }

    override fun update(state: DraftAttachment) {
        // Do nothing
    }

    override fun get(uri: URI): DraftAttachment = DraftAttachment.Success(
        metadata = FileMetadata.unknown(uri),
        pendingAttachmentId = PendingAttachmentId("attachmentId")
    )

    override fun observeAll(): Flow<List<DraftAttachment>> = flowOf(emptyList())

    override fun getAll(): List<DraftAttachment> = emptyList()

    override fun observeNew(): Flow<DraftAttachment> = emptyFlow()

    override fun remove(uri: URI): Boolean = true

    override fun clearAll(): Boolean = true

    override fun contains(uri: URI): Flow<Boolean> = flowOf(true)
}
