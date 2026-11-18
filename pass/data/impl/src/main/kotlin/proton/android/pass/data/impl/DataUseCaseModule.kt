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

package proton.android.pass.data.impl

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import proton.android.pass.data.api.url.HostParser
import proton.android.pass.data.api.usecases.AcceptInvite
import proton.android.pass.data.api.usecases.BatchChangeShareVisibility
import proton.android.pass.data.api.usecases.CheckFreeUserLimit
import proton.android.pass.data.api.usecases.GetExploreTabExperimentVariant
import proton.android.pass.data.api.usecases.GetFreeUserCount
import proton.android.pass.data.api.usecases.IsSecurityKeysEnabled
import proton.android.pass.data.api.usecases.ObserveSecurityKeys
import proton.android.pass.data.api.usecases.SignOutAccount
import proton.android.pass.data.api.usecases.compromisedpassword.ObserveCompromisedPasswords
import proton.android.pass.data.api.usecases.compromisedpassword.RefreshCompromisedPasswords
import proton.android.pass.data.api.usecases.CanDisplayTotp
import proton.android.pass.data.impl.usecases.CheckFreeUserLimitImpl
import proton.android.pass.data.impl.usecases.GetExploreTabExperimentVariantImpl
import proton.android.pass.data.impl.usecases.GetFreeUserCountImpl
import proton.android.pass.data.impl.usecases.IsSecurityKeysEnabledImpl
import proton.android.pass.data.impl.usecases.ObserveSecurityKeysImpl
import proton.android.pass.data.impl.usecases.SignOutAccountImpl
import proton.android.pass.data.impl.usecases.compromisedpassword.ObserveCompromisedPasswordsImpl
import proton.android.pass.data.impl.usecases.compromisedpassword.RefreshCompromisedPasswordsImpl
import proton.android.pass.data.api.usecases.CanPerformPaidAction
import proton.android.pass.data.api.usecases.CancelShareInvite
import proton.android.pass.data.api.usecases.ChangeAliasStatus
import proton.android.pass.data.api.usecases.CheckCanAddressesBeInvited
import proton.android.pass.data.api.usecases.CheckIfAttachmentExists
import proton.android.pass.data.api.usecases.CheckIfItemExists
import proton.android.pass.data.api.usecases.CheckIfShareExists
import proton.android.pass.data.api.usecases.CheckIfUserExists
import proton.android.pass.data.api.usecases.CheckMasterPassword
import proton.android.pass.data.api.usecases.CheckPin
import proton.android.pass.data.api.usecases.ClearPin
import proton.android.pass.data.api.usecases.ClearTrash
import proton.android.pass.data.api.usecases.ClearUserData
import proton.android.pass.data.api.usecases.ClearUserSyncState
import proton.android.pass.data.api.usecases.ConfirmNewUserInvite
import proton.android.pass.data.api.usecases.CreateAlias
import proton.android.pass.data.api.usecases.CreateItem
import proton.android.pass.data.api.usecases.CreateLoginAndAlias
import proton.android.pass.data.api.usecases.CreatePin
import proton.android.pass.data.api.usecases.CreateVault
import proton.android.pass.data.api.usecases.DeleteItems
import proton.android.pass.data.api.usecases.DeleteVault
import proton.android.pass.data.api.usecases.GetAllKeysByAddress
import proton.android.pass.data.api.usecases.GetDefaultBrowser
import proton.android.pass.data.api.usecases.GetInviteUserMode
import proton.android.pass.data.api.usecases.GetItemActions
import proton.android.pass.data.api.usecases.GetItemByAliasEmail
import proton.android.pass.data.api.usecases.GetItemById
import proton.android.pass.data.api.usecases.GetItemsBySearchResult
import proton.android.pass.data.api.usecases.DisableAccount
import proton.android.pass.data.api.usecases.GetPrimaryAccount
import proton.android.pass.data.api.usecases.GetSessionId
import proton.android.pass.data.api.usecases.ObservePrimaryAccount
import proton.android.pass.data.api.usecases.ObservePrimaryUserId
import proton.android.pass.data.api.usecases.ObserveUser
import proton.android.pass.data.api.usecases.GetPrimaryUserId
import proton.android.pass.data.api.usecases.GetReadyAccounts
import proton.android.pass.data.api.usecases.GetUser
import proton.android.pass.data.api.usecases.HasActiveAccount
import proton.android.pass.data.api.usecases.SetAsPrimary
import proton.android.pass.data.api.usecases.popularservices.GetPopularServices
import proton.android.pass.data.api.usecases.GetPublicSuffixList
import proton.android.pass.data.api.usecases.GetShareById
import proton.android.pass.data.api.usecases.GetSuggestedAutofillItems
import proton.android.pass.data.api.usecases.GetUserPlan
import proton.android.pass.data.api.usecases.GetVaultByShareId
import proton.android.pass.data.api.usecases.GetVaultMembers
import proton.android.pass.data.api.usecases.GetVaultWithItemCountById
import proton.android.pass.data.api.usecases.InitialWorkerLauncher
import proton.android.pass.data.api.usecases.InviteToVault
import proton.android.pass.data.api.usecases.LeaveShare
import proton.android.pass.data.api.usecases.MigrateItems
import proton.android.pass.data.api.usecases.MigrateVault
import proton.android.pass.data.api.usecases.ObserveAccountStateChanges
import proton.android.pass.data.api.usecases.ObserveAccounts
import proton.android.pass.data.api.usecases.ObserveReadyAccounts
import proton.android.pass.data.api.usecases.ObserveRemovedAccounts
import proton.android.pass.data.api.usecases.ObserveAliasDetails
import proton.android.pass.data.api.usecases.ObserveAliasOptions
import proton.android.pass.data.api.usecases.ObserveAllShares
import proton.android.pass.data.api.usecases.ObserveAppNeedsUpdate
import proton.android.pass.data.api.usecases.ObserveConfirmedInviteToken
import proton.android.pass.data.api.usecases.ObserveCurrentUser
import proton.android.pass.data.api.usecases.ObserveCurrentUserSettings
import proton.android.pass.data.api.usecases.ObserveEncryptedItems
import proton.android.pass.data.api.usecases.ObserveEncryptedItemsPaging
import proton.android.pass.data.api.usecases.folders.CreateFolder
import proton.android.pass.data.api.usecases.folders.DeleteFolders
import proton.android.pass.data.api.usecases.folders.DissolveFolder
import proton.android.pass.data.api.usecases.folders.DeleteFoldersLocally
import proton.android.pass.data.api.usecases.folders.GetFolder
import proton.android.pass.data.api.usecases.folders.GetFolderHierarchy
import proton.android.pass.data.api.usecases.folders.MoveAllItemsInFolder
import proton.android.pass.data.api.usecases.folders.MoveFolder
import proton.android.pass.data.api.usecases.folders.MoveItemsInsideShare
import proton.android.pass.data.api.usecases.folders.ObserveFolder
import proton.android.pass.data.api.usecases.folders.ObserveFolderItemCount
import proton.android.pass.data.api.usecases.folders.ObserveFolderItemCounts
import proton.android.pass.data.api.usecases.folders.ObserveFolderLimits
import proton.android.pass.data.api.usecases.folders.ObserveFoldersByParentId
import proton.android.pass.data.api.usecases.folders.HasAnyFolders
import proton.android.pass.data.api.usecases.folders.RefreshFolders
import proton.android.pass.data.api.usecases.folders.UpdateFolder
import proton.android.pass.data.api.usecases.ObserveGlobalMonitorState
import proton.android.pass.data.api.usecases.ObserveGroupMembersByGroup
import proton.android.pass.data.api.usecases.ObserveIndexingStatus
import proton.android.pass.data.api.usecases.ObserveItemTypeCounts
import proton.android.pass.data.api.usecases.ObserveInviteRecommendations
import proton.android.pass.data.api.usecases.ObserveInvites
import proton.android.pass.data.api.usecases.ObserveShouldShowExploreTab
import proton.android.pass.data.api.usecases.ObserveItemById
import proton.android.pass.data.api.usecases.ObserveItemCount
import proton.android.pass.data.api.usecases.ObserveItems
import proton.android.pass.data.api.usecases.ObserveItemsPaging
import proton.android.pass.data.api.usecases.ObserveLoginTotpEntries
import proton.android.pass.data.api.usecases.ObserveMFACount
import proton.android.pass.data.api.usecases.ObservePagedItems
import proton.android.pass.data.api.usecases.ObservePagedItemsAndFolders
import proton.android.pass.data.api.usecases.ObservePinnedItemCount
import proton.android.pass.data.api.usecases.ObservePinnedItems
import proton.android.pass.data.api.usecases.ObserveUpgradeInfo
import proton.android.pass.data.api.usecases.ObserveUserAccessData
import proton.android.pass.data.api.usecases.ObserveUserEmail
import proton.android.pass.data.api.usecases.ObserveVaultCount
import proton.android.pass.data.api.usecases.ObserveVaultWithItemCountById
import proton.android.pass.data.api.usecases.ObserveVaults
import proton.android.pass.data.api.usecases.ObserveVaultsWithItemCount
import proton.android.pass.data.api.usecases.PerformSync
import proton.android.pass.data.api.usecases.PinItem
import proton.android.pass.data.api.usecases.PinItems
import proton.android.pass.data.api.usecases.PromoteNewInviteToInvite
import proton.android.pass.data.api.usecases.ReconcileAppLock
import proton.android.pass.data.api.usecases.RefreshAliasSlNotes
import proton.android.pass.data.api.usecases.RefreshBreaches
import proton.android.pass.data.api.usecases.RefreshContent
import proton.android.pass.data.api.usecases.RefreshGroupInvites
import proton.android.pass.data.api.usecases.RefreshSharesAndEnqueueSync
import proton.android.pass.data.api.usecases.RefreshUserAccess
import proton.android.pass.data.api.usecases.RefreshUserInvites
import proton.android.pass.data.api.usecases.RejectInvite
import proton.android.pass.data.api.usecases.RemoveShareMember
import proton.android.pass.data.api.usecases.RequestImage
import proton.android.pass.data.api.usecases.ResendShareInvite
import proton.android.pass.data.api.usecases.ResetAppToDefaults
import proton.android.pass.data.api.usecases.RestoreAllItems
import proton.android.pass.data.api.usecases.RestoreItems
import proton.android.pass.data.api.usecases.SeedAppLockStore
import proton.android.pass.data.api.usecases.SetAppLockTime
import proton.android.pass.data.api.usecases.SetAppLockType
import proton.android.pass.data.api.usecases.SetPasswordOnlyLock
import proton.android.pass.data.api.usecases.SyncUserEvents
import proton.android.pass.data.api.usecases.TransferVaultOwnership
import proton.android.pass.data.api.usecases.TrashItems
import proton.android.pass.data.api.usecases.UnpinItem
import proton.android.pass.data.api.usecases.UnpinItems
import proton.android.pass.data.api.usecases.UpdateAlias
import proton.android.pass.data.api.usecases.UpdateAliasName
import proton.android.pass.data.api.usecases.UpdateAutofillItem
import proton.android.pass.data.api.usecases.UpdateItem
import proton.android.pass.data.api.usecases.UpdateVault
import proton.android.pass.data.api.usecases.aliascontact.CreateAliasContact
import proton.android.pass.data.api.usecases.aliascontact.DeleteAliasContact
import proton.android.pass.data.api.usecases.aliascontact.ObserveAliasContact
import proton.android.pass.data.api.usecases.aliascontact.ObserveAliasContacts
import proton.android.pass.data.api.usecases.aliascontact.UpdateBlockedAliasContact
import proton.android.pass.data.api.usecases.attachments.CheckIfAttachmentExistsLocally
import proton.android.pass.data.api.usecases.attachments.ClearAttachments
import proton.android.pass.data.api.usecases.attachments.AttachmentDownloadScheduler
import proton.android.pass.data.api.usecases.attachments.DownloadAllAttachments
import proton.android.pass.data.api.usecases.attachments.DownloadAttachment
import proton.android.pass.data.api.usecases.attachments.DownloadSingleAttachment
import proton.android.pass.data.api.usecases.attachments.GetAttachment
import proton.android.pass.data.api.usecases.attachments.LinkAttachmentsToItem
import proton.android.pass.data.api.usecases.attachments.ObserveAllItemRevisionAttachments
import proton.android.pass.data.api.usecases.attachments.ObserveAttachmentDownloadProgress
import proton.android.pass.data.api.usecases.attachments.ObserveItemAttachments
import proton.android.pass.data.api.usecases.attachments.ObserveUpdateItemAttachments
import proton.android.pass.data.api.usecases.attachments.RemoveDraftAttachment
import proton.android.pass.data.api.usecases.attachments.RenameAttachments
import proton.android.pass.data.api.usecases.attachments.RenameDraftAttachment
import proton.android.pass.data.api.usecases.attachments.RestoreAttachments
import proton.android.pass.data.api.usecases.attachments.SetAttachmentToBeRenamed
import proton.android.pass.data.api.usecases.attachments.SetAttachmentToBeUnlinked
import proton.android.pass.data.api.usecases.attachments.EnableAllOfflineAttachments
import proton.android.pass.data.api.usecases.attachments.ObserveOfflineEnabledShareIds
import proton.android.pass.data.api.usecases.attachments.SetSharedItemsOfflineAttachments
import proton.android.pass.data.api.usecases.attachments.GetVaultUsage
import proton.android.pass.data.api.usecases.attachments.ObserveActiveAttachments
import proton.android.pass.data.api.usecases.attachments.RefreshAttachmentsForItems
import proton.android.pass.data.api.usecases.attachments.SetVaultOfflineAttachments
import proton.android.pass.data.api.usecases.attachments.UpdateAttachmentDownloadStatus
import proton.android.pass.data.api.usecases.attachments.UploadAttachment
import proton.android.pass.data.api.usecases.breach.AddBreachCustomEmail
import proton.android.pass.data.api.usecases.breach.MarkEmailBreachAsResolved
import proton.android.pass.data.api.usecases.breach.ObserveAllBreachByUserId
import proton.android.pass.data.api.usecases.breach.ObserveBreachAliasEmails
import proton.android.pass.data.api.usecases.breach.ObserveHasBreaches
import proton.android.pass.data.api.usecases.breach.ObserveBreachCustomEmails
import proton.android.pass.data.api.usecases.breach.ObserveBreachEmailReport
import proton.android.pass.data.api.usecases.breach.ObserveBreachProtonEmails
import proton.android.pass.data.api.usecases.breach.ObserveBreachesForAliasEmail
import proton.android.pass.data.api.usecases.breach.ObserveBreachesForCustomEmail
import proton.android.pass.data.api.usecases.breach.ObserveBreachesForEmail
import proton.android.pass.data.api.usecases.breach.ObserveBreachesForProtonEmail
import proton.android.pass.data.api.usecases.breach.ObserveCustomEmailSuggestions
import proton.android.pass.data.api.usecases.breach.RemoveCustomEmail
import proton.android.pass.data.api.usecases.breach.ResendVerificationCode
import proton.android.pass.data.api.usecases.breach.SendUserMonitorCredentialsReport
import proton.android.pass.data.api.usecases.breach.UpdateGlobalAliasAddressesMonitorState
import proton.android.pass.data.api.usecases.breach.UpdateGlobalProtonAddressesMonitorState
import proton.android.pass.data.api.usecases.breach.UpdateProtonAddressMonitorState
import proton.android.pass.data.api.usecases.breach.VerifyBreachCustomEmail
import proton.android.pass.data.api.usecases.capabilities.CanCreateItemInVault
import proton.android.pass.data.api.usecases.capabilities.CanCreateFolder
import proton.android.pass.data.api.usecases.capabilities.CanCreateItemsInFolder
import proton.android.pass.data.api.usecases.capabilities.CanCreateAlias
import proton.android.pass.data.api.usecases.capabilities.CanCreateSecureLink
import proton.android.pass.data.api.usecases.capabilities.CanCreateDefaultVault
import proton.android.pass.data.api.usecases.capabilities.CanCreateVault
import proton.android.pass.data.api.usecases.capabilities.DecideDefaultVaultCreation
import proton.android.pass.data.api.usecases.capabilities.CanManageVaultAccess
import proton.android.pass.data.api.usecases.capabilities.CanMigrateVault
import proton.android.pass.data.api.usecases.capabilities.CanOrganiseVaults
import proton.android.pass.data.api.usecases.capabilities.CanShareShare
import proton.android.pass.data.api.usecases.credentials.passkeys.GetPasskeyCredentialItems
import proton.android.pass.data.api.usecases.credentials.passwords.GetPasswordCredentialItems
import proton.android.pass.data.api.usecases.defaultvault.ObserveDefaultVault
import proton.android.pass.data.api.usecases.defaultvault.SetDefaultVault
import proton.android.pass.data.api.usecases.extrapassword.AuthWithExtraPassword
import proton.android.pass.data.api.usecases.extrapassword.AuthWithExtraPasswordListener
import proton.android.pass.data.api.usecases.extrapassword.CheckLocalExtraPassword
import proton.android.pass.data.api.usecases.extrapassword.HasExtraPassword
import proton.android.pass.data.api.usecases.extrapassword.RemoveExtraPassword
import proton.android.pass.data.api.usecases.extrapassword.SetupExtraPassword
import proton.android.pass.data.api.usecases.inappmessages.ChangeInAppMessageStatus
import proton.android.pass.data.api.usecases.inappmessages.ObserveDeliverableBannerInAppMessages
import proton.android.pass.data.api.usecases.inappmessages.ObserveDeliverableMinimizedPromoInAppMessages
import proton.android.pass.data.api.usecases.inappmessages.ObserveDeliverableModalInAppMessages
import proton.android.pass.data.api.usecases.inappmessages.ObserveDeliverablePromoInAppMessages
import proton.android.pass.data.api.usecases.inappmessages.ObserveInAppMessage
import proton.android.pass.data.api.usecases.invites.InviteToItem
import proton.android.pass.data.api.usecases.invites.ObserveInvite
import proton.android.pass.data.api.usecases.items.GetItemCategory
import proton.android.pass.data.api.usecases.items.GetItemOptions
import proton.android.pass.data.api.usecases.items.GetMigrationItemsSelection
import proton.android.pass.data.api.usecases.items.ObserveCanCreateItems
import proton.android.pass.data.api.usecases.items.ObserveEncryptedSharedItems
import proton.android.pass.data.api.usecases.items.ObserveEncryptedSharedItemsPaging
import proton.android.pass.data.api.usecases.items.ObserveItemRevisions
import proton.android.pass.data.api.usecases.items.ObserveMonitoredItems
import proton.android.pass.data.api.usecases.items.ObserveSharedItemCountSummary
import proton.android.pass.data.api.usecases.items.OpenItemRevision
import proton.android.pass.data.api.usecases.items.ResetItemHistory
import proton.android.pass.data.api.usecases.items.RestoreItemRevision
import proton.android.pass.data.api.usecases.items.UpdateItemFlag
import proton.android.pass.data.api.usecases.organization.ObserveAnyAccountHasEnforcedLock
import proton.android.pass.data.api.usecases.organization.ObserveOrganizationPasswordPolicy
import proton.android.pass.data.api.usecases.organization.ObserveOrganizationSettings
import proton.android.pass.data.api.usecases.organization.ObserveOrganizationSharingPolicy
import proton.android.pass.data.api.usecases.organization.ObserveOrganizationVaultsPolicy
import proton.android.pass.data.api.usecases.organization.RefreshOrganizationSettings
import proton.android.pass.data.api.usecases.passkeys.GetPasskeyById
import proton.android.pass.data.api.usecases.passkeys.GetPasskeysForDomain
import proton.android.pass.data.api.usecases.passkeys.ObserveItemsWithPasskeys
import proton.android.pass.data.api.usecases.passkeys.StorePasskey
import proton.android.pass.data.api.usecases.passwordHistoryEntry.AddOnePasswordHistoryEntryToUser
import proton.android.pass.data.api.usecases.passwordHistoryEntry.DeleteOldPasswordHistoryEntry
import proton.android.pass.data.api.usecases.passwordHistoryEntry.DeleteOnePasswordHistoryEntryForUser
import proton.android.pass.data.api.usecases.passwordHistoryEntry.DeletePasswordHistoryEntryForUser
import proton.android.pass.data.api.usecases.passwordHistoryEntry.GetPasswordHistoryEntryForUser
import proton.android.pass.data.api.usecases.passwordHistoryEntry.ObservePasswordHistoryEntryForUser
import proton.android.pass.data.api.usecases.passwords.ObservePasswordConfig
import proton.android.pass.data.api.usecases.passwords.UpdatePasswordConfig
import proton.android.pass.data.api.usecases.usernames.ObserveUsernameConfig
import proton.android.pass.data.api.usecases.usernames.UpdateUsernameConfig
import proton.android.pass.data.api.usecases.plan.ObservePlansWithPrice
import proton.android.pass.data.api.usecases.report.SendReport
import proton.android.pass.data.api.usecases.searchentry.AddSearchEntry
import proton.android.pass.data.api.usecases.searchentry.DeleteAllSearchEntry
import proton.android.pass.data.api.usecases.searchentry.DeleteSearchEntry
import proton.android.pass.data.api.usecases.searchentry.ObserveRecentSearchItems
import proton.android.pass.data.api.usecases.searchentry.ObserveSearchEntry
import proton.android.pass.data.api.usecases.securelink.DeleteInactiveSecureLinks
import proton.android.pass.data.api.usecases.securelink.DeleteSecureLink
import proton.android.pass.data.api.usecases.securelink.GenerateSecureLink
import proton.android.pass.data.api.usecases.securelink.ObserveActiveSecureLinks
import proton.android.pass.data.api.usecases.securelink.ObserveHasAssociatedSecureLinks
import proton.android.pass.data.api.usecases.securelink.ObserveInactiveSecureLinks
import proton.android.pass.data.api.usecases.securelink.ObserveSecureLink
import proton.android.pass.data.api.usecases.securelink.ObserveSecureLinks
import proton.android.pass.data.api.usecases.securelink.ObserveSecureLinksCount
import proton.android.pass.data.api.usecases.shares.ObserveAutofillShares
import proton.android.pass.data.api.usecases.shares.ObserveHasShares
import proton.android.pass.data.api.usecases.shares.ObserveShare
import proton.android.pass.data.api.usecases.shares.ObserveShareItemMembers
import proton.android.pass.data.api.usecases.shares.ObserveShareItemsCount
import proton.android.pass.data.api.usecases.shares.ObserveSharePendingInvites
import proton.android.pass.data.api.usecases.shares.ObserveSharesByType
import proton.android.pass.data.api.usecases.shares.ObserveSharesItemsCount
import proton.android.pass.data.api.usecases.shares.UpdateShareMemberRole
import proton.android.pass.data.api.usecases.simplelogin.CancelSimpleLoginAliasMailboxChange
import proton.android.pass.data.api.usecases.simplelogin.ChangeSimpleLoginAliasMailbox
import proton.android.pass.data.api.usecases.simplelogin.CreateSimpleLoginAliasMailbox
import proton.android.pass.data.api.usecases.simplelogin.DeleteSimpleLoginAliasMailbox
import proton.android.pass.data.api.usecases.simplelogin.DisableSimpleLoginSyncPreference
import proton.android.pass.data.api.usecases.simplelogin.EnableSimpleLoginSync
import proton.android.pass.data.api.usecases.simplelogin.ObserveSimpleLoginAliasDomains
import proton.android.pass.data.api.usecases.simplelogin.ObserveSimpleLoginAliasMailbox
import proton.android.pass.data.api.usecases.simplelogin.ObserveSimpleLoginAliasMailboxes
import proton.android.pass.data.api.usecases.simplelogin.ObserveSimpleLoginAliasSettings
import proton.android.pass.data.api.usecases.simplelogin.ObserveSimpleLoginSyncStatus
import proton.android.pass.data.api.usecases.simplelogin.ResendSimpleLoginAliasMailboxVerificationCode
import proton.android.pass.data.api.usecases.simplelogin.SyncSimpleLoginPendingAliases
import proton.android.pass.data.api.usecases.simplelogin.UpdateSimpleLoginAliasDomain
import proton.android.pass.data.api.usecases.simplelogin.UpdateSimpleLoginAliasMailbox
import proton.android.pass.data.api.usecases.simplelogin.VerifySimpleLoginAliasMailbox
import proton.android.pass.data.api.usecases.sync.CheckFolderForceSync
import proton.android.pass.data.api.usecases.sync.ForceSyncItems
import proton.android.pass.data.api.usecases.sync.MarkFolderForceSyncCompleted
import proton.android.pass.data.api.usecases.tooltips.DisableTooltip
import proton.android.pass.data.api.usecases.tooltips.ObserveTooltipEnabled
import proton.android.pass.data.api.usecases.VerifyDigitalAssetLinksForCredentialSharing
import proton.android.pass.data.api.usecases.vaults.ObserveVaultsGroupedByShareId
import proton.android.pass.data.api.usecases.vaults.ObserveVaultsGroupedByVisibility
import proton.android.pass.data.impl.autofill.SuggestionItemFilterer
import proton.android.pass.data.impl.autofill.SuggestionItemFiltererImpl
import proton.android.pass.data.impl.autofill.SuggestionSorter
import proton.android.pass.data.impl.autofill.SuggestionSorterImpl
import proton.android.pass.data.impl.url.HostParserImpl
import proton.android.pass.data.impl.usecases.AcceptInviteImpl
import proton.android.pass.data.impl.usecases.BatchChangeShareVisibilityImpl
import proton.android.pass.data.impl.usecases.CanDisplayTotpImpl
import proton.android.pass.data.impl.usecases.CanPerformPaidActionImpl
import proton.android.pass.data.impl.usecases.CancelShareInviteImpl
import proton.android.pass.data.impl.usecases.ChangeAliasStatusImpl
import proton.android.pass.data.impl.usecases.CheckCanAddressesBeInvitedImpl
import proton.android.pass.data.impl.usecases.CheckIfAttachmentExistsImpl
import proton.android.pass.data.impl.usecases.CheckIfItemExistsImpl
import proton.android.pass.data.impl.usecases.CheckIfShareExistsImpl
import proton.android.pass.data.impl.usecases.CheckIfUserExistsImpl
import proton.android.pass.data.impl.usecases.CheckMasterPasswordImpl
import proton.android.pass.data.impl.usecases.CheckPinImpl
import proton.android.pass.data.impl.usecases.ClearPinImpl
import proton.android.pass.data.impl.usecases.ClearTrashImpl
import proton.android.pass.data.impl.usecases.ClearUserDataImpl
import proton.android.pass.data.impl.usecases.ClearUserSyncStateImpl
import proton.android.pass.data.impl.usecases.ConfirmNewUserInviteImpl
import proton.android.pass.data.impl.usecases.CreateAliasImpl
import proton.android.pass.data.impl.usecases.CreateItemImpl
import proton.android.pass.data.impl.usecases.CreateLoginAndAliasImpl
import proton.android.pass.data.impl.usecases.CreatePinImpl
import proton.android.pass.data.impl.usecases.CreateVaultImpl
import proton.android.pass.data.impl.usecases.DeleteItemsImpl
import proton.android.pass.data.impl.usecases.DefaultVaultContentProvider
import proton.android.pass.data.impl.usecases.DefaultVaultContentProviderImpl
import proton.android.pass.data.impl.usecases.DeleteVaultImpl
import proton.android.pass.data.impl.usecases.GetAllKeysByAddressImpl
import proton.android.pass.data.impl.usecases.GetDefaultBrowserImpl
import proton.android.pass.data.impl.usecases.GetInviteUserModeImpl
import proton.android.pass.data.impl.usecases.GetItemActionsImpl
import proton.android.pass.data.impl.usecases.GetItemByAliasEmailImpl
import proton.android.pass.data.impl.usecases.GetItemByIdImpl
import proton.android.pass.data.impl.usecases.GetItemsBySearchResultImpl
import proton.android.pass.data.impl.usecases.DisableAccountImpl
import proton.android.pass.data.impl.usecases.GetPrimaryAccountImpl
import proton.android.pass.data.impl.usecases.GetSessionIdImpl
import proton.android.pass.data.impl.usecases.ObservePrimaryAccountImpl
import proton.android.pass.data.impl.usecases.ObservePrimaryUserIdImpl
import proton.android.pass.data.impl.usecases.ObserveUserImpl
import proton.android.pass.data.impl.usecases.GetPrimaryUserIdImpl
import proton.android.pass.data.impl.usecases.GetReadyAccountsImpl
import proton.android.pass.data.impl.usecases.GetUserImpl
import proton.android.pass.data.impl.usecases.HasActiveAccountImpl
import proton.android.pass.data.impl.usecases.SetAsPrimaryImpl
import proton.android.pass.data.impl.usecases.popularservices.GetPopularServicesImpl
import proton.android.pass.data.impl.usecases.GetPublicSuffixListImpl
import proton.android.pass.data.impl.usecases.GetShareByIdImpl
import proton.android.pass.data.impl.usecases.GetSuggestedAutofillItemsImpl
import proton.android.pass.data.impl.usecases.GetUserPlanImpl
import proton.android.pass.data.impl.usecases.GetVaultByShareIdImpl
import proton.android.pass.data.impl.usecases.GetVaultMembersImpl
import proton.android.pass.data.impl.usecases.GetVaultWithItemCountByIdImpl
import proton.android.pass.data.impl.usecases.InitialWorkerLauncherImpl
import proton.android.pass.data.impl.usecases.InviteToVaultImpl
import proton.android.pass.data.impl.usecases.LeaveShareImpl
import proton.android.pass.data.impl.usecases.MigrateItemsImpl
import proton.android.pass.data.impl.usecases.MigrateVaultImpl
import proton.android.pass.data.impl.usecases.ObserveAccountStateChangesImpl
import proton.android.pass.data.impl.usecases.ObserveAccountsImpl
import proton.android.pass.data.impl.usecases.ObserveReadyAccountsImpl
import proton.android.pass.data.impl.usecases.ObserveRemovedAccountsImpl
import proton.android.pass.data.impl.usecases.ObserveAliasDetailsImpl
import proton.android.pass.data.impl.usecases.ObserveAliasOptionsImpl
import proton.android.pass.data.impl.usecases.ObserveAllSharesImpl
import proton.android.pass.data.impl.usecases.ObserveAppNeedsUpdateImpl
import proton.android.pass.data.impl.usecases.ObserveConfirmedInviteTokenImpl
import proton.android.pass.data.impl.usecases.ObserveCurrentUserImpl
import proton.android.pass.data.impl.usecases.ObserveCurrentUserSettingsImpl
import proton.android.pass.data.impl.usecases.ObserveDefaultVaultImpl
import proton.android.pass.data.impl.usecases.ObserveEncryptedItemsImpl
import proton.android.pass.data.impl.usecases.ObserveEncryptedItemsPagingImpl
import proton.android.pass.data.impl.usecases.folders.CreateFolderImpl
import proton.android.pass.data.impl.usecases.folders.DeleteFoldersImpl
import proton.android.pass.data.impl.usecases.folders.DissolveFolderImpl
import proton.android.pass.data.impl.usecases.folders.DeleteFoldersLocallyImpl
import proton.android.pass.data.impl.usecases.folders.MoveAllItemsInFolderImpl
import proton.android.pass.data.impl.usecases.folders.GetFolderImpl
import proton.android.pass.data.impl.usecases.folders.GetFolderHierarchyImpl
import proton.android.pass.data.impl.usecases.folders.MoveFolderImpl
import proton.android.pass.data.impl.usecases.folders.MoveItemsInsideShareImpl
import proton.android.pass.data.impl.usecases.folders.ObserveFolderImpl
import proton.android.pass.data.impl.usecases.folders.ObserveFolderItemCountImpl
import proton.android.pass.data.impl.usecases.folders.ObserveFolderItemCountsImpl
import proton.android.pass.data.impl.usecases.folders.ObserveFolderLimitsImpl
import proton.android.pass.data.impl.usecases.folders.ObserveFoldersByParentIdImpl
import proton.android.pass.data.impl.usecases.folders.HasAnyFoldersImpl
import proton.android.pass.data.impl.usecases.folders.RefreshFoldersImpl
import proton.android.pass.data.impl.usecases.folders.UpdateFolderImpl
import proton.android.pass.data.impl.usecases.ObserveGlobalMonitorStateImpl
import proton.android.pass.data.impl.usecases.ObserveGroupMembersByGroupImpl
import proton.android.pass.data.impl.usecases.ObserveIndexingStatusImpl
import proton.android.pass.data.impl.usecases.ObserveItemTypeCountsImpl
import proton.android.pass.data.impl.usecases.ObserveInviteRecommendationsImpl
import proton.android.pass.data.impl.usecases.ObserveInvitesImpl
import proton.android.pass.data.impl.usecases.ObserveShouldShowExploreTabImpl
import proton.android.pass.data.impl.usecases.ObserveItemByIdImpl
import proton.android.pass.data.impl.usecases.ObserveItemCountImpl
import proton.android.pass.data.impl.usecases.ObserveItemsImpl
import proton.android.pass.data.impl.usecases.ObserveItemsPagingImpl
import proton.android.pass.data.impl.usecases.ObserveLoginTotpEntriesImpl
import proton.android.pass.data.impl.usecases.ObserveMFACountImpl
import proton.android.pass.data.impl.usecases.ObservePagedItemsAndFoldersImpl
import proton.android.pass.data.impl.usecases.ObservePagedItemsImpl
import proton.android.pass.data.impl.usecases.ObservePinnedItemCountImpl
import proton.android.pass.data.impl.usecases.ObservePinnedItemsImpl
import proton.android.pass.data.impl.usecases.ObserveUpgradeInfoImpl
import proton.android.pass.data.impl.usecases.ObserveUserAccessDataImpl
import proton.android.pass.data.impl.usecases.ObserveUserEmailImpl
import proton.android.pass.data.impl.usecases.ObserveVaultCountImpl
import proton.android.pass.data.impl.usecases.ObserveVaultWithItemCountByIdImpl
import proton.android.pass.data.impl.usecases.ObserveVaultsImpl
import proton.android.pass.data.impl.usecases.ObserveVaultsWithItemCountImpl
import proton.android.pass.data.impl.usecases.PerformSyncImpl
import proton.android.pass.data.impl.usecases.PinItemImpl
import proton.android.pass.data.impl.usecases.PinItemsImpl
import proton.android.pass.data.impl.usecases.PromoteNewInviteToInviteImpl
import proton.android.pass.data.impl.usecases.ReconcileAppLockImpl
import proton.android.pass.data.impl.usecases.RefreshAliasSlNotesImpl
import proton.android.pass.data.impl.usecases.RefreshBreachesImpl
import proton.android.pass.data.impl.usecases.RefreshContentImpl
import proton.android.pass.data.impl.usecases.RefreshGroupInvitesImpl
import proton.android.pass.data.impl.usecases.RefreshSharesAndEnqueueSyncImpl
import proton.android.pass.data.impl.usecases.RefreshUserAccessImpl
import proton.android.pass.data.impl.usecases.RefreshUserInvitesImpl
import proton.android.pass.data.impl.usecases.RejectInviteImpl
import proton.android.pass.data.impl.usecases.RemoveShareMemberImpl
import proton.android.pass.data.impl.usecases.RequestImageImpl
import proton.android.pass.data.impl.usecases.ResendShareInviteImpl
import proton.android.pass.data.impl.usecases.ResetAppToDefaultsImpl
import proton.android.pass.data.impl.usecases.RestoreAllItemsImpl
import proton.android.pass.data.impl.usecases.RestoreItemImpl
import proton.android.pass.data.impl.usecases.SeedAppLockStoreImpl
import proton.android.pass.data.impl.usecases.SetAppLockTimeImpl
import proton.android.pass.data.impl.usecases.SetAppLockTypeImpl
import proton.android.pass.data.impl.usecases.SetPasswordOnlyLockImpl
import proton.android.pass.data.impl.usecases.SyncUserEventsImpl
import proton.android.pass.data.impl.usecases.TransferVaultOwnershipImpl
import proton.android.pass.data.impl.usecases.TrashItemImpl
import proton.android.pass.data.impl.usecases.UnpinItemImpl
import proton.android.pass.data.impl.usecases.UnpinItemsImpl
import proton.android.pass.data.impl.usecases.UpdateAliasImpl
import proton.android.pass.data.impl.usecases.UpdateAliasNameImpl
import proton.android.pass.data.impl.usecases.UpdateAutofillItemImpl
import proton.android.pass.data.impl.usecases.UpdateItemImpl
import proton.android.pass.data.impl.usecases.UpdateVaultImpl
import proton.android.pass.data.impl.usecases.aliascontact.CreateAliasContactImpl
import proton.android.pass.data.impl.usecases.aliascontact.DeleteAliasContactImpl
import proton.android.pass.data.impl.usecases.aliascontact.ObserveAliasContactImpl
import proton.android.pass.data.impl.usecases.aliascontact.ObserveAliasContactsImpl
import proton.android.pass.data.impl.usecases.aliascontact.UpdateBlockedAliasContactImpl
import proton.android.pass.data.impl.usecases.assetlink.UpdateAssetLink
import proton.android.pass.data.impl.usecases.assetlink.UpdateAssetLinkImpl
import proton.android.pass.data.impl.usecases.attachments.CheckIfAttachmentExistsLocallyImpl
import proton.android.pass.data.impl.usecases.attachments.ClearAttachmentsImpl
import proton.android.pass.data.impl.usecases.attachments.DownloadAllAttachmentsImpl
import proton.android.pass.data.impl.work.AttachmentDownloadSchedulerImpl
import proton.android.pass.data.impl.usecases.attachments.DownloadAttachmentImpl
import proton.android.pass.data.impl.usecases.attachments.DownloadSingleAttachmentImpl
import proton.android.pass.data.impl.usecases.attachments.GetAttachmentImpl
import proton.android.pass.data.impl.usecases.attachments.LinkAttachmentsToItemImpl
import proton.android.pass.data.impl.usecases.attachments.ObserveAllItemRevisionAttachmentsImpl
import proton.android.pass.data.impl.usecases.attachments.ObserveAttachmentDownloadProgressImpl
import proton.android.pass.data.impl.usecases.attachments.ObserveItemAttachmentsImpl
import proton.android.pass.data.impl.usecases.attachments.ObserveUpdateItemAttachmentsImpl
import proton.android.pass.data.impl.usecases.attachments.RemoveDraftAttachmentImpl
import proton.android.pass.data.impl.usecases.attachments.RenameAttachmentsImpl
import proton.android.pass.data.impl.usecases.attachments.RenameDraftAttachmentImpl
import proton.android.pass.data.impl.usecases.attachments.RestoreAttachmentsImpl
import proton.android.pass.data.impl.usecases.attachments.SetAttachmentToBeRenamedImpl
import proton.android.pass.data.impl.usecases.attachments.SetAttachmentToBeUnlinkedImpl
import proton.android.pass.data.impl.usecases.attachments.EnableAllOfflineAttachmentsImpl
import proton.android.pass.data.impl.usecases.attachments.ObserveOfflineEnabledShareIdsImpl
import proton.android.pass.data.impl.usecases.attachments.SetSharedItemsOfflineAttachmentsImpl
import proton.android.pass.data.impl.usecases.attachments.GetVaultUsageImpl
import proton.android.pass.data.impl.usecases.attachments.ObserveActiveAttachmentsImpl
import proton.android.pass.data.impl.usecases.attachments.RefreshAttachmentsForItemsImpl
import proton.android.pass.data.impl.usecases.attachments.SetVaultOfflineAttachmentsImpl
import proton.android.pass.data.impl.usecases.attachments.UpdateAttachmentDownloadStatusImpl
import proton.android.pass.data.impl.usecases.attachments.UploadAttachmentImpl
import proton.android.pass.data.impl.usecases.breach.AddBreachCustomEmailImpl
import proton.android.pass.data.impl.usecases.breach.MarkEmailBreachAsResolvedImpl
import proton.android.pass.data.impl.usecases.breach.ObserveAllBreachByUserIdImpl
import proton.android.pass.data.impl.usecases.breach.ObserveBreachAliasEmailsImpl
import proton.android.pass.data.impl.usecases.breach.ObserveHasBreachesImpl
import proton.android.pass.data.impl.usecases.breach.ObserveBreachCustomEmailsImpl
import proton.android.pass.data.impl.usecases.breach.ObserveBreachEmailReportImpl
import proton.android.pass.data.impl.usecases.breach.ObserveBreachProtonEmailsImpl
import proton.android.pass.data.impl.usecases.breach.ObserveBreachesForAliasEmailImpl
import proton.android.pass.data.impl.usecases.breach.ObserveBreachesForCustomEmailImpl
import proton.android.pass.data.impl.usecases.breach.ObserveBreachesForEmailImpl
import proton.android.pass.data.impl.usecases.breach.ObserveBreachesForProtonEmailImpl
import proton.android.pass.data.impl.usecases.breach.ObserveCustomEmailSuggestionsImpl
import proton.android.pass.data.impl.usecases.breach.RemoveCustomEmailImpl
import proton.android.pass.data.impl.usecases.breach.ResendVerificationCodeImpl
import proton.android.pass.data.impl.usecases.breach.SendUserMonitorCredentialsReportImpl
import proton.android.pass.data.impl.usecases.breach.UpdateGlobalAliasAddressesMonitorStateImpl
import proton.android.pass.data.impl.usecases.breach.UpdateGlobalProtonAddressesMonitorStateImpl
import proton.android.pass.data.impl.usecases.breach.UpdateProtonAddressMonitorStateImpl
import proton.android.pass.data.impl.usecases.breach.VerifyBreachCustomEmailImpl
import proton.android.pass.data.impl.usecases.capabilities.CanCreateItemInVaultImpl
import proton.android.pass.data.impl.usecases.capabilities.CanCreateFolderImpl
import proton.android.pass.data.impl.usecases.capabilities.CanCreateItemsInFolderImpl
import proton.android.pass.data.impl.usecases.capabilities.CanCreateAliasImpl
import proton.android.pass.data.impl.usecases.capabilities.CanCreateSecureLinkImpl
import proton.android.pass.data.impl.usecases.capabilities.CanCreateDefaultVaultImpl
import proton.android.pass.data.impl.usecases.capabilities.CanCreateVaultImpl
import proton.android.pass.data.impl.usecases.capabilities.DecideDefaultVaultCreationImpl
import proton.android.pass.data.impl.usecases.capabilities.CanManageVaultAccessImpl
import proton.android.pass.data.impl.usecases.capabilities.CanMigrateVaultImpl
import proton.android.pass.data.impl.usecases.capabilities.CanOrganiseVaultsImpl
import proton.android.pass.data.impl.usecases.capabilities.CanShareShareImpl
import proton.android.pass.data.impl.usecases.credentials.passkeys.GetPasskeyCredentialItemsImpl
import proton.android.pass.data.impl.usecases.credentials.passwords.GetPasswordCredentialItemsImpl
import proton.android.pass.data.impl.usecases.defaultvault.SetDefaultVaultImpl
import proton.android.pass.data.impl.usecases.extrapassword.AuthWithExtraPasswordImpl
import proton.android.pass.data.impl.usecases.extrapassword.AuthWithExtraPasswordListenerImpl
import proton.android.pass.data.impl.usecases.extrapassword.CheckLocalExtraPasswordImpl
import proton.android.pass.data.impl.usecases.extrapassword.HasExtraPasswordImpl
import proton.android.pass.data.impl.usecases.extrapassword.RemoveExtraPasswordImpl
import proton.android.pass.data.impl.usecases.extrapassword.SetupExtraPasswordImpl
import proton.android.pass.data.impl.usecases.inappmessages.ChangeInAppMessageStatusImpl
import proton.android.pass.data.impl.usecases.inappmessages.ObserveDeliverableBannerInAppMessagesImpl
import proton.android.pass.data.impl.usecases.inappmessages.ObserveDeliverableMinimizedPromoInAppMessagesImpl
import proton.android.pass.data.impl.usecases.inappmessages.ObserveDeliverableModalInAppMessagesImpl
import proton.android.pass.data.impl.usecases.inappmessages.ObserveDeliverablePromoInAppMessagesImpl
import proton.android.pass.data.impl.usecases.inappmessages.ObserveInAppMessageImpl
import proton.android.pass.data.impl.usecases.invites.InviteToItemImpl
import proton.android.pass.data.impl.usecases.invites.ObserveInviteImpl
import proton.android.pass.data.impl.usecases.items.GetItemCategoryImpl
import proton.android.pass.data.impl.usecases.items.GetItemOptionsImpl
import proton.android.pass.data.impl.usecases.items.GetMigrationItemsSelectionImpl
import proton.android.pass.data.impl.usecases.items.ObserveCanCreateItemsImpl
import proton.android.pass.data.impl.usecases.items.ObserveEncryptedSharedItemsImpl
import proton.android.pass.data.impl.usecases.items.ObserveEncryptedSharedItemsPagingImpl
import proton.android.pass.data.impl.usecases.items.ObserveItemRevisionsImpl
import proton.android.pass.data.impl.usecases.items.ObserveMonitoredItemsImpl
import proton.android.pass.data.impl.usecases.items.ObserveSharedItemCountSummaryImpl
import proton.android.pass.data.impl.usecases.items.OpenItemRevisionImpl
import proton.android.pass.data.impl.usecases.items.ResetItemHistoryImpl
import proton.android.pass.data.impl.usecases.items.RestoreItemRevisionImpl
import proton.android.pass.data.impl.usecases.items.UpdateItemFlagImpl
import proton.android.pass.data.impl.usecases.organization.ObserveAnyAccountHasEnforcedLockImpl
import proton.android.pass.data.impl.usecases.organization.ObserveOrganizationPasswordPolicyImpl
import proton.android.pass.data.impl.usecases.organization.ObserveOrganizationSettingsImpl
import proton.android.pass.data.impl.usecases.organization.ObserveOrganizationSharingPolicyImpl
import proton.android.pass.data.impl.usecases.organization.ObserveOrganizationVaultsPolicyImpl
import proton.android.pass.data.impl.usecases.organization.RefreshOrganizationSettingsImpl
import proton.android.pass.data.impl.usecases.passkeys.GetPasskeyByIdImpl
import proton.android.pass.data.impl.usecases.passkeys.GetPasskeysForDomainImpl
import proton.android.pass.data.impl.usecases.passkeys.ObserveItemsWithPasskeysImpl
import proton.android.pass.data.impl.usecases.passkeys.StorePasskeyImpl
import proton.android.pass.data.impl.usecases.passwordHistoryEntry.AddOnePasswordHistoryEntryToUserImpl
import proton.android.pass.data.impl.usecases.passwordHistoryEntry.DeleteOldPasswordHistoryEntryImpl
import proton.android.pass.data.impl.usecases.passwordHistoryEntry.DeleteOnePasswordHistoryEntryForUserImpl
import proton.android.pass.data.impl.usecases.passwordHistoryEntry.DeletePasswordHistoryEntryForUserImpl
import proton.android.pass.data.impl.usecases.passwordHistoryEntry.GetPasswordHistoryEntryForUserImpl
import proton.android.pass.data.impl.usecases.passwordHistoryEntry.ObservePasswordHistoryEntryForUserImpl
import proton.android.pass.data.impl.usecases.passwords.ObservePasswordConfigImpl
import proton.android.pass.data.impl.usecases.passwords.UpdatePasswordConfigImpl
import proton.android.pass.data.impl.usecases.usernames.ObserveUsernameConfigImpl
import proton.android.pass.data.impl.usecases.usernames.UpdateUsernameConfigImpl
import proton.android.pass.data.impl.usecases.plan.ObservePlansWithPriceImpl
import proton.android.pass.data.impl.usecases.report.SendReportImpl
import proton.android.pass.data.impl.usecases.searchentry.AddSearchEntryImpl
import proton.android.pass.data.impl.usecases.searchentry.DeleteAllSearchEntryImpl
import proton.android.pass.data.impl.usecases.searchentry.DeleteSearchEntryImpl
import proton.android.pass.data.impl.usecases.searchentry.ObserveRecentSearchItemsImpl
import proton.android.pass.data.impl.usecases.searchentry.ObserveSearchEntryImpl
import proton.android.pass.data.impl.usecases.securelink.DeleteInactiveSecureLinksImpl
import proton.android.pass.data.impl.usecases.securelink.DeleteSecureLinkImpl
import proton.android.pass.data.impl.usecases.securelink.GenerateSecureLinkImpl
import proton.android.pass.data.impl.usecases.securelink.ObserveActiveSecureLinksImpl
import proton.android.pass.data.impl.usecases.securelink.ObserveHasAssociatedSecureLinksImpl
import proton.android.pass.data.impl.usecases.securelink.ObserveInactiveSecureLinksImpl
import proton.android.pass.data.impl.usecases.securelink.ObserveSecureLinkImpl
import proton.android.pass.data.impl.usecases.securelink.ObserveSecureLinksCountImpl
import proton.android.pass.data.impl.usecases.securelink.ObserveSecureLinksImpl
import proton.android.pass.data.impl.usecases.shares.ObserveAutofillSharesImpl
import proton.android.pass.data.impl.usecases.shares.ObserveHasSharesImpl
import proton.android.pass.data.impl.usecases.shares.ObserveShareImpl
import proton.android.pass.data.impl.usecases.shares.ObserveShareItemMembersImpl
import proton.android.pass.data.impl.usecases.shares.ObserveShareItemsCountImpl
import proton.android.pass.data.impl.usecases.shares.ObserveSharePendingInvitesImpl
import proton.android.pass.data.impl.usecases.shares.ObserveSharesByTypeImpl
import proton.android.pass.data.impl.usecases.shares.ObserveSharesItemsCountImpl
import proton.android.pass.data.impl.usecases.shares.UpdateShareMemberRoleImpl
import proton.android.pass.data.impl.usecases.simplelogin.CancelSimpleLoginAliasMailboxChangeImpl
import proton.android.pass.data.impl.usecases.simplelogin.ChangeSimpleLoginAliasMailboxImpl
import proton.android.pass.data.impl.usecases.simplelogin.CreateSimpleLoginAliasMailboxImpl
import proton.android.pass.data.impl.usecases.simplelogin.DeleteSimpleLoginAliasMailboxImpl
import proton.android.pass.data.impl.usecases.simplelogin.DisableSimpleLoginSyncPreferenceImpl
import proton.android.pass.data.impl.usecases.simplelogin.EnableSimpleLoginSyncImpl
import proton.android.pass.data.impl.usecases.simplelogin.ObserveSimpleLoginAliasDomainsImpl
import proton.android.pass.data.impl.usecases.simplelogin.ObserveSimpleLoginAliasMailboxImpl
import proton.android.pass.data.impl.usecases.simplelogin.ObserveSimpleLoginAliasMailboxesImpl
import proton.android.pass.data.impl.usecases.simplelogin.ObserveSimpleLoginAliasSettingsImpl
import proton.android.pass.data.impl.usecases.simplelogin.ObserveSimpleLoginSyncStatusImpl
import proton.android.pass.data.impl.usecases.simplelogin.ResendSimpleLoginAliasMailboxVerificationCodeImpl
import proton.android.pass.data.impl.usecases.simplelogin.SyncSimpleLoginPendingAliasesImpl
import proton.android.pass.data.impl.usecases.simplelogin.UpdateSimpleLoginAliasDomainImpl
import proton.android.pass.data.impl.usecases.simplelogin.UpdateSimpleLoginAliasMailboxImpl
import proton.android.pass.data.impl.usecases.simplelogin.VerifySimpleLoginAliasMailboxImpl
import proton.android.pass.data.impl.usecases.sync.CheckFolderForceSyncImpl
import proton.android.pass.data.impl.usecases.sync.ForceSyncItemsImpl
import proton.android.pass.data.impl.usecases.sync.MarkFolderForceSyncCompletedImpl
import proton.android.pass.data.impl.usecases.tooltips.DisableTooltipImpl
import proton.android.pass.data.impl.usecases.tooltips.ObserveTooltipEnabledImpl
import proton.android.pass.data.impl.usecases.VerifyDigitalAssetLinksForCredentialSharingImpl
import proton.android.pass.data.impl.usecases.vaults.ObserveVaultsGroupedByShareIdImpl
import proton.android.pass.data.impl.usecases.vaults.ObserveVaultsGroupedByVisibilityImpl
import javax.inject.Singleton

@Suppress("LargeClass", "TooManyFunctions")
@Module
@InstallIn(SingletonComponent::class)
abstract class DataUseCaseModule {

    @Binds
    abstract fun bindCreateAlias(impl: CreateAliasImpl): CreateAlias

    @Binds
    abstract fun bindCreateItem(impl: CreateItemImpl): CreateItem

    @Binds
    abstract fun bindGetPopularServices(impl: GetPopularServicesImpl): GetPopularServices

    @Binds
    abstract fun bindUpdateItem(impl: UpdateItemImpl): UpdateItem

    @Binds
    abstract fun bindCreateVault(impl: CreateVaultImpl): CreateVault

    @Binds
    abstract fun bindDeleteVault(impl: DeleteVaultImpl): DeleteVault

    @Binds
    abstract fun bindMigrateVault(impl: MigrateVaultImpl): MigrateVault

    @Binds
    abstract fun bindObserveAliasOptions(impl: ObserveAliasOptionsImpl): ObserveAliasOptions

    @Binds
    abstract fun bindGetShareById(impl: GetShareByIdImpl): GetShareById

    @Binds
    abstract fun bindGetItemById(impl: GetItemByIdImpl): GetItemById

    @Binds
    abstract fun bindGetItemsBySearchResult(impl: GetItemsBySearchResultImpl): GetItemsBySearchResult

    @Binds
    abstract fun bindObserveItemById(impl: ObserveItemByIdImpl): ObserveItemById

    @Binds
    abstract fun bindGetAliasDetails(impl: ObserveAliasDetailsImpl): ObserveAliasDetails

    @Binds
    abstract fun bindGetSuggestedAutofillItems(impl: GetSuggestedAutofillItemsImpl): GetSuggestedAutofillItems

    @Binds
    abstract fun bindObserveAccounts(impl: ObserveAccountsImpl): ObserveAccounts

    @Binds
    abstract fun bindObserveAccountStateChanges(impl: ObserveAccountStateChangesImpl): ObserveAccountStateChanges

    @Binds
    abstract fun bindObserveReadyAccounts(impl: ObserveReadyAccountsImpl): ObserveReadyAccounts

    @Binds
    abstract fun bindGetFreeUserCount(impl: GetFreeUserCountImpl): GetFreeUserCount

    @Binds
    abstract fun bindCheckFreeUserLimit(impl: CheckFreeUserLimitImpl): CheckFreeUserLimit

    @Binds
    abstract fun bindObserveRemovedAccounts(impl: ObserveRemovedAccountsImpl): ObserveRemovedAccounts

    @Binds
    abstract fun bindObserveCurrentUser(impl: ObserveCurrentUserImpl): ObserveCurrentUser

    @Binds
    abstract fun bindObserveItems(impl: ObserveItemsImpl): ObserveItems

    @Binds
    abstract fun bindObserveItemsPaging(impl: ObserveItemsPagingImpl): ObserveItemsPaging

    @Binds
    abstract fun bindObserveEncryptedItems(impl: ObserveEncryptedItemsImpl): ObserveEncryptedItems

    @Binds
    abstract fun bindObserveEncryptedItemsPaging(impl: ObserveEncryptedItemsPagingImpl): ObserveEncryptedItemsPaging

    @Binds
    abstract fun bindObservePinnedItems(impl: ObservePinnedItemsImpl): ObservePinnedItems

    @Binds
    abstract fun bindObservePinnedItemCount(impl: ObservePinnedItemCountImpl): ObservePinnedItemCount

    @Binds
    abstract fun bindObservePagedItems(impl: ObservePagedItemsImpl): ObservePagedItems

    @Binds
    abstract fun bindObservePagedItemsAndFolders(impl: ObservePagedItemsAndFoldersImpl): ObservePagedItemsAndFolders

    @Binds
    abstract fun bindObserveIndexingStatus(impl: ObserveIndexingStatusImpl): ObserveIndexingStatus

    @Binds
    abstract fun bindObserveItemTypeCounts(impl: ObserveItemTypeCountsImpl): ObserveItemTypeCounts

    @Binds
    abstract fun bindObserveLoginTotpEntries(impl: ObserveLoginTotpEntriesImpl): ObserveLoginTotpEntries

    @Binds
    abstract fun bindObserveShares(impl: ObserveAllSharesImpl): ObserveAllShares

    @Binds
    abstract fun bindObserveVaults(impl: ObserveVaultsImpl): ObserveVaults

    @Binds
    abstract fun bindObserveFolder(impl: ObserveFolderImpl): ObserveFolder

    @Binds
    abstract fun bindGetFolder(impl: GetFolderImpl): GetFolder

    @Binds
    abstract fun bindGetFolderHierarchy(impl: GetFolderHierarchyImpl): GetFolderHierarchy

    @Binds
    abstract fun bindCreateFolder(impl: CreateFolderImpl): CreateFolder

    @Binds
    abstract fun bindUpdateFolder(impl: UpdateFolderImpl): UpdateFolder

    @Binds
    abstract fun bindDissolveFolder(impl: DissolveFolderImpl): DissolveFolder

    @Binds
    abstract fun bindMoveFolder(impl: MoveFolderImpl): MoveFolder

    @Binds
    abstract fun bindMoveItemsToFolder(impl: MoveItemsInsideShareImpl): MoveItemsInsideShare

    @Binds
    abstract fun bindMoveAllItemsInFolder(impl: MoveAllItemsInFolderImpl): MoveAllItemsInFolder

    @Binds
    abstract fun bindDeleteFolders(impl: DeleteFoldersImpl): DeleteFolders

    @Binds
    abstract fun bindDeleteFoldersLocally(impl: DeleteFoldersLocallyImpl): DeleteFoldersLocally

    @Binds
    abstract fun bindRefreshFolders(impl: RefreshFoldersImpl): RefreshFolders

    @Binds
    abstract fun bindHasAnyFolders(impl: HasAnyFoldersImpl): HasAnyFolders

    @Binds
    abstract fun bindObserveFoldersByParentId(impl: ObserveFoldersByParentIdImpl): ObserveFoldersByParentId

    @Binds
    abstract fun bindRefreshContent(impl: RefreshContentImpl): RefreshContent

    @Binds
    abstract fun bindTrashItem(impl: TrashItemImpl): TrashItems

    @Binds
    abstract fun bindUpdateAlias(impl: UpdateAliasImpl): UpdateAlias

    @Binds
    abstract fun bindUpdateAutofillItem(impl: UpdateAutofillItemImpl): UpdateAutofillItem

    @Binds
    abstract fun bindDefaultVaultContentProvider(impl: DefaultVaultContentProviderImpl): DefaultVaultContentProvider

    @Binds
    abstract fun bindRefreshSharesAndEnqueueSync(impl: RefreshSharesAndEnqueueSyncImpl): RefreshSharesAndEnqueueSync

    @Binds
    abstract fun bindGetPublicSuffixList(impl: GetPublicSuffixListImpl): GetPublicSuffixList

    @Binds
    abstract fun bindSuggestionItemFilterer(impl: SuggestionItemFiltererImpl): SuggestionItemFilterer

    @Binds
    abstract fun bindHostParser(impl: HostParserImpl): HostParser

    @Binds
    abstract fun bindSuggestionSorter(impl: SuggestionSorterImpl): SuggestionSorter

    @Binds
    abstract fun bindRequestImage(impl: RequestImageImpl): RequestImage

    @Binds
    abstract fun bindObserveVaultsWithItemCount(impl: ObserveVaultsWithItemCountImpl): ObserveVaultsWithItemCount

    @Binds
    abstract fun bindObserveItemCount(impl: ObserveItemCountImpl): ObserveItemCount

    @Binds
    abstract fun bindUpdateVault(impl: UpdateVaultImpl): UpdateVault

    @Binds
    abstract fun bindGetVaultByShareId(impl: GetVaultByShareIdImpl): GetVaultByShareId

    @Binds
    abstract fun bindWorkerLauncher(impl: InitialWorkerLauncherImpl): InitialWorkerLauncher

    @Binds
    abstract fun bindRestoreItem(impl: RestoreItemImpl): RestoreItems

    @Binds
    abstract fun bindRestoreItems(impl: RestoreAllItemsImpl): RestoreAllItems

    @Binds
    abstract fun bindDeleteItem(impl: DeleteItemsImpl): DeleteItems

    @Binds
    abstract fun bindClearTrash(impl: ClearTrashImpl): ClearTrash

    @Binds
    abstract fun bindGetUserPlan(impl: GetUserPlanImpl): GetUserPlan

    @Binds
    abstract fun bindMigrateItem(impl: MigrateItemsImpl): MigrateItems

    @Binds
    abstract fun bindGetVaultWithItemCountById(impl: GetVaultWithItemCountByIdImpl): GetVaultWithItemCountById

    @Binds
    abstract fun bindCreateItemAndAlias(impl: CreateLoginAndAliasImpl): CreateLoginAndAlias

    @Binds
    abstract fun bindAddSearchEntry(impl: AddSearchEntryImpl): AddSearchEntry

    @Binds
    abstract fun bindDeleteSearchEntry(impl: DeleteSearchEntryImpl): DeleteSearchEntry

    @Binds
    abstract fun bindDeleteAllSearchEntry(impl: DeleteAllSearchEntryImpl): DeleteAllSearchEntry

    @Binds
    abstract fun bindObserveSearchEntry(impl: ObserveSearchEntryImpl): ObserveSearchEntry

    @Binds
    abstract fun bindObserveRecentSearchItems(impl: ObserveRecentSearchItemsImpl): ObserveRecentSearchItems

    @Binds
    abstract fun bindClearUserData(impl: ClearUserDataImpl): ClearUserData

    @Binds
    abstract fun bindClearUserSyncState(impl: ClearUserSyncStateImpl): ClearUserSyncState

    @Binds
    abstract fun bindGetUpgradeInfo(impl: ObserveUpgradeInfoImpl): ObserveUpgradeInfo

    @Binds
    abstract fun bindObserveCurrentUserSettings(impl: ObserveCurrentUserSettingsImpl): ObserveCurrentUserSettings

    @Binds
    abstract fun bindIsSecurityKeysEnabled(impl: IsSecurityKeysEnabledImpl): IsSecurityKeysEnabled

    @Binds
    abstract fun bindObserveSecurityKeys(impl: ObserveSecurityKeysImpl): ObserveSecurityKeys

    @Binds
    abstract fun bindGetItemByAliasEmail(impl: GetItemByAliasEmailImpl): GetItemByAliasEmail

    @Binds
    abstract fun bindObserveMFACount(impl: ObserveMFACountImpl): ObserveMFACount

    @Binds
    abstract fun bindObserveVaultCount(impl: ObserveVaultCountImpl): ObserveVaultCount

    @Binds
    abstract fun bindCanDisplayTotp(impl: CanDisplayTotpImpl): CanDisplayTotp

    @Binds
    abstract fun bindCanPerformPaidAction(impl: CanPerformPaidActionImpl): CanPerformPaidAction

    @Binds
    abstract fun bindRefreshUserAccess(impl: RefreshUserAccessImpl): RefreshUserAccess

    @Binds
    abstract fun bindCheckMasterPassword(impl: CheckMasterPasswordImpl): CheckMasterPassword

    @Binds
    abstract fun bindObserveUserEmail(impl: ObserveUserEmailImpl): ObserveUserEmail

    @Binds
    abstract fun bindCheckPin(impl: CheckPinImpl): CheckPin

    @Binds
    abstract fun bindCreatePin(impl: CreatePinImpl): CreatePin

    @Binds
    abstract fun bindClearPin(impl: ClearPinImpl): ClearPin

    @Binds
    abstract fun bindClearData(impl: ResetAppToDefaultsImpl): ResetAppToDefaults

    @Binds
    abstract fun bindSetAppLockType(impl: SetAppLockTypeImpl): SetAppLockType

    @Binds
    abstract fun bindSetPasswordOnlyLock(impl: SetPasswordOnlyLockImpl): SetPasswordOnlyLock

    @Binds
    abstract fun bindSetAppLockTime(impl: SetAppLockTimeImpl): SetAppLockTime

    @Binds
    abstract fun bindReconcileAppLock(impl: ReconcileAppLockImpl): ReconcileAppLock

    @Binds
    abstract fun bindSeedAppLockStore(impl: SeedAppLockStoreImpl): SeedAppLockStore

    @Binds
    abstract fun bindInviteToVault(impl: InviteToVaultImpl): InviteToVault

    @Binds
    abstract fun bindObserveInvites(impl: ObserveInvitesImpl): ObserveInvites

    @Binds
    abstract fun bindObserveInviteRecommendations(impl: ObserveInviteRecommendationsImpl): ObserveInviteRecommendations

    @Binds
    abstract fun bindRefreshUserInvites(impl: RefreshUserInvitesImpl): RefreshUserInvites

    @Binds
    abstract fun bindRefreshGroupInvites(impl: RefreshGroupInvitesImpl): RefreshGroupInvites

    @Binds
    abstract fun bindRefreshBreaches(impl: RefreshBreachesImpl): RefreshBreaches

    @Binds
    abstract fun bindRefreshAliasSlNotes(impl: RefreshAliasSlNotesImpl): RefreshAliasSlNotes

    @Binds
    abstract fun bindSyncUserEvents(impl: SyncUserEventsImpl): SyncUserEvents

    @Binds
    abstract fun bindPerformSync(impl: PerformSyncImpl): PerformSync

    @Binds
    abstract fun bindAcceptInvite(impl: AcceptInviteImpl): AcceptInvite

    @Binds
    abstract fun bindRejectInvite(impl: RejectInviteImpl): RejectInvite

    @Binds
    abstract fun bindLeaveVault(impl: LeaveShareImpl): LeaveShare

    @Binds
    abstract fun bindCanShareShare(impl: CanShareShareImpl): CanShareShare

    @Binds
    abstract fun bindCanMigrateVault(impl: CanMigrateVaultImpl): CanMigrateVault

    @Binds
    abstract fun bindCanManageVaultAccess(impl: CanManageVaultAccessImpl): CanManageVaultAccess

    @Binds
    abstract fun bindObserveGroupMembersByGroup(impl: ObserveGroupMembersByGroupImpl): ObserveGroupMembersByGroup

    @Binds
    abstract fun bindGetVaultMembers(impl: GetVaultMembersImpl): GetVaultMembers

    @Binds
    abstract fun bindRemoveMemberFromVault(impl: RemoveShareMemberImpl): RemoveShareMember

    @Binds
    abstract fun bindSetVaultMemberPermission(impl: UpdateShareMemberRoleImpl): UpdateShareMemberRole

    @Binds
    abstract fun bindCancelInvite(impl: CancelShareInviteImpl): CancelShareInvite

    @Binds
    abstract fun bindResendInvite(impl: ResendShareInviteImpl): ResendShareInvite

    @Binds
    abstract fun bindTransferOwnership(impl: TransferVaultOwnershipImpl): TransferVaultOwnership

    @Binds
    abstract fun bindCanCreateFolder(impl: CanCreateFolderImpl): CanCreateFolder

    @Binds
    abstract fun bindCanCreateItemsInFolder(impl: CanCreateItemsInFolderImpl): CanCreateItemsInFolder

    @Binds
    abstract fun bindCanCreateAlias(impl: CanCreateAliasImpl): CanCreateAlias

    @Binds
    abstract fun bindCanCreateSecureLink(impl: CanCreateSecureLinkImpl): CanCreateSecureLink

    @Binds
    abstract fun bindCanCreateDefaultVault(impl: CanCreateDefaultVaultImpl): CanCreateDefaultVault

    @Binds
    abstract fun bindCanCreateVault(impl: CanCreateVaultImpl): CanCreateVault

    @Binds
    abstract fun bindDecideDefaultVaultCreation(impl: DecideDefaultVaultCreationImpl): DecideDefaultVaultCreation

    @Binds
    abstract fun bindCanOrganiseVaults(impl: CanOrganiseVaultsImpl): CanOrganiseVaults

    @Binds
    abstract fun bindCanCreateItemInVault(impl: CanCreateItemInVaultImpl): CanCreateItemInVault

    @Binds
    abstract fun bindGetInviteUserMode(impl: GetInviteUserModeImpl): GetInviteUserMode

    @Binds
    abstract fun bindConfirmNewUserInvite(impl: ConfirmNewUserInviteImpl): ConfirmNewUserInvite

    @Binds
    abstract fun bindObserveUserAccessData(impl: ObserveUserAccessDataImpl): ObserveUserAccessData

    @Binds
    abstract fun bindGetAllKeysByAddress(impl: GetAllKeysByAddressImpl): GetAllKeysByAddress

    @Binds
    abstract fun bindObserveHasConfirmedInvite(impl: ObserveConfirmedInviteTokenImpl): ObserveConfirmedInviteToken

    @Binds
    abstract fun bindGetItemActions(impl: GetItemActionsImpl): GetItemActions

    @Binds
    abstract fun bindGetDefaultBrowser(impl: GetDefaultBrowserImpl): GetDefaultBrowser

    @Binds
    abstract fun bindObserveDefaultVault(impl: ObserveDefaultVaultImpl): ObserveDefaultVault

    @Binds
    abstract fun bindSetDefaultVault(impl: SetDefaultVaultImpl): SetDefaultVault

    @Binds
    abstract fun bindPinItem(impl: PinItemImpl): PinItem

    @Binds
    abstract fun bindUnpinItem(impl: UnpinItemImpl): UnpinItem

    @Binds
    abstract fun bindPinItems(impl: PinItemsImpl): PinItems

    @Binds
    abstract fun bindUnpinItems(impl: UnpinItemsImpl): UnpinItems

    @Binds
    abstract fun bindForceSyncItems(impl: ForceSyncItemsImpl): ForceSyncItems

    @Binds
    abstract fun bindCheckFolderForceSync(impl: CheckFolderForceSyncImpl): CheckFolderForceSync

    @Binds
    abstract fun bindMarkFolderForceSyncCompleted(impl: MarkFolderForceSyncCompletedImpl): MarkFolderForceSyncCompleted

    @Binds
    abstract fun bindObserveAppNeedsUpdate(impl: ObserveAppNeedsUpdateImpl): ObserveAppNeedsUpdate

    @Binds
    abstract fun bindObserveVaultWithItemCountById(
        impl: ObserveVaultWithItemCountByIdImpl
    ): ObserveVaultWithItemCountById

    @Binds
    abstract fun bindObserveOrganizationSettings(impl: ObserveOrganizationSettingsImpl): ObserveOrganizationSettings

    @Binds
    abstract fun bindCheckCanAddressesBeInvited(impl: CheckCanAddressesBeInvitedImpl): CheckCanAddressesBeInvited

    @Binds
    abstract fun bindObserveItemRevisions(impl: ObserveItemRevisionsImpl): ObserveItemRevisions

    @Binds
    abstract fun bindGetItemCategory(impl: GetItemCategoryImpl): GetItemCategory

    @Binds
    abstract fun bindOpenItemRevision(impl: OpenItemRevisionImpl): OpenItemRevision

    @Binds
    abstract fun bindRestoreItemRevision(impl: RestoreItemRevisionImpl): RestoreItemRevision

    @Binds
    abstract fun bindRefreshOrganizationSettings(impl: RefreshOrganizationSettingsImpl): RefreshOrganizationSettings

    @Binds
    abstract fun bindObserveAnyAccountHasEnforcedLock(
        impl: ObserveAnyAccountHasEnforcedLockImpl
    ): ObserveAnyAccountHasEnforcedLock

    @Binds
    abstract fun bindGetPasskeyById(impl: GetPasskeyByIdImpl): GetPasskeyById

    @Binds
    abstract fun bindStorePasskey(impl: StorePasskeyImpl): StorePasskey

    @Binds
    abstract fun bindObserveItemsWithPasskeys(impl: ObserveItemsWithPasskeysImpl): ObserveItemsWithPasskeys

    @Binds
    abstract fun bindGetPasskeysForDomain(impl: GetPasskeysForDomainImpl): GetPasskeysForDomain

    @[Binds Singleton]
    abstract fun bindObserveBreach(impl: ObserveAllBreachByUserIdImpl): ObserveAllBreachByUserId

    @[Binds Singleton]
    abstract fun bindObserveHasBreaches(impl: ObserveHasBreachesImpl): ObserveHasBreaches

    @[Binds Singleton]
    abstract fun bindObserveBreachEmailReport(impl: ObserveBreachEmailReportImpl): ObserveBreachEmailReport

    @Binds
    abstract fun bindObserveBreachCustomEmails(impl: ObserveBreachCustomEmailsImpl): ObserveBreachCustomEmails

    @Binds
    abstract fun bindAddBreachCustomEmail(impl: AddBreachCustomEmailImpl): AddBreachCustomEmail

    @Binds
    abstract fun bindVerifyBreachCustomEmail(impl: VerifyBreachCustomEmailImpl): VerifyBreachCustomEmail

    @Binds
    abstract fun bindObserveCustomEmailSuggestions(
        impl: ObserveCustomEmailSuggestionsImpl
    ): ObserveCustomEmailSuggestions

    @Binds
    abstract fun bindObserveBreachesForProtonEmail(
        impl: ObserveBreachesForProtonEmailImpl
    ): ObserveBreachesForProtonEmail

    @Binds
    abstract fun bindObserveBreachesForCustomEmail(
        impl: ObserveBreachesForCustomEmailImpl
    ): ObserveBreachesForCustomEmail

    @Binds
    abstract fun bindObserveBreachesForEmail(impl: ObserveBreachesForEmailImpl): ObserveBreachesForEmail

    @Binds
    abstract fun bindObserveBreachesForAlias(impl: ObserveBreachesForAliasEmailImpl): ObserveBreachesForAliasEmail

    @Binds
    abstract fun bindMarkEmailBreachAsResolved(impl: MarkEmailBreachAsResolvedImpl): MarkEmailBreachAsResolved

    @Binds
    abstract fun bindUpdateItemFlag(impl: UpdateItemFlagImpl): UpdateItemFlag

    @Binds
    abstract fun bindObserveMonitoredItems(impl: ObserveMonitoredItemsImpl): ObserveMonitoredItems

    @Binds
    abstract fun bindResendVerificationCode(impl: ResendVerificationCodeImpl): ResendVerificationCode

    @Binds
    abstract fun bindRemoveCustomEmail(impl: RemoveCustomEmailImpl): RemoveCustomEmail

    @Binds
    abstract fun bindUpdateProtonAddressesMonitorState(
        impl: UpdateGlobalProtonAddressesMonitorStateImpl
    ): UpdateGlobalProtonAddressesMonitorState

    @Binds
    abstract fun bindUpdateAliasAddressesMonitorState(
        impl: UpdateGlobalAliasAddressesMonitorStateImpl
    ): UpdateGlobalAliasAddressesMonitorState

    @Binds
    abstract fun bindObserveGlobalMonitorState(impl: ObserveGlobalMonitorStateImpl): ObserveGlobalMonitorState

    @Binds
    abstract fun bindUpdateProtonAddressMonitorState(
        impl: UpdateProtonAddressMonitorStateImpl
    ): UpdateProtonAddressMonitorState

    @[Binds Singleton]
    abstract fun bindObserveBreachProtonEmails(impl: ObserveBreachProtonEmailsImpl): ObserveBreachProtonEmails

    @[Binds Singleton]
    abstract fun bindObserveVaultsGroupedByShareId(
        impl: ObserveVaultsGroupedByShareIdImpl
    ): ObserveVaultsGroupedByShareId

    @[Binds Singleton]
    abstract fun bindObserveVaultsGroupedByVisibility(
        impl: ObserveVaultsGroupedByVisibilityImpl
    ): ObserveVaultsGroupedByVisibility

    @Binds
    abstract fun bindGenerateSecureLink(impl: GenerateSecureLinkImpl): GenerateSecureLink

    @Binds
    abstract fun bindObserveBreachAliasEmails(impl: ObserveBreachAliasEmailsImpl): ObserveBreachAliasEmails

    @[Binds Singleton]
    abstract fun bindObserveTooltipEnabled(impl: ObserveTooltipEnabledImpl): ObserveTooltipEnabled

    @[Binds Singleton]
    abstract fun bindDisableTooltip(impl: DisableTooltipImpl): DisableTooltip

    @Binds
    abstract fun bindSetupAuthKey(impl: SetupExtraPasswordImpl): SetupExtraPassword

    @Binds
    abstract fun bindRemoveAccessKey(impl: RemoveExtraPasswordImpl): RemoveExtraPassword

    @Binds
    abstract fun bindCheckLocalAccessKey(impl: CheckLocalExtraPasswordImpl): CheckLocalExtraPassword

    @Binds
    abstract fun bindAuthWithAccessKey(impl: AuthWithExtraPasswordImpl): AuthWithExtraPassword

    @Binds
    abstract fun bindAuthWithExtraPasswordListener(
        impl: AuthWithExtraPasswordListenerImpl
    ): AuthWithExtraPasswordListener

    @Binds
    abstract fun bindHasExtraPassword(impl: HasExtraPasswordImpl): HasExtraPassword

    @[Binds Singleton]
    abstract fun bindObserveSecureLink(impl: ObserveSecureLinkImpl): ObserveSecureLink

    @[Binds Singleton]
    abstract fun bindObserveSecureLinks(impl: ObserveSecureLinksImpl): ObserveSecureLinks

    @[Binds Singleton]
    abstract fun bindObserveActiveSecureLinks(impl: ObserveActiveSecureLinksImpl): ObserveActiveSecureLinks

    @[Binds Singleton]
    abstract fun bindObserveInactiveSecureLinks(impl: ObserveInactiveSecureLinksImpl): ObserveInactiveSecureLinks

    @[Binds Singleton]
    abstract fun bindDeleteSecureLink(impl: DeleteSecureLinkImpl): DeleteSecureLink

    @[Binds Singleton]
    abstract fun bindDeleteInactiveSecureLinks(impl: DeleteInactiveSecureLinksImpl): DeleteInactiveSecureLinks

    @[Binds Singleton]
    abstract fun bindObserveSecureLinksCount(impl: ObserveSecureLinksCountImpl): ObserveSecureLinksCount

    @[Binds Singleton]
    abstract fun bindObserveHasAssociatedSecureLinks(
        impl: ObserveHasAssociatedSecureLinksImpl
    ): ObserveHasAssociatedSecureLinks

    @[Binds Singleton]
    abstract fun bindChangeAliasStatus(impl: ChangeAliasStatusImpl): ChangeAliasStatus

    @[Binds Singleton]
    abstract fun bindObserveSimpleLoginSyncStatus(impl: ObserveSimpleLoginSyncStatusImpl): ObserveSimpleLoginSyncStatus

    @[Binds Singleton]
    abstract fun bindDisableSimpleLoginSyncPreference(
        impl: DisableSimpleLoginSyncPreferenceImpl
    ): DisableSimpleLoginSyncPreference

    @[Binds Singleton]
    abstract fun bindEnableSimpleLoginSync(impl: EnableSimpleLoginSyncImpl): EnableSimpleLoginSync

    @[Binds Singleton]
    abstract fun bindObserveSimpleLoginAliasDomains(
        impl: ObserveSimpleLoginAliasDomainsImpl
    ): ObserveSimpleLoginAliasDomains

    @[Binds Singleton]
    abstract fun bindUpdateSimpleLoginAliasDomain(impl: UpdateSimpleLoginAliasDomainImpl): UpdateSimpleLoginAliasDomain

    @[Binds Singleton]
    abstract fun bindObserveSimpleLoginAliasMailboxes(
        impl: ObserveSimpleLoginAliasMailboxesImpl
    ): ObserveSimpleLoginAliasMailboxes

    @[Binds Singleton]
    abstract fun bindUpdateSimpleLoginAliasMailbox(
        impl: UpdateSimpleLoginAliasMailboxImpl
    ): UpdateSimpleLoginAliasMailbox

    @[Binds Singleton]
    abstract fun bindObserveSimpleLoginAliasSettings(
        impl: ObserveSimpleLoginAliasSettingsImpl
    ): ObserveSimpleLoginAliasSettings

    @[Binds Singleton]
    abstract fun bindSyncSimpleLoginPendingAliases(
        impl: SyncSimpleLoginPendingAliasesImpl
    ): SyncSimpleLoginPendingAliases

    @[Binds Singleton]
    abstract fun bindSendReport(impl: SendReportImpl): SendReport

    @[Binds Singleton]
    abstract fun bindUpdateAssetLink(impl: UpdateAssetLinkImpl): UpdateAssetLink

    @[Binds Singleton]
    abstract fun bindGetItemOptions(impl: GetItemOptionsImpl): GetItemOptions

    @[Binds Singleton]
    abstract fun bindObserveAliasContacts(impl: ObserveAliasContactsImpl): ObserveAliasContacts

    @[Binds Singleton]
    abstract fun bindObserveAliasContact(impl: ObserveAliasContactImpl): ObserveAliasContact

    @[Binds Singleton]
    abstract fun bindCreateAliasContact(impl: CreateAliasContactImpl): CreateAliasContact

    @[Binds Singleton]
    abstract fun bindDeleteAliasContact(impl: DeleteAliasContactImpl): DeleteAliasContact

    @[Binds Singleton]
    abstract fun bindUpdateBlockedAliasContact(impl: UpdateBlockedAliasContactImpl): UpdateBlockedAliasContact

    @[Binds Singleton]
    abstract fun bindCreateSimpleLoginAliasMailbox(
        impl: CreateSimpleLoginAliasMailboxImpl
    ): CreateSimpleLoginAliasMailbox

    @[Binds Singleton]
    abstract fun bindVerifySimpleLoginAliasMailbox(
        impl: VerifySimpleLoginAliasMailboxImpl
    ): VerifySimpleLoginAliasMailbox

    @[Binds Singleton]
    abstract fun bindChangeSimpleLoginAliasMailbox(
        impl: ChangeSimpleLoginAliasMailboxImpl
    ): ChangeSimpleLoginAliasMailbox

    @[Binds Singleton]
    abstract fun bindCancelSimpleLoginAliasMailboxChange(
        impl: CancelSimpleLoginAliasMailboxChangeImpl
    ): CancelSimpleLoginAliasMailboxChange

    @[Binds Singleton]
    abstract fun bindResendSimpleLoginMailboxVerifyCode(
        impl: ResendSimpleLoginAliasMailboxVerificationCodeImpl
    ): ResendSimpleLoginAliasMailboxVerificationCode

    @[Binds Singleton]
    abstract fun bindObserveSimpleLoginAliasMailbox(
        impl: ObserveSimpleLoginAliasMailboxImpl
    ): ObserveSimpleLoginAliasMailbox

    @[Binds Singleton]
    abstract fun bindDeleteSimpleLoginAliasMailbox(
        impl: DeleteSimpleLoginAliasMailboxImpl
    ): DeleteSimpleLoginAliasMailbox

    @[Binds Singleton]
    abstract fun bindUpdateAliasName(impl: UpdateAliasNameImpl): UpdateAliasName

    @[Binds Singleton]
    abstract fun bindObserveOrganizationPasswordPolicy(
        impl: ObserveOrganizationPasswordPolicyImpl
    ): ObserveOrganizationPasswordPolicy

    @[Binds Singleton]
    abstract fun bindObservePasswordConfig(impl: ObservePasswordConfigImpl): ObservePasswordConfig

    @[Binds Singleton]
    abstract fun bindUpdatePasswordConfig(impl: UpdatePasswordConfigImpl): UpdatePasswordConfig

    @[Binds Singleton]
    abstract fun bindObserveUsernameConfig(impl: ObserveUsernameConfigImpl): ObserveUsernameConfig

    @[Binds Singleton]
    abstract fun bindUpdateUsernameConfig(impl: UpdateUsernameConfigImpl): UpdateUsernameConfig

    @[Binds Singleton]
    abstract fun bindChangeInAppMessageStatus(impl: ChangeInAppMessageStatusImpl): ChangeInAppMessageStatus

    @[Binds Singleton]
    abstract fun bindDeliverableBannerInAppMessages(
        impl: ObserveDeliverableBannerInAppMessagesImpl
    ): ObserveDeliverableBannerInAppMessages

    @[Binds Singleton]
    abstract fun bindDeliverableModalInAppMessages(
        impl: ObserveDeliverableModalInAppMessagesImpl
    ): ObserveDeliverableModalInAppMessages

    @[Binds Singleton]
    abstract fun bindDeliverablePromoInAppMessages(
        impl: ObserveDeliverablePromoInAppMessagesImpl
    ): ObserveDeliverablePromoInAppMessages

    @[Binds Singleton]
    abstract fun bindMinimizedPromoInAppMessages(
        impl: ObserveDeliverableMinimizedPromoInAppMessagesImpl
    ): ObserveDeliverableMinimizedPromoInAppMessages


    @[Binds Singleton]
    abstract fun bindObserveInAppMessage(impl: ObserveInAppMessageImpl): ObserveInAppMessage

    @[Binds Singleton]
    abstract fun bindInviteToItem(impl: InviteToItemImpl): InviteToItem

    @[Binds Singleton]
    abstract fun bindObserveInvite(impl: ObserveInviteImpl): ObserveInvite

    @[Binds Singleton]
    abstract fun bindObserveShare(impl: ObserveShareImpl): ObserveShare

    @[Binds Singleton]
    abstract fun bindObserveSharesByType(impl: ObserveSharesByTypeImpl): ObserveSharesByType

    @[Binds Singleton]
    abstract fun bindUploadAttachment(impl: UploadAttachmentImpl): UploadAttachment

    @[Binds Singleton]
    abstract fun bindLinkAttachmentToItem(impl: LinkAttachmentsToItemImpl): LinkAttachmentsToItem

    @[Binds Singleton]
    abstract fun bindObserveUpdateItemAttachments(impl: ObserveUpdateItemAttachmentsImpl): ObserveUpdateItemAttachments

    @[Binds Singleton]
    abstract fun bindObserveItemAttachments(impl: ObserveItemAttachmentsImpl): ObserveItemAttachments

    @[Binds Singleton]
    abstract fun bindObserveShareMembers(impl: ObserveShareItemMembersImpl): ObserveShareItemMembers

    @[Binds Singleton]
    abstract fun bindObserveSharePendingMembers(impl: ObserveSharePendingInvitesImpl): ObserveSharePendingInvites

    @[Binds Singleton]
    abstract fun bindClearAttachments(impl: ClearAttachmentsImpl): ClearAttachments

    @[Binds Singleton]
    abstract fun bindDownloadAttachment(impl: DownloadAttachmentImpl): DownloadAttachment

    @[Binds Singleton]
    abstract fun bindDownloadAllAttachments(impl: DownloadAllAttachmentsImpl): DownloadAllAttachments

    @[Binds Singleton]
    abstract fun bindDownloadSingleAttachment(impl: DownloadSingleAttachmentImpl): DownloadSingleAttachment

    @[Binds Singleton]
    abstract fun bindAttachmentDownloadScheduler(impl: AttachmentDownloadSchedulerImpl): AttachmentDownloadScheduler

    @[Binds Singleton]
    abstract fun bindSetVaultOfflineAttachments(impl: SetVaultOfflineAttachmentsImpl): SetVaultOfflineAttachments

    @[Binds Singleton]
    abstract fun bindGetVaultUsage(impl: GetVaultUsageImpl): GetVaultUsage

    @[Binds Singleton]
    abstract fun bindObserveActiveAttachments(impl: ObserveActiveAttachmentsImpl): ObserveActiveAttachments

    @[Binds Singleton]
    abstract fun bindUpdateAttachmentDownloadStatus(
        impl: UpdateAttachmentDownloadStatusImpl
    ): UpdateAttachmentDownloadStatus

    @[Binds Singleton]
    abstract fun bindRefreshAttachmentsForItems(impl: RefreshAttachmentsForItemsImpl): RefreshAttachmentsForItems

    @[Binds Singleton]
    abstract fun bindObserveAttachmentDownloadProgress(
        impl: ObserveAttachmentDownloadProgressImpl
    ): ObserveAttachmentDownloadProgress

    @[Binds Singleton]
    abstract fun bindEnableAllOfflineAttachments(impl: EnableAllOfflineAttachmentsImpl): EnableAllOfflineAttachments

    @[Binds Singleton]
    abstract fun bindSetSharedItemsOfflineAttachments(
        impl: SetSharedItemsOfflineAttachmentsImpl
    ): SetSharedItemsOfflineAttachments

    @[Binds Singleton]
    abstract fun bindObserveOfflineEnabledShareIds(
        impl: ObserveOfflineEnabledShareIdsImpl
    ): ObserveOfflineEnabledShareIds

    @[Binds Singleton]
    abstract fun bindObserveShareItemsCount(impl: ObserveShareItemsCountImpl): ObserveShareItemsCount

    @[Binds Singleton]
    abstract fun bindObserveSharesItemsCount(impl: ObserveSharesItemsCountImpl): ObserveSharesItemsCount

    @[Binds Singleton]
    abstract fun bindObserveEncryptedSharedItems(impl: ObserveEncryptedSharedItemsImpl): ObserveEncryptedSharedItems

    @[Binds Singleton]
    abstract fun bindObserveEncryptedSharedItemsPaging(
        impl: ObserveEncryptedSharedItemsPagingImpl
    ): ObserveEncryptedSharedItemsPaging

    @[Binds Singleton]
    abstract fun bindCheckIfUserExists(impl: CheckIfUserExistsImpl): CheckIfUserExists

    @[Binds Singleton]
    abstract fun bindCheckIfShareExists(impl: CheckIfShareExistsImpl): CheckIfShareExists

    @[Binds Singleton]
    abstract fun bindCheckIfItemExists(impl: CheckIfItemExistsImpl): CheckIfItemExists

    @[Binds Singleton]
    abstract fun bindCheckIfAttachmentExists(impl: CheckIfAttachmentExistsImpl): CheckIfAttachmentExists

    @[Binds Singleton]
    abstract fun bindSetAttachmentToBeUnlinked(impl: SetAttachmentToBeUnlinkedImpl): SetAttachmentToBeUnlinked

    @[Binds Singleton]
    abstract fun bindSetAttachmentToBeRenamed(impl: SetAttachmentToBeRenamedImpl): SetAttachmentToBeRenamed

    @[Binds Singleton]
    abstract fun bindRemoveDraftAttachment(impl: RemoveDraftAttachmentImpl): RemoveDraftAttachment

    @[Binds Singleton]
    abstract fun bindRenameDraftAttachment(impl: RenameDraftAttachmentImpl): RenameDraftAttachment

    @[Binds Singleton]
    abstract fun bindRenameAttachments(impl: RenameAttachmentsImpl): RenameAttachments

    @[Binds Singleton]
    abstract fun bindGetAttachment(impl: GetAttachmentImpl): GetAttachment

    @[Binds Singleton]
    abstract fun bindObserveAllItemRevisionAttachments(
        impl: ObserveAllItemRevisionAttachmentsImpl
    ): ObserveAllItemRevisionAttachments

    @[Binds Singleton]
    abstract fun bindRestoreAttachment(impl: RestoreAttachmentsImpl): RestoreAttachments

    @[Binds Singleton]
    abstract fun bindResetItemHistory(impl: ResetItemHistoryImpl): ResetItemHistory

    @[Binds Singleton]
    abstract fun bindGetMigrationItemsSelection(impl: GetMigrationItemsSelectionImpl): GetMigrationItemsSelection

    @[Binds Singleton]
    abstract fun bindSendUserMonitorCredentialsReport(
        impl: SendUserMonitorCredentialsReportImpl
    ): SendUserMonitorCredentialsReport

    @[Binds Singleton]
    abstract fun bindObserveAutofillShares(impl: ObserveAutofillSharesImpl): ObserveAutofillShares

    @[Binds Singleton]
    abstract fun bindObserveSharedItemCountSummary(
        impl: ObserveSharedItemCountSummaryImpl
    ): ObserveSharedItemCountSummary

    @[Binds Singleton]
    abstract fun bindObserveOrganizationVaultsPolicy(
        impl: ObserveOrganizationVaultsPolicyImpl
    ): ObserveOrganizationVaultsPolicy

    @[Binds Singleton]
    abstract fun bindObserveCanCreateItems(impl: ObserveCanCreateItemsImpl): ObserveCanCreateItems

    @[Binds Singleton]
    abstract fun bindObserveHasShares(impl: ObserveHasSharesImpl): ObserveHasShares

    @[Binds Singleton]
    abstract fun bindObserveOrganizationSharingPolicy(
        impl: ObserveOrganizationSharingPolicyImpl
    ): ObserveOrganizationSharingPolicy

    @[Binds Singleton]
    abstract fun bindCheckIfAttachmentExistsLocally(
        impl: CheckIfAttachmentExistsLocallyImpl
    ): CheckIfAttachmentExistsLocally

    @[Binds Singleton]
    abstract fun bindGetPasswordCredentialItems(impl: GetPasswordCredentialItemsImpl): GetPasswordCredentialItems

    @[Binds Singleton]
    abstract fun bindGetPasskeyCredentialItems(impl: GetPasskeyCredentialItemsImpl): GetPasskeyCredentialItems

    @[Binds Singleton]
    abstract fun bindHasActiveAccount(impl: HasActiveAccountImpl): HasActiveAccount

    @[Binds Singleton]
    abstract fun bindGetPrimaryUserId(impl: GetPrimaryUserIdImpl): GetPrimaryUserId

    @[Binds Singleton]
    abstract fun bindGetReadyAccounts(impl: GetReadyAccountsImpl): GetReadyAccounts

    @[Binds Singleton]
    abstract fun bindGetPrimaryAccount(impl: GetPrimaryAccountImpl): GetPrimaryAccount

    @[Binds Singleton]
    abstract fun bindGetSessionId(impl: GetSessionIdImpl): GetSessionId

    @[Binds Singleton]
    abstract fun bindDisableAccount(impl: DisableAccountImpl): DisableAccount

    @Binds
    abstract fun bindSignOutAccount(impl: SignOutAccountImpl): SignOutAccount

    @[Binds Singleton]
    abstract fun bindSetAsPrimary(impl: SetAsPrimaryImpl): SetAsPrimary

    @[Binds Singleton]
    abstract fun bindGetUser(impl: GetUserImpl): GetUser

    @[Binds Singleton]
    abstract fun bindObservePrimaryUserId(impl: ObservePrimaryUserIdImpl): ObservePrimaryUserId

    @[Binds Singleton]
    abstract fun bindObservePrimaryAccount(impl: ObservePrimaryAccountImpl): ObservePrimaryAccount

    @[Binds Singleton]
    abstract fun bindObserveUser(impl: ObserveUserImpl): ObserveUser

    @[Binds Singleton]
    abstract fun bindAddOnePasswordHistoryEntryToUser(
        impl: AddOnePasswordHistoryEntryToUserImpl
    ): AddOnePasswordHistoryEntryToUser

    @[Binds Singleton]
    abstract fun bindDeletePasswordEntryHistoryForUser(
        impl: DeletePasswordHistoryEntryForUserImpl
    ): DeletePasswordHistoryEntryForUser

    @[Binds Singleton]
    abstract fun bindDeleteOnePasswordHistoryEntryForUser(
        impl: DeleteOnePasswordHistoryEntryForUserImpl
    ): DeleteOnePasswordHistoryEntryForUser

    @[Binds Singleton]
    abstract fun bindGetPasswordHistoryEntryForUser(
        impl: GetPasswordHistoryEntryForUserImpl
    ): GetPasswordHistoryEntryForUser

    @[Binds Singleton]
    abstract fun bindObservePasswordHistoryEntryForUser(
        impl: ObservePasswordHistoryEntryForUserImpl
    ): ObservePasswordHistoryEntryForUser

    @[Binds Singleton]
    abstract fun bindDeleteOldPasswordHistoryEntry(
        impl: DeleteOldPasswordHistoryEntryImpl
    ): DeleteOldPasswordHistoryEntry

    @[Binds Singleton]
    abstract fun bindBatchChangeShareVisibility(impl: BatchChangeShareVisibilityImpl): BatchChangeShareVisibility

    @[Binds Singleton]
    abstract fun bindPromoteNewInviteToInvite(impl: PromoteNewInviteToInviteImpl): PromoteNewInviteToInvite

    @[Binds Singleton]
    abstract fun bindGetPlanWithPrices(impl: ObservePlansWithPriceImpl): ObservePlansWithPrice

    @[Binds Singleton]
    abstract fun bindObserveFolderItemCount(impl: ObserveFolderItemCountImpl): ObserveFolderItemCount

    @[Binds Singleton]
    abstract fun bindObserveFolderItemCounts(impl: ObserveFolderItemCountsImpl): ObserveFolderItemCounts

    @[Binds Singleton]
    abstract fun bindObserveFolderLimits(impl: ObserveFolderLimitsImpl): ObserveFolderLimits

    @[Binds Singleton]
    abstract fun bindVerifyDALForCredentialSharing(
        impl: VerifyDigitalAssetLinksForCredentialSharingImpl
    ): VerifyDigitalAssetLinksForCredentialSharing

    @Binds
    abstract fun bindGetExploreTabExperimentVariant(
        impl: GetExploreTabExperimentVariantImpl
    ): GetExploreTabExperimentVariant

    @Binds
    abstract fun bindObserveShouldShowExploreTab(impl: ObserveShouldShowExploreTabImpl): ObserveShouldShowExploreTab

    @Binds
    abstract fun bindObserveCompromisedPasswords(impl: ObserveCompromisedPasswordsImpl): ObserveCompromisedPasswords

    @Binds
    abstract fun bindRefreshCompromisedPasswords(impl: RefreshCompromisedPasswordsImpl): RefreshCompromisedPasswords

}
