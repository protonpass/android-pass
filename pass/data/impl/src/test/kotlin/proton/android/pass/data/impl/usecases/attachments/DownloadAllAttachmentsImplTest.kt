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

package proton.android.pass.data.impl.usecases.attachments

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import me.proton.core.crypto.common.keystore.EncryptedByteArray
import org.junit.Before
import org.junit.Test
import proton.android.pass.data.api.usecases.attachments.DownloadAllResult
import proton.android.pass.data.fakes.repositories.FakeAttachmentRepository
import proton.android.pass.data.fakes.usecases.attachments.FakeDownloadAttachment
import proton.android.pass.data.impl.fakes.FakeLocalItemDataSource
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.UserId
import proton.android.pass.domain.attachments.Attachment
import proton.android.pass.domain.attachments.AttachmentDownloadStatus
import proton.android.pass.domain.attachments.AttachmentId
import proton.android.pass.domain.attachments.AttachmentType
import proton.android.pass.domain.attachments.PersistentAttachmentId

class DownloadAllAttachmentsImplTest {

    private lateinit var attachmentRepository: FakeAttachmentRepository
    private lateinit var downloadAttachment: FakeDownloadAttachment
    private lateinit var instance: DownloadAllAttachmentsImpl

    private val userId = UserId("user")
    private val shareIds = listOf(ShareId("vaultA"), ShareId("vaultB"))

    @Before
    fun setUp() {
        attachmentRepository = FakeAttachmentRepository()
        downloadAttachment = FakeDownloadAttachment()
        instance = DownloadAllAttachmentsImpl(attachmentRepository, downloadAttachment, FakeLocalItemDataSource())
    }

    @Test
    fun `downloads attachments that become pending while the worker is running`() = runTest {
        val first = attachment("first")
        val synced = attachment("synced")
        attachmentRepository.enqueuePendingDownloads(listOf(first), listOf(synced))

        val result = instance(userId, shareIds, includeFailed = false)

        assertThat(result).isEqualTo(DownloadAllResult.Success)
        assertThat(downloadAttachment.getDownloaded()).containsExactly(first, synced).inOrder()
    }

    @Test
    fun `only the first pass retries failed attachments`() = runTest {
        attachmentRepository.enqueuePendingDownloads(listOf(attachment("first")), listOf(attachment("second")))

        instance(userId, shareIds, includeFailed = true)

        assertThat(attachmentRepository.getPendingDownloadIncludeFailedCalls())
            .containsExactly(true, false, false)
            .inOrder()
    }

    @Test
    fun `stops after the maximum number of passes`() = runTest {
        repeat(10) { attachmentRepository.enqueuePendingDownloads(listOf(attachment("a$it"))) }

        instance(userId, shareIds, includeFailed = false)

        assertThat(downloadAttachment.getDownloaded()).hasSize(5)
    }

    @Test
    fun `promotes idle attachments to pending after every refresh`() = runTest {
        attachmentRepository.enqueuePendingDownloads(listOf(attachment("first")), listOf(attachment("second")))

        instance(userId, shareIds, includeFailed = false)

        assertThat(attachmentRepository.resetIdleToPendingCalls).isEqualTo(3)
    }

    @Test
    fun `does nothing when there are no pending attachments`() = runTest {
        val result = instance(userId, shareIds, includeFailed = false)

        assertThat(result).isEqualTo(DownloadAllResult.Success)
        assertThat(downloadAttachment.getDownloaded()).isEmpty()
    }

    private fun attachment(id: String) = Attachment(
        userId = userId,
        id = AttachmentId(id),
        persistentId = PersistentAttachmentId("persistent_$id"),
        shareId = shareIds.first(),
        itemId = ItemId("item"),
        name = "$id.txt",
        mimeType = "text/plain",
        type = AttachmentType.Document,
        size = 100L,
        createTime = Instant.fromEpochSeconds(1000),
        modifyTime = Instant.fromEpochSeconds(1000),
        revisionAdded = 1,
        revisionRemoved = null,
        reencryptedKey = EncryptedByteArray(ByteArray(32)),
        chunks = emptyList(),
        encryptionVersion = 1,
        downloadStatus = AttachmentDownloadStatus.Pending
    )
}
