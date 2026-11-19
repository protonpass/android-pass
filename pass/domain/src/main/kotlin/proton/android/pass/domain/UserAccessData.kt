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

package proton.android.pass.domain

data class UserAccessData(
    val pendingInvites: Int,
    val waitingNewUserInvites: Int,
    val needsUpdate: Boolean,
    val protonMonitorEnabled: Boolean,
    val aliasMonitorEnabled: Boolean,
    val isSimpleLoginSyncEnabled: Boolean,
    val minVersionUpgrade: String?,
    val simpleLoginSyncDefaultShareId: String,
    val simpleLoginSyncPendingAliasCount: Int,
    val canManageSimpleLoginAliases: Boolean,
    val storageAllowed: Boolean,
    val storageUsed: Long,
    val storageQuota: Long,
    val storageMaxFileSize: Long,
    val folderAllowed: Boolean,
    val folderMaxCount: Int,
    val folderMaxChildren: Int,
    val folderMaxDepth: Int,
    val b2bUpsell: Boolean,
    val canManageSubscription: Boolean,
    val monitorInactive2FA: Boolean,
    val monitorDarkWeb: Boolean,
    val monitorCompromisedPasswords: Boolean,
    val monitorDeduplication: Boolean,
    val monitorReusedPasswords: Boolean,
    val monitorMaxCustomEmails: Int,
    val organizationPolicies: Boolean,
    val organizationActivityLog: Boolean,
    val organizationUserReports: Boolean?,
    val itemSharing: Boolean,
    val publicLinkCreationAllowed: Boolean,
    val customFields: Boolean,
    val creditCardType: Boolean,
    val itemHistory: Boolean,
    val folderSharing: Boolean
) {

    val customEmailLimit: CustomEmailLimit = CustomEmailLimit.fromBackendValue(monitorMaxCustomEmails)
}
