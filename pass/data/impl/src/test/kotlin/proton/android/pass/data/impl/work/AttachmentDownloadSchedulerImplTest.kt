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

package proton.android.pass.data.impl.work

import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import proton.android.pass.data.fakes.repositories.FakeAttachmentRepository
import proton.android.pass.data.impl.fakes.FakeShareRepository
import proton.android.pass.data.impl.fakes.FakeWorkManager
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.ShareType
import proton.android.pass.domain.UserId
import proton.android.pass.domain.attachments.AttachmentId
import proton.android.pass.preferences.AllowCellularDownloadPreference
import proton.android.pass.preferences.DownloadSharedItemsAttachmentsPreference
import proton.android.pass.preferences.FakePreferenceRepository

class AttachmentDownloadSchedulerImplTest {

    private lateinit var workManager: FakeWorkManager
    private lateinit var shareRepository: FakeShareRepository
    private lateinit var attachmentRepository: FakeAttachmentRepository
    private lateinit var preferences: FakePreferenceRepository
    private lateinit var instance: AttachmentDownloadSchedulerImpl

    private val userId = UserId("user")
    private val vaultA = ShareId("vaultA")
    private val vaultB = ShareId("vaultB")
    private val sharedItem = ShareId("sharedItem")
    private val workName = AttachmentDownloadWorker.userWorkName(userId)

    @Before
    fun setUp() {
        workManager = FakeWorkManager()
        shareRepository = FakeShareRepository().apply {
            setShareType(vaultA, ShareType.Vault)
            setShareType(vaultB, ShareType.Vault)
            setShareType(sharedItem, ShareType.Item)
            setUsableShareIdsResult(Result.success(listOf(vaultA, vaultB, sharedItem)))
        }
        attachmentRepository = FakeAttachmentRepository()
        preferences = FakePreferenceRepository().apply {
            setSharedItemsDownloadPref(userId, DownloadSharedItemsAttachmentsPreference.Enabled)
        }
        instance = AttachmentDownloadSchedulerImpl(workManager, shareRepository, attachmentRepository, preferences)
    }

    private fun shareIdsOf(work: FakeWorkManager.EnqueuedUniqueWork): List<String>? =
        work.requests.single().workSpec.input.getStringArray("share_ids")?.toList()

    @Test
    fun `scheduleAll enqueues one user worker with every share using KEEP`() = runTest {
        instance.scheduleAll(userId)

        val work = workManager.enqueuedUniqueWork.single()
        assertThat(work.name).isEqualTo(workName)
        assertThat(work.policy).isEqualTo(ExistingWorkPolicy.KEEP)
        assertThat(shareIdsOf(work))
            .containsExactly("vaultA", "vaultB", "sharedItem")
            .inOrder()
        assertThat(work.requests.single().workSpec.input.getBoolean("include_failed", true)).isFalse()
    }

    @Test
    fun `scheduleAll with force uses REPLACE and includes failed`() = runTest {
        instance.scheduleAll(userId, force = true)

        val work = workManager.enqueuedUniqueWork.single()
        assertThat(work.policy).isEqualTo(ExistingWorkPolicy.REPLACE)
        assertThat(work.requests.single().workSpec.input.getBoolean("include_failed", false)).isTrue()
    }

    @Test
    fun `scheduleAll requires unmetered network unless cellular is allowed`() = runTest {
        instance.scheduleAll(userId)
        preferences.setAllowCellularDownloadPref(userId, AllowCellularDownloadPreference.Enabled)
        instance.scheduleAll(userId)

        val networkTypes = workManager.enqueuedUniqueWork
            .map { it.requests.single().workSpec.constraints.requiredNetworkType }
        assertThat(networkTypes).containsExactly(NetworkType.UNMETERED, NetworkType.CONNECTED).inOrder()
    }

    @Test
    fun `scheduleAll skips shared items when their download is disabled`() = runTest {
        preferences.setSharedItemsDownloadPref(userId, DownloadSharedItemsAttachmentsPreference.Disabled)

        instance.scheduleAll(userId)

        assertThat(shareIdsOf(workManager.enqueuedUniqueWork.single()))
            .containsExactly("vaultA", "vaultB")
            .inOrder()
    }

    @Test
    fun `scheduleAll does nothing without offline enabled shares`() = runTest {
        shareRepository.setUsableShareIdsResult(Result.success(emptyList()))

        instance.scheduleAll(userId)

        assertThat(workManager.enqueuedUniqueWork).isEmpty()
    }

    @Test
    fun `scheduleVault replaces the single user worker instead of creating a per vault one`() = runTest {
        instance.scheduleVault(userId, vaultA)

        val work = workManager.enqueuedUniqueWork.single()
        assertThat(work.name).isEqualTo(workName)
        assertThat(work.policy).isEqualTo(ExistingWorkPolicy.REPLACE)
        assertThat(shareIdsOf(work)).containsExactly("vaultA", "vaultB", "sharedItem")
    }

    @Test
    fun `scheduleAttachment uses its own work name so it is not replaced by the user worker`() = runTest {
        val attachmentId = AttachmentId("attachment")
        val itemId = ItemId("item")

        instance.scheduleAttachment(userId, vaultA, itemId, attachmentId)
        instance.scheduleVault(userId, vaultA)

        val tap = workManager.enqueuedUniqueWork.first()
        assertThat(tap.name).isEqualTo(AttachmentDownloadWorker.singleWorkName(userId, vaultA, itemId, attachmentId))
        assertThat(tap.name).isNotEqualTo(workName)
        assertThat(tap.policy).isEqualTo(ExistingWorkPolicy.KEEP)
        assertThat(workManager.cancelledUniqueWorkNames).isEmpty()
    }

    @Test
    fun `cancelVault cancels the user worker, clears the vault and reschedules the rest`() = runTest {
        shareRepository.setUsableShareIdsResult(Result.success(listOf(vaultB)))

        instance.cancelVault(userId, vaultA)

        assertThat(workManager.events).containsExactly("cancel:$workName", "enqueue:$workName").inOrder()
        assertThat(attachmentRepository.getClearedAttachments()).containsExactly(userId to listOf(vaultA))
        val work = workManager.enqueuedUniqueWork.single()
        assertThat(work.policy).isEqualTo(ExistingWorkPolicy.REPLACE)
        assertThat(shareIdsOf(work)).containsExactly("vaultB")
    }

    @Test
    fun `cancelVault and cancelSharedItems also cancel single attachment downloads of the share`() = runTest {
        instance.cancelVault(userId, vaultA)
        instance.cancelSharedItems(userId)

        assertThat(workManager.cancelledTags).containsExactly(
            AttachmentDownloadWorker.shareTag(userId, vaultA),
            AttachmentDownloadWorker.shareTag(userId, sharedItem)
        ).inOrder()
    }

    @Test
    fun `cancelVault only clears when no offline vault remains`() = runTest {
        shareRepository.setUsableShareIdsResult(Result.success(emptyList()))

        instance.cancelVault(userId, vaultA)

        assertThat(workManager.cancelledUniqueWorkNames).containsExactly(workName)
        assertThat(attachmentRepository.getClearedAttachments()).containsExactly(userId to listOf(vaultA))
        assertThat(workManager.enqueuedUniqueWork).isEmpty()
    }

    @Test
    fun `cancelSharedItems clears only item shares and reschedules`() = runTest {
        preferences.setSharedItemsDownloadPref(userId, DownloadSharedItemsAttachmentsPreference.Disabled)

        instance.cancelSharedItems(userId)

        assertThat(workManager.events).containsExactly("cancel:$workName", "enqueue:$workName").inOrder()
        assertThat(attachmentRepository.getClearedAttachments()).containsExactly(userId to listOf(sharedItem))
        val work = workManager.enqueuedUniqueWork.single()
        assertThat(work.policy).isEqualTo(ExistingWorkPolicy.REPLACE)
        assertThat(shareIdsOf(work))
            .containsExactly("vaultA", "vaultB")
            .inOrder()
    }

    @Test
    fun `cancelAll cancels by user tag and clears everything`() = runTest {
        instance.cancelAll(userId)

        assertThat(workManager.cancelledTags).containsExactly(AttachmentDownloadWorker.userTag(userId))
        assertThat(attachmentRepository.getClearedAllAttachments()).containsExactly(userId)
        assertThat(workManager.enqueuedUniqueWork).isEmpty()
    }
}
