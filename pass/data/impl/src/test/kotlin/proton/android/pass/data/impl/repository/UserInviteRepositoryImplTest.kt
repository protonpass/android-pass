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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import me.proton.core.crypto.common.keystore.EncryptedByteArray
import org.junit.Before
import org.junit.Test
import proton.android.pass.common.api.None
import proton.android.pass.common.api.Option
import proton.android.pass.common.api.some
import proton.android.pass.crypto.fakes.context.FakeEncryptionContextProvider
import proton.android.pass.data.api.errors.ErrorCodes
import proton.android.pass.data.api.errors.InviteNoLongerValidError
import proton.android.pass.data.fakes.repositories.FakeGroupRepository
import proton.android.pass.data.fakes.usecases.FakeObserveConfirmedInviteToken
import proton.android.pass.data.impl.crypto.EncryptUserInviteKeys
import proton.android.pass.data.impl.crypto.ReencryptUserInviteContents
import proton.android.pass.data.impl.db.entities.UserInviteEntity
import proton.android.pass.data.impl.fakes.FakeCreateNewUserInviteSignature
import proton.android.pass.data.impl.fakes.FakeEncryptShareKeysForUser
import proton.android.pass.data.impl.fakes.FakeGetUserAddressForShare
import proton.android.pass.data.impl.fakes.FakeRemoteUserInviteDataSource
import proton.android.pass.data.impl.fakes.FakeShareKeyRepository
import proton.android.pass.data.impl.fakes.FakeShareRepository
import proton.android.pass.data.impl.local.LocalUserInviteDataSource
import proton.android.pass.data.impl.local.UserInviteAndKeysEntity
import proton.android.pass.data.impl.network.RemoteApiException
import proton.android.pass.data.impl.network.RemoteResult
import proton.android.pass.data.impl.repositories.UserInviteRepositoryImpl
import proton.android.pass.data.impl.requests.invites.InviteKeyRotation
import proton.android.pass.data.impl.responses.PendingUserInviteResponse
import proton.android.pass.domain.Group
import proton.android.pass.domain.GroupAddress
import proton.android.pass.domain.GroupId
import proton.android.pass.domain.InviteToken
import proton.android.pass.domain.RecommendedGroup
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.UserId

class UserInviteRepositoryImplTest {

    private lateinit var repository: UserInviteRepositoryImpl
    private lateinit var groupRepository: FakeGroupRepository
    private lateinit var remoteDataSource: FakeRemoteUserInviteDataSource
    private lateinit var localDataSource: RecordingLocalUserInviteDataSource

    @Before
    fun setup() {
        groupRepository = FakeGroupRepository()
        remoteDataSource = FakeRemoteUserInviteDataSource()
        localDataSource = RecordingLocalUserInviteDataSource()

        repository = UserInviteRepositoryImpl(
            itemContentSerializer = proton.android.pass.commonrust.fakes.FakeItemContentSerializer(),
            remoteDataSource = remoteDataSource,
            localDatasource = localDataSource,
            encryptionContextProvider = FakeEncryptionContextProvider(),
            reencryptUserInviteContents = StubReencryptUserInviteContents,
            encryptUserInviteKeys = StubEncryptUserInviteKeys,
            observeConfirmedInviteToken = FakeObserveConfirmedInviteToken(),
            groupRepository = groupRepository,
            shareRepository = FakeShareRepository(),
            getUserAddressForShare = FakeGetUserAddressForShare(),
            encryptShareKeysForUser = FakeEncryptShareKeysForUser(),
            shareKeyRepository = FakeShareKeyRepository(),
            newUserInviteSignatureManager = FakeCreateNewUserInviteSignature()
        )
    }

    @Test
    fun `groups are not filtered when startsWith is null`() = runTest {
        groupRepository.groups = listOf(
            group(id = "g1", name = "Engineering", email = "engineering@proton.me"),
            group(id = "g2", name = "Marketing", email = "marketing@proton.me")
        )

        val result = repository.observeInviteRecommendations(
            userId = UserId(USER_ID),
            shareId = ShareId(SHARE_ID),
            startsWith = null
        ).first()

        val groupEmails = result.organizationItems.filterIsInstance<RecommendedGroup>().map { it.email }
        assertThat(groupEmails).containsExactly("engineering@proton.me", "marketing@proton.me")
    }

    @Test
    fun `groups are filtered by name prefix when startsWith is set`() = runTest {
        groupRepository.groups = listOf(
            group(id = "g1", name = "Engineering", email = "engineering@proton.me"),
            group(id = "g2", name = "Marketing", email = "marketing@proton.me"),
            group(id = "g3", name = "Engineering EMEA", email = "eng-emea@proton.me")
        )

        val result = repository.observeInviteRecommendations(
            userId = UserId(USER_ID),
            shareId = ShareId(SHARE_ID),
            startsWith = "eng"
        ).first()

        val groupEmails = result.organizationItems.filterIsInstance<RecommendedGroup>().map { it.email }
        assertThat(groupEmails).containsExactly("engineering@proton.me", "eng-emea@proton.me")
    }

    @Test
    fun `groups are filtered by email prefix when startsWith matches email but not name`() = runTest {
        groupRepository.groups = listOf(
            group(id = "g1", name = "Team Alpha", email = "alpha@proton.me"),
            group(id = "g2", name = "Team Beta", email = "beta@proton.me")
        )

        val result = repository.observeInviteRecommendations(
            userId = UserId(USER_ID),
            shareId = ShareId(SHARE_ID),
            startsWith = "alpha"
        ).first()

        val groupEmails = result.organizationItems.filterIsInstance<RecommendedGroup>().map { it.email }
        assertThat(groupEmails).containsExactly("alpha@proton.me")
    }

    @Test
    fun `group filter is case insensitive`() = runTest {
        groupRepository.groups = listOf(
            group(id = "g1", name = "Engineering", email = "engineering@proton.me"),
            group(id = "g2", name = "Marketing", email = "marketing@proton.me")
        )

        val result = repository.observeInviteRecommendations(
            userId = UserId(USER_ID),
            shareId = ShareId(SHARE_ID),
            startsWith = "ENG"
        ).first()

        val groupEmails = result.organizationItems.filterIsInstance<RecommendedGroup>().map { it.email }
        assertThat(groupEmails).containsExactly("engineering@proton.me")
    }

    @Test
    fun `no groups returned when startsWith matches nothing`() = runTest {
        groupRepository.groups = listOf(
            group(id = "g1", name = "Engineering", email = "engineering@proton.me"),
            group(id = "g2", name = "Marketing", email = "marketing@proton.me")
        )

        val result = repository.observeInviteRecommendations(
            userId = UserId(USER_ID),
            shareId = ShareId(SHARE_ID),
            startsWith = "xyz"
        ).first()

        val groups = result.organizationItems.filterIsInstance<RecommendedGroup>()
        assertThat(groups).isEmpty()
    }

    @Test
    fun `acceptInvite removes local invite and throws specific error when item does not exist`() = runTest {
        assertInviteRemovedOnCode(ErrorCodes.ITEM_DOES_NOT_EXIST)
    }

    @Test
    fun `acceptInvite removes local invite and throws specific error when invite token is invalid`() = runTest {
        assertInviteRemovedOnCode(ErrorCodes.INVALID_INVITE_TOKEN)
    }

    @Test
    fun `acceptInvite keeps local invite and rethrows other api errors`() = runTest {
        remoteDataSource.setAcceptInviteResult(Result.failure(apiException(code = 300_007)))

        val error = runCatching { repository.acceptInvite(UserId(USER_ID), InviteToken(TOKEN)) }
            .exceptionOrNull()

        assertThat(error).isInstanceOf(RemoteApiException::class.java)
        assertThat(localDataSource.removedInvites).isEmpty()
    }

    @Test
    fun `acceptInvite still throws specific error when removing the local invite fails`() = runTest {
        remoteDataSource.setAcceptInviteResult(Result.failure(apiException(ErrorCodes.ITEM_DOES_NOT_EXIST)))
        localDataSource.removeError = IllegalStateException("db failure")

        val error = runCatching { repository.acceptInvite(UserId(USER_ID), InviteToken(TOKEN)) }
            .exceptionOrNull()

        assertThat(error).isInstanceOf(InviteNoLongerValidError::class.java)
    }

    @Test
    fun `acceptInvite removes local invite when accepted`() = runTest {
        repository.acceptInvite(UserId(USER_ID), InviteToken(TOKEN))

        assertThat(localDataSource.removedInvites).containsExactly(InviteToken(TOKEN))
    }

    // region helpers

    private suspend fun assertInviteRemovedOnCode(code: Int) {
        remoteDataSource.setAcceptInviteResult(Result.failure(apiException(code)))

        val error = runCatching { repository.acceptInvite(UserId(USER_ID), InviteToken(TOKEN)) }
            .exceptionOrNull()

        assertThat(error).isInstanceOf(InviteNoLongerValidError::class.java)
        assertThat(localDataSource.removedInvites).containsExactly(InviteToken(TOKEN))
    }

    private fun apiException(code: Int) = RemoteApiException(
        RemoteResult.Error.Http(status = 422, protonCode = code, message = "message")
    )

    private fun group(
        id: String,
        name: String,
        email: String
    ) = Group(
        id = GroupId(id),
        name = name,
        address = GroupAddress(id = id, email = email),
        permissions = 0,
        createTime = 0L,
        flags = 0,
        groupVisibility = 0,
        memberVisibility = 0,
        description = null
    )

    private class RecordingLocalUserInviteDataSource : LocalUserInviteDataSource {
        val removedInvites = mutableListOf<InviteToken>()
        var removeError: Throwable? = null

        override suspend fun storeInvites(invites: List<UserInviteAndKeysEntity>) = error("not used")
        override suspend fun removeInvites(invites: List<UserInviteEntity>) = error("not used")
        override suspend fun removeInvite(userId: UserId, invite: InviteToken) {
            removeError?.let { throw it }
            removedInvites.add(invite)
        }

        override suspend fun getInvite(userId: UserId, inviteToken: InviteToken): Option<UserInviteEntity> = None
        override fun observeAllInvites(userId: UserId): Flow<List<UserInviteEntity>> = error("not used")
        override suspend fun getInviteWithKeys(
            userId: UserId,
            inviteToken: InviteToken
        ): Option<UserInviteAndKeysEntity> = UserInviteAndKeysEntity(
            userInviteEntity = UserInviteEntity(
                token = TOKEN,
                userId = USER_ID,
                inviterEmail = "inviter@example.com",
                memberCount = 1,
                itemCount = 1,
                reminderCount = 0,
                shareContent = "",
                shareContentKeyRotation = 1,
                shareContentFormatVersion = 1,
                createTime = 0,
                encryptedContent = EncryptedByteArray(byteArrayOf()),
                invitedEmail = "invited@example.com",
                invitedAddressId = "address",
                fromNewUser = false,
                shareType = 1
            ),
            inviteKeys = emptyList()
        ).some()
    }

    private object StubReencryptUserInviteContents : ReencryptUserInviteContents {
        override suspend fun invoke(userId: UserId, invite: PendingUserInviteResponse) = error("not used")
    }

    private object StubEncryptUserInviteKeys : EncryptUserInviteKeys {
        override suspend fun invoke(userId: UserId, invite: UserInviteAndKeysEntity): List<InviteKeyRotation> =
            emptyList()
    }

    // endregion

    companion object {
        private const val USER_ID = "UserInviteRepositoryImplTest-UserId"
        private const val SHARE_ID = "UserInviteRepositoryImplTest-ShareId"
        private const val TOKEN = "UserInviteRepositoryImplTest-Token"
    }
}
