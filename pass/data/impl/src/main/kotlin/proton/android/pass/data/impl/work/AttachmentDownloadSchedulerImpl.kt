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
import androidx.work.WorkManager
import kotlinx.coroutines.flow.first
import proton.android.pass.data.api.repositories.AttachmentRepository
import proton.android.pass.data.api.repositories.ShareRepository
import proton.android.pass.data.api.usecases.attachments.AttachmentDownloadScheduler
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.ShareType
import proton.android.pass.domain.UserId
import proton.android.pass.domain.attachments.AttachmentId
import proton.android.pass.log.api.PassLogger
import proton.android.pass.preferences.UserPreferencesRepository
import proton.android.pass.preferences.value
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AttachmentDownloadSchedulerImpl @Inject constructor(
    private val workManager: WorkManager,
    private val shareRepository: ShareRepository,
    private val attachmentRepository: AttachmentRepository,
    private val preferencesRepository: UserPreferencesRepository
) : AttachmentDownloadScheduler {

    override suspend fun scheduleAll(userId: UserId, force: Boolean) {
        // KEEP for periodic/automatic schedules to avoid interrupting in-flight downloads.
        // REPLACE for user-initiated schedules (constraint changed, retry) that must
        // re-evaluate constraints immediately.
        val policy = if (force) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        enqueueUserWorker(userId, policy, includeFailed = force)
    }

    override suspend fun scheduleVault(userId: UserId, shareId: ShareId) {
        // The vault is already flagged as offline-enabled, so the user worker picks it up.
        // REPLACE because a running worker holds the previous list of shares.
        enqueueUserWorker(userId, ExistingWorkPolicy.REPLACE, includeFailed = false)
    }

    override suspend fun scheduleAttachment(
        userId: UserId,
        shareId: ShareId,
        itemId: ItemId,
        attachmentId: AttachmentId
    ) {
        val wifiOnly = isWifiOnly(userId)
        val request = AttachmentDownloadWorker.getRequestForAttachment(
            userId = userId,
            shareId = shareId,
            itemId = itemId,
            attachmentId = attachmentId,
            wifiOnly = wifiOnly
        )
        workManager.enqueueUniqueWork(
            AttachmentDownloadWorker.singleWorkName(userId, shareId, itemId, attachmentId),
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    override suspend fun cancelVault(userId: UserId, shareId: ShareId) {
        workManager.cancelUniqueWork(AttachmentDownloadWorker.userWorkName(userId))
        workManager.cancelAllWorkByTag(AttachmentDownloadWorker.shareTag(userId, shareId))
        attachmentRepository.clearDownloadedAttachments(userId, listOf(shareId))
        PassLogger.i(TAG, "Cancelled and cleaned attachment download")
        // The user worker covers every vault, so resume it for the shares that remain.
        enqueueUserWorker(userId, ExistingWorkPolicy.REPLACE, includeFailed = false)
    }

    override suspend fun cancelSharedItems(userId: UserId) {
        workManager.cancelUniqueWork(AttachmentDownloadWorker.userWorkName(userId))
        val allShareIds = shareRepository.observeOfflineEnabledShareIds(userId).first()
        val itemShareIds = shareRepository.filterShareIdsByType(
            userId,
            allShareIds.toSet(),
            ShareType.Item
        )
        itemShareIds.forEach { workManager.cancelAllWorkByTag(AttachmentDownloadWorker.shareTag(userId, it)) }
        attachmentRepository.clearDownloadedAttachments(userId, itemShareIds.toList())
        PassLogger.i(TAG, "Cancelled and cleaned shared items download workers")
        enqueueUserWorker(userId, ExistingWorkPolicy.REPLACE, includeFailed = false)
    }

    override suspend fun cancelAll(userId: UserId) {
        workManager.cancelAllWorkByTag(AttachmentDownloadWorker.userTag(userId))
        attachmentRepository.clearAllDownloadedAttachments(userId)
        PassLogger.i(TAG, "Cancelled and cleaned all attachment download workers")
    }

    /**
     * Enqueues a single worker per user that downloads every offline-enabled vault (and shared
     * items, when enabled) sequentially. Running one worker avoids concurrent writers on the
     * attachments directory tree and a foreground notification per vault.
     */
    private suspend fun enqueueUserWorker(
        userId: UserId,
        policy: ExistingWorkPolicy,
        includeFailed: Boolean
    ) {
        val allShareIds = shareRepository.observeOfflineEnabledShareIds(userId).first()
        if (allShareIds.isEmpty()) {
            PassLogger.i(TAG, "No offline-enabled shares, nothing to schedule")
            return
        }

        val itemShareIds = shareRepository.filterShareIdsByType(
            userId,
            allShareIds.toSet(),
            ShareType.Item
        )
        val sharedItemsEnabled = preferencesRepository
            .observeSharedItemsDownloadPref(userId)
            .first()
            .value()

        val shareIds = allShareIds.filter { it !in itemShareIds || sharedItemsEnabled }
        if (shareIds.isEmpty()) {
            PassLogger.i(TAG, "Only shared items are enabled but their download is off, nothing to schedule")
            return
        }

        val request = AttachmentDownloadWorker.getRequestFor(
            userId = userId,
            shareIds = shareIds,
            wifiOnly = isWifiOnly(userId),
            includeFailed = includeFailed
        )
        workManager.enqueueUniqueWork(AttachmentDownloadWorker.userWorkName(userId), policy, request)
        PassLogger.i(TAG, "Scheduled attachment download worker for ${shareIds.size} shares (policy=$policy)")
    }

    private suspend fun isWifiOnly(userId: UserId): Boolean = !preferencesRepository
        .observeAllowCellularDownloadPref(userId)
        .first()
        .value()

    private companion object {
        private const val TAG = "AttachmentDownloadSchedulerImpl"
    }
}
