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

package proton.android.pass.data.impl.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import me.proton.core.user.data.entity.UserEntity

@Entity(
    tableName = UserAccessDataEntity.TABLE,
    primaryKeys = [UserAccessDataEntity.Columns.USER_ID],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = [ExternalColumns.USER_ID],
            childColumns = [UserAccessDataEntity.Columns.USER_ID],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class UserAccessDataEntity(
    @ColumnInfo(name = Columns.USER_ID)
    val userId: String,
    @ColumnInfo(name = Columns.PENDING_INVITES)
    val pendingInvites: Int,
    @ColumnInfo(name = Columns.WAITING_NEW_USER_INVITES)
    val waitingNewUserInvites: Int,
    @ColumnInfo(name = Columns.MIN_VERSION_UPGRADE)
    val minVersionUpgrade: String?,
    @ColumnInfo(name = Columns.MONITOR_PROTON_ADDRESSES, defaultValue = "1")
    val protonMonitorEnabled: Boolean,
    @ColumnInfo(name = Columns.MONITOR_ALIAS_ADDRESSES, defaultValue = "1")
    val aliasMonitorEnabled: Boolean,
    @ColumnInfo(name = Columns.SIMPLE_LOGIN_SYNC_ENABLED, defaultValue = "0")
    val isSimpleLoginSyncEnabled: Boolean,
    @ColumnInfo(name = Columns.SIMPLE_LOGIN_SYNC_DEFAULT_SHARE_ID, defaultValue = "")
    val simpleLoginSyncDefaultShareId: String,
    @ColumnInfo(name = Columns.SIMPLE_LOGIN_SYNC_PENDING_ALIAS_COUNT, defaultValue = "0")
    val simpleLoginSyncPendingAliasCount: Int,
    @ColumnInfo(name = Columns.SIMPLE_LOGIN_SYNC_CAN_MANAGE_ALIAS, defaultValue = "0")
    val canManageSimpleLoginAliases: Boolean,
    @ColumnInfo(name = Columns.STORAGE_ALLOWED, defaultValue = "0")
    val storageAllowed: Boolean,
    @ColumnInfo(name = Columns.STORAGE_USED, defaultValue = "0")
    val storageUsed: Long,
    @ColumnInfo(name = Columns.STORAGE_QUOTA, defaultValue = "0")
    val storageQuota: Long,
    @ColumnInfo(name = Columns.STORAGE_MAX_FILE_SIZE, defaultValue = "0")
    val storageMaxFileSize: Long,
    @ColumnInfo(name = Columns.FOLDER_ALLOWED, defaultValue = "0")
    val folderAllowed: Boolean,
    @ColumnInfo(name = Columns.FOLDER_MAX_COUNT)
    val folderMaxCount: Int?,
    @ColumnInfo(name = Columns.FOLDER_MAX_CHILDREN)
    val folderMaxChildren: Int?,
    @ColumnInfo(name = Columns.FOLDER_MAX_DEPTH)
    val folderMaxDepth: Int?,
    @ColumnInfo(name = Columns.B2B_UPSELL, defaultValue = "0")
    val b2bUpsell: Boolean,
    @ColumnInfo(name = Columns.CAN_MANAGE_SUBSCRIPTION, defaultValue = "0")
    val canManageSubscription: Boolean,
    @ColumnInfo(name = Columns.MONITOR_INACTIVE_2FA, defaultValue = "1")
    val monitorInactive2FA: Boolean,
    @ColumnInfo(name = Columns.MONITOR_DARK_WEB, defaultValue = "1")
    val monitorDarkWeb: Boolean,
    @ColumnInfo(name = Columns.MONITOR_COMPROMISED_PASSWORDS, defaultValue = "1")
    val monitorCompromisedPasswords: Boolean,
    @ColumnInfo(name = Columns.MONITOR_DEDUPLICATION, defaultValue = "1")
    val monitorDeduplication: Boolean,
    @ColumnInfo(name = Columns.MONITOR_REUSED_PASSWORDS, defaultValue = "1")
    val monitorReusedPasswords: Boolean,
    @ColumnInfo(name = Columns.MONITOR_MAX_CUSTOM_EMAILS, defaultValue = "0")
    val monitorMaxCustomEmails: Int,
    @ColumnInfo(name = Columns.ORGANIZATION_POLICIES, defaultValue = "0")
    val organizationPolicies: Boolean,
    @ColumnInfo(name = Columns.ORGANIZATION_ACTIVITY_LOG, defaultValue = "0")
    val organizationActivityLog: Boolean,
    @ColumnInfo(name = Columns.ORGANIZATION_USER_REPORTS)
    val organizationUserReports: Boolean?,
    @ColumnInfo(name = Columns.ITEM_SHARING, defaultValue = "1")
    val itemSharing: Boolean,
    @ColumnInfo(name = Columns.PUBLIC_LINK_CREATION_ALLOWED, defaultValue = "1")
    val publicLinkCreationAllowed: Boolean,
    @ColumnInfo(name = Columns.CUSTOM_FIELDS, defaultValue = "1")
    val customFields: Boolean,
    @ColumnInfo(name = Columns.CREDIT_CARD_TYPE, defaultValue = "1")
    val creditCardType: Boolean,
    @ColumnInfo(name = Columns.ITEM_HISTORY, defaultValue = "1")
    val itemHistory: Boolean,
    @ColumnInfo(name = Columns.FOLDER_SHARING, defaultValue = "1")
    val folderSharing: Boolean
) {
    object Columns {
        const val USER_ID = "user_id"
        const val PENDING_INVITES = "pending_invites"
        const val WAITING_NEW_USER_INVITES = "waiting_new_user_invites"
        const val MIN_VERSION_UPGRADE = "min_version_upgrade"
        const val MONITOR_PROTON_ADDRESSES = "monitor_proton_addresses"
        const val MONITOR_ALIAS_ADDRESSES = "monitor_alias_addresses"
        const val SIMPLE_LOGIN_SYNC_ENABLED = "simple_login_sync_enabled"
        const val SIMPLE_LOGIN_SYNC_DEFAULT_SHARE_ID = "simple_login_sync_default_share_id"
        const val SIMPLE_LOGIN_SYNC_PENDING_ALIAS_COUNT = "simple_login_sync_pending_alias_count"
        const val SIMPLE_LOGIN_SYNC_CAN_MANAGE_ALIAS = "simple_login_sync_can_manage_alias"
        const val STORAGE_ALLOWED = "storage_allowed"
        const val STORAGE_USED = "storage_used"
        const val STORAGE_QUOTA = "storage_quota"
        const val STORAGE_MAX_FILE_SIZE = "storage_max_file_size"
        const val FOLDER_ALLOWED = "folder_allowed"
        const val FOLDER_MAX_COUNT = "folder_max_count"
        const val FOLDER_MAX_CHILDREN = "folder_max_children"
        const val FOLDER_MAX_DEPTH = "folder_max_depth"
        const val B2B_UPSELL = "b2b_upsell"
        const val CAN_MANAGE_SUBSCRIPTION = "can_manage_subscription"
        const val MONITOR_INACTIVE_2FA = "monitor_inactive_2fa"
        const val MONITOR_DARK_WEB = "monitor_dark_web"
        const val MONITOR_COMPROMISED_PASSWORDS = "monitor_compromised_passwords"
        const val MONITOR_DEDUPLICATION = "monitor_deduplication"
        const val MONITOR_REUSED_PASSWORDS = "monitor_reused_passwords"
        const val MONITOR_MAX_CUSTOM_EMAILS = "monitor_max_custom_emails"
        const val ORGANIZATION_POLICIES = "organization_policies"
        const val ORGANIZATION_ACTIVITY_LOG = "organization_activity_log"
        const val ORGANIZATION_USER_REPORTS = "organization_user_reports"
        const val ITEM_SHARING = "item_sharing"
        const val PUBLIC_LINK_CREATION_ALLOWED = "public_link_creation_allowed"
        const val CUSTOM_FIELDS = "custom_fields"
        const val CREDIT_CARD_TYPE = "credit_card_type"
        const val ITEM_HISTORY = "item_history"
        const val FOLDER_SHARING = "folder_sharing"
    }

    companion object {
        const val TABLE = "UserAccessDataEntity"
    }
}
