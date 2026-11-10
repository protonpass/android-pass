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

package proton.android.pass.data.impl.repository

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import me.proton.core.crypto.common.keystore.EncryptedByteArray
import org.junit.Before
import org.junit.Test
import proton.android.pass.commonrust.fakes.FakeItemContentSerializer
import proton.android.pass.crypto.fakes.context.FakeEncryptionContextProvider
import proton.android.pass.data.api.errors.ErrorCodes
import proton.android.pass.data.api.errors.InviteNoLongerValidError
import proton.android.pass.data.impl.crypto.EncryptGroupInviteKeys
import proton.android.pass.data.impl.crypto.ReencryptGroupInviteContents
import proton.android.pass.data.impl.db.entities.GroupInviteEntity
import proton.android.pass.data.impl.local.GroupInviteAndKeysEntity
import proton.android.pass.data.impl.local.LocalGroupInviteDataSource
import proton.android.pass.data.impl.network.RemoteApiException
import proton.android.pass.data.impl.network.RemoteResult
import proton.android.pass.data.impl.remote.groups.RemoteGroupInviteDataSource
import proton.android.pass.data.impl.repositories.GroupInviteRepositoryImpl
import proton.android.pass.data.impl.requests.invites.InviteKeyRotation
import proton.android.pass.data.impl.responses.invites.GroupInviteApiModel
import proton.android.pass.data.impl.responses.invites.GroupInvitesApiModel
import proton.android.pass.domain.InviteId
import proton.android.pass.domain.InviteToken
import proton.android.pass.domain.UserId

class GroupInviteRepositoryImplTest {

    private lateinit var repository: GroupInviteRepositoryImpl
    private lateinit var remoteDataSource: StubRemoteGroupInviteDataSource
    private lateinit var localDataSource: RecordingLocalGroupInviteDataSource

    @Before
    fun setup() {
        remoteDataSource = StubRemoteGroupInviteDataSource()
        localDataSource = RecordingLocalGroupInviteDataSource()

        repository = GroupInviteRepositoryImpl(
            itemContentSerializer = FakeItemContentSerializer(),
            remoteGroupInviteDataSource = remoteDataSource,
            localGroupInviteDataSource = localDataSource,
            reencryptGroupInviteContents = StubReencryptGroupInviteContents,
            encryptionContextProvider = FakeEncryptionContextProvider(),
            encryptGroupInviteKeys = StubEncryptGroupInviteKeys
        )
    }

    @Test
    fun `acceptGroupInvite removes local invite and throws specific error when item does not exist`() = runTest {
        assertInviteRemovedOnCode(ErrorCodes.ITEM_DOES_NOT_EXIST)
    }

    @Test
    fun `acceptGroupInvite removes local invite and throws specific error when invite token is invalid`() = runTest {
        assertInviteRemovedOnCode(ErrorCodes.INVALID_INVITE_TOKEN)
    }

    @Test
    fun `acceptGroupInvite keeps local invite and rethrows other api errors`() = runTest {
        remoteDataSource.acceptError = apiException(code = 300_007)

        val error = acceptAndCatch()

        assertThat(error).isInstanceOf(RemoteApiException::class.java)
        assertThat(localDataSource.removedInvites).isEmpty()
    }

    @Test
    fun `acceptGroupInvite still throws specific error when removing the local invite fails`() = runTest {
        remoteDataSource.acceptError = apiException(ErrorCodes.ITEM_DOES_NOT_EXIST)
        localDataSource.removeError = IllegalStateException("db failure")

        val error = acceptAndCatch()

        assertThat(error).isInstanceOf(InviteNoLongerValidError::class.java)
    }

    @Test
    fun `acceptGroupInvite removes local invite when accepted`() = runTest {
        repository.acceptGroupInvite(UserId(USER_ID), InviteId(INVITE_ID), InviteToken(TOKEN))

        assertThat(localDataSource.removedInvites).containsExactly(InviteId(INVITE_ID))
    }

    // region helpers

    private suspend fun assertInviteRemovedOnCode(code: Int) {
        remoteDataSource.acceptError = apiException(code)

        val error = acceptAndCatch()

        assertThat(error).isInstanceOf(InviteNoLongerValidError::class.java)
        assertThat(localDataSource.removedInvites).containsExactly(InviteId(INVITE_ID))
    }

    private suspend fun acceptAndCatch(): Throwable? =
        runCatching { repository.acceptGroupInvite(UserId(USER_ID), InviteId(INVITE_ID), InviteToken(TOKEN)) }
            .exceptionOrNull()

    private fun apiException(code: Int) = RemoteApiException(
        RemoteResult.Error.Http(status = 422, protonCode = code, message = "message")
    )

    private class StubRemoteGroupInviteDataSource : RemoteGroupInviteDataSource {
        var acceptError: Throwable? = null

        override suspend fun retrievePendingGroupInvites(userId: UserId, lastToken: String?): GroupInvitesApiModel =
            error("not used")

        override suspend fun acceptGroupInvite(
            userId: UserId,
            inviteToken: InviteToken,
            keys: List<InviteKeyRotation>
        ) {
            acceptError?.let { throw it }
        }

        override suspend fun rejectGroupInvite(userId: UserId, inviteToken: InviteToken) = error("not used")
    }

    private class RecordingLocalGroupInviteDataSource : LocalGroupInviteDataSource {
        val removedInvites = mutableListOf<InviteId>()
        var removeError: Throwable? = null

        override suspend fun storeInvites(invites: List<GroupInviteAndKeysEntity>) = error("not used")
        override suspend fun removeInvites(invites: List<GroupInviteEntity>) = error("not used")
        override fun observeAllInvites(userId: UserId): Flow<List<GroupInviteEntity>> = error("not used")
        override fun observeInvite(userId: UserId, inviteId: InviteId): Flow<GroupInviteEntity?> = error("not used")
        override suspend fun getInviteWithKeys(userId: UserId, inviteId: InviteId): GroupInviteAndKeysEntity =
            GroupInviteAndKeysEntity(
                groupInviteEntity = GroupInviteEntity(
                    inviteId = INVITE_ID,
                    userId = USER_ID,
                    inviterUserId = "inviter",
                    inviterEmail = "inviter@example.com",
                    invitedGroupId = "group",
                    invitedEmail = "invited@example.com",
                    targetType = 1,
                    targetId = "target",
                    remindersSent = 0,
                    inviteToken = TOKEN,
                    invitedAddressId = "address",
                    memberCount = 1,
                    itemCount = 1,
                    shareContent = "",
                    shareContentKeyRotation = 1,
                    shareContentFormatVersion = 1,
                    isGroupOwner = false,
                    createTime = 0,
                    encryptedContent = EncryptedByteArray(byteArrayOf())
                ),
                inviteKeys = emptyList()
            )

        override suspend fun removeInvite(userId: UserId, inviteId: InviteId) {
            removeError?.let { throw it }
            removedInvites.add(inviteId)
        }
    }

    private object StubReencryptGroupInviteContents : ReencryptGroupInviteContents {
        override suspend fun invoke(userId: UserId, invite: GroupInviteApiModel) = error("not used")
    }

    private object StubEncryptGroupInviteKeys : EncryptGroupInviteKeys {
        override suspend fun invoke(userId: UserId, invite: GroupInviteAndKeysEntity): List<InviteKeyRotation> =
            emptyList()
    }

    // endregion

    private companion object {
        private const val USER_ID = "GroupInviteRepositoryImplTest-UserId"
        private const val INVITE_ID = "GroupInviteRepositoryImplTest-InviteId"
        private const val TOKEN = "GroupInviteRepositoryImplTest-Token"
    }
}
