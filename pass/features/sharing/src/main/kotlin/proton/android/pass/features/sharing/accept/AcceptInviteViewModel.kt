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

package proton.android.pass.features.sharing.accept

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import proton.android.pass.common.api.FlowUtils.oneShot
import proton.android.pass.common.api.None
import proton.android.pass.common.api.Option
import proton.android.pass.common.api.Some
import proton.android.pass.commonui.api.SavedStateHandleProvider
import proton.android.pass.data.api.errors.CannotCreateMoreVaultsError
import proton.android.pass.data.api.errors.InviteNoLongerValidError
import proton.android.pass.data.api.repositories.GroupRepository
import proton.android.pass.data.api.usecases.AcceptInvite
import proton.android.pass.data.api.usecases.AcceptInviteStatus
import proton.android.pass.data.api.usecases.ObserveCurrentUser
import proton.android.pass.data.api.usecases.GetItemById
import proton.android.pass.data.api.usecases.RejectInvite
import proton.android.pass.data.api.usecases.invites.ObserveInvite
import proton.android.pass.domain.GroupId
import proton.android.pass.domain.InviteId
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.InviteToken
import proton.android.pass.domain.PendingGroupInvite
import proton.android.pass.domain.PendingInvite
import proton.android.pass.domain.ShareType
import proton.android.pass.domain.UserId
import proton.android.pass.features.sharing.InviteAccept
import proton.android.pass.features.sharing.InviteReject
import proton.android.pass.features.sharing.SharingSnackbarMessage
import proton.android.pass.features.sharing.TARGET_TYPE_ITEM
import proton.android.pass.features.sharing.TARGET_TYPE_VAULT
import proton.android.pass.log.api.PassLogger
import proton.android.pass.navigation.api.CommonOptionalNavArgId
import proton.android.pass.notifications.api.SnackbarDispatcher
import proton.android.pass.telemetry.api.EventItemType
import proton.android.pass.telemetry.api.TelemetryManager
import javax.inject.Inject

@HiltViewModel
class AcceptInviteViewModel @Inject constructor(
    savedStateHandleProvider: SavedStateHandleProvider,
    observeInvite: ObserveInvite,
    observeCurrentUser: ObserveCurrentUser,
    groupRepository: GroupRepository,
    private val acceptInvite: AcceptInvite,
    private val rejectInvite: RejectInvite,
    private val getItemById: GetItemById,
    private val snackbarDispatcher: SnackbarDispatcher,
    private val telemetryManager: TelemetryManager
) : ViewModel() {

    private val inviteToken: InviteToken? = savedStateHandleProvider.get()
        .get<String>(CommonOptionalNavArgId.InviteToken.key)
        ?.let(::InviteToken)
    private val inviteId: InviteId? = savedStateHandleProvider.get()
        .get<String>(CommonOptionalNavArgId.InviteId.key)
        ?.let(::InviteId)

    private val progressFlow: MutableStateFlow<AcceptInviteProgress> = MutableStateFlow(
        value = AcceptInviteProgress.Pending
    )

    private val eventFlow: MutableStateFlow<AcceptInviteEvent> = MutableStateFlow(
        value = AcceptInviteEvent.Idle
    )

    private val pendingInviteOptionFlow: Flow<Option<PendingInvite>> = oneShot {
        when {
            inviteToken != null -> observeInvite(inviteToken).first()
            inviteId != null -> observeInvite(inviteId).first()
            else -> None
        }
    }

    private val pendingInviteUiModelOptionFlow: Flow<Option<AcceptInviteUiModel>> = combine(
        observeCurrentUser().map { it.userId },
        pendingInviteOptionFlow
    ) { userId, pendingInviteOption ->
        when (pendingInviteOption) {
            None -> None
            is Some ->
                pendingInviteOption.value
                    .toAcceptInviteUiModel(
                        userId = userId,
                        groupRepository = groupRepository
                    )
                    .let(::Some)
        }
    }.distinctUntilChanged()

    internal val stateFlow: StateFlow<AcceptInviteState> = combine(
        pendingInviteUiModelOptionFlow,
        progressFlow,
        eventFlow
    ) { pendingInviteOption, progress, event ->
        when (pendingInviteOption) {
            None -> AcceptInviteState.Initial
            is Some -> when (val pendingInvite = pendingInviteOption.value) {
                is AcceptInviteUiModel.Item -> AcceptInviteState.ItemInvite(
                    progress = progress,
                    event = event,
                    invite = pendingInvite
                )

                is AcceptInviteUiModel.Vault -> AcceptInviteState.VaultInvite(
                    progress = progress,
                    event = event,
                    invite = pendingInvite
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AcceptInviteState.Initial
    )

    internal fun onConsumeEvent(event: AcceptInviteEvent) {
        eventFlow.compareAndSet(event, AcceptInviteEvent.Idle)
    }

    @Suppress("LongMethod")
    internal fun onAcceptInvite(shareType: ShareType) {
        viewModelScope.launch {
            when {
                inviteToken != null -> acceptInvite(inviteToken)
                inviteId != null -> acceptInvite(inviteId)
                else -> error("No id defined")
            }
                .catch { error ->
                    PassLogger.w(TAG, "There was an error accepting invite")
                    PassLogger.w(TAG, error)
                    eventFlow.update { AcceptInviteEvent.Close }

                    when (error) {
                        is CannotCreateMoreVaultsError ->
                            SharingSnackbarMessage.InviteAcceptErrorCannotCreateMoreVaults

                        is InviteNoLongerValidError ->
                            SharingSnackbarMessage.InviteAcceptErrorInviteNoLongerValid

                        else -> SharingSnackbarMessage.InviteAcceptError
                    }.also { errorMessage -> snackbarDispatcher(errorMessage) }
                }
                .distinctUntilChanged()
                .collect { acceptInviteStatus ->
                    when (acceptInviteStatus) {
                        AcceptInviteStatus.AcceptingInvite -> {
                            PassLogger.d(TAG, "Accepting invite")
                            progressFlow.update { AcceptInviteProgress.Accepting }
                        }

                        is AcceptInviteStatus.DownloadingItems -> {
                            PassLogger.d(TAG, "Downloading invite items")
                            progressFlow.update {
                                AcceptInviteProgress.Downloading(
                                    downloaded = acceptInviteStatus.downloaded,
                                    total = acceptInviteStatus.total
                                )
                            }
                        }

                        is AcceptInviteStatus.GroupInviteDone -> {
                            PassLogger.i(TAG, "Invite successfully accepted")
                            sendAcceptTelemetry(shareType = shareType)
                            snackbarDispatcher(SharingSnackbarMessage.InviteAccepted)
                            eventFlow.update { AcceptInviteEvent.Close }
                        }

                        is AcceptInviteStatus.UserInviteDone -> {
                            PassLogger.i(TAG, "Invite successfully accepted")
                            sendAcceptTelemetry(
                                shareType = shareType,
                                shareId = acceptInviteStatus.shareId,
                                itemId = acceptInviteStatus.itemId
                            )
                            when (shareType) {
                                ShareType.Item -> AcceptInviteEvent.OnItemInviteAcceptSuccess(
                                    shareId = acceptInviteStatus.shareId,
                                    itemId = acceptInviteStatus.itemId
                                )

                                ShareType.Vault -> AcceptInviteEvent.OnVaultInviteAcceptSuccess(
                                    shareId = acceptInviteStatus.shareId
                                )
                            }.also { acceptInviteEvent -> eventFlow.update { acceptInviteEvent } }

                            snackbarDispatcher(SharingSnackbarMessage.InviteAccepted)
                        }

                        AcceptInviteStatus.Error -> {
                            PassLogger.w(TAG, "There was an error accepting invite")
                            eventFlow.update { AcceptInviteEvent.Close }
                            snackbarDispatcher(SharingSnackbarMessage.InviteAcceptError)
                        }
                    }
                }
        }
    }

    internal fun onRejectInvite() {
        viewModelScope.launch {
            progressFlow.update { AcceptInviteProgress.Rejecting }

            runCatching {
                when {
                    inviteToken != null -> rejectInvite(inviteToken)
                    inviteId != null -> rejectInvite(inviteId)
                    else -> error("No id defined")
                }
            }
                .onFailure { error ->
                    PassLogger.w(TAG, "There was an error rejecting invite")
                    PassLogger.w(TAG, error)
                    snackbarDispatcher(SharingSnackbarMessage.InviteRejectError)
                }
                .onSuccess {
                    PassLogger.i(TAG, "Invite successfully rejected")
                    val rejectEvent = when (stateFlow.value) {
                        is AcceptInviteState.ItemInvite -> InviteReject(TARGET_TYPE_ITEM)
                        is AcceptInviteState.VaultInvite -> InviteReject(TARGET_TYPE_VAULT)
                        else -> InviteReject(TARGET_TYPE_VAULT)
                    }
                    telemetryManager.sendEvent(rejectEvent)
                    snackbarDispatcher(SharingSnackbarMessage.InviteRejected)
                }

            eventFlow.update { AcceptInviteEvent.Close }
        }
    }

    private suspend fun sendAcceptTelemetry(
        shareType: ShareType,
        shareId: ShareId? = null,
        itemId: ItemId? = null
    ) {
        val event = when (shareType) {
            ShareType.Vault -> InviteAccept(TARGET_TYPE_VAULT)
            ShareType.Item -> {
                val eventItemType = if (shareId != null && itemId != null) {
                    runCatching {
                        getItemById(shareId = shareId, itemId = itemId)
                    }.getOrNull()?.let { EventItemType.from(it.itemType) }
                } else {
                    null
                }
                InviteAccept(TARGET_TYPE_ITEM, eventItemType)
            }
        }
        telemetryManager.sendEvent(event)
    }

    private companion object {

        private const val TAG = "AcceptInviteViewModel"

    }

}

private suspend fun PendingInvite.toAcceptInviteUiModel(
    userId: UserId,
    groupRepository: GroupRepository
): AcceptInviteUiModel = when (this) {
    is PendingInvite.UserItem -> AcceptInviteUiModel.Item.User(
        inviterEmail = inviterEmail
    )

    is PendingInvite.GroupItem -> AcceptInviteUiModel.Item.Group(
        inviterEmail = inviterEmail,
        groupName = resolveGroupName(
            userId = userId,
            groupRepository = groupRepository
        )
    )

    is PendingInvite.UserVault -> AcceptInviteUiModel.Vault.User(
        inviterEmail = inviterEmail,
        name = name,
        itemCount = itemCount,
        memberCount = memberCount,
        icon = icon,
        color = color
    )

    is PendingInvite.GroupVault -> AcceptInviteUiModel.Vault.Group(
        inviterEmail = inviterEmail,
        groupName = resolveGroupName(
            userId = userId,
            groupRepository = groupRepository
        ),
        name = name,
        itemCount = itemCount,
        memberCount = memberCount,
        icon = icon,
        color = color
    )
}

private suspend fun PendingGroupInvite.resolveGroupName(userId: UserId, groupRepository: GroupRepository): String =
    groupRepository.retrieveGroup(
        userId = userId,
        groupId = GroupId(invitedGroupId)
    )?.name ?: invitedEmail
