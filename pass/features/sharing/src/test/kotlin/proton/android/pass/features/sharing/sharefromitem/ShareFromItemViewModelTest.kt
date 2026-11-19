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

package proton.android.pass.features.sharing.sharefromitem

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonui.fakes.FakeSavedStateHandleProvider
import proton.android.pass.data.api.repositories.ParentContainer
import proton.android.pass.data.fakes.repositories.FakeBulkMoveToVaultRepository
import proton.android.pass.data.fakes.usecases.FakeGetItemById
import proton.android.pass.data.fakes.usecases.FakeCanCreateSecureLink
import proton.android.pass.data.fakes.usecases.FakeObserveUserAccessData
import proton.android.pass.data.fakes.usecases.FakeObserveOrganizationSettings
import proton.android.pass.data.fakes.usecases.shares.FakeObserveShare
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ItemId
import proton.android.pass.domain.ForceLockSeconds
import proton.android.pass.domain.OrganizationShareMode
import proton.android.pass.domain.organizations.OrganizationAliasMode
import proton.android.pass.domain.organizations.OrganizationItemShareMode
import proton.android.pass.domain.organizations.OrganizationPasswordPolicy
import proton.android.pass.domain.organizations.OrganizationSecureLinkMode
import proton.android.pass.domain.organizations.OrganizationSharingPolicy
import proton.android.pass.domain.organizations.OrganizationVaultCreateMode
import proton.android.pass.domain.organizations.OrganizationVaultsPolicy
import proton.android.pass.domain.OrganizationSettings
import proton.android.pass.domain.ShareId
import proton.android.pass.domain.ShareRole
import proton.android.pass.domain.UserAccessData
import proton.android.pass.navigation.api.CommonNavArgId
import proton.android.pass.test.MainDispatcherRule
import proton.android.pass.test.domain.ItemTestFactory
import proton.android.pass.test.domain.ShareTestFactory
import proton.android.pass.test.domain.UserAccessDataTestFactory

internal class ShareFromItemViewModelTest {

    @get:Rule
    val dispatcher = MainDispatcherRule()

    private lateinit var bulkMoveToVaultRepository: FakeBulkMoveToVaultRepository
    private lateinit var savedStateHandleProvider: FakeSavedStateHandleProvider
    private lateinit var getItemById: FakeGetItemById
    private lateinit var observeShare: FakeObserveShare
    private lateinit var observeUserAccessData: FakeObserveUserAccessData
    private lateinit var observeOrganizationSettings: FakeObserveOrganizationSettings

    @Before
    fun setUp() {
        bulkMoveToVaultRepository = FakeBulkMoveToVaultRepository()
        getItemById = FakeGetItemById()
        observeShare = FakeObserveShare()
        observeUserAccessData = FakeObserveUserAccessData()
        observeOrganizationSettings = FakeObserveOrganizationSettings()
        savedStateHandleProvider = FakeSavedStateHandleProvider().apply {
            get()[CommonNavArgId.ShareId.key] = SHARE_ID.id
            get()[CommonNavArgId.ItemId.key] = ITEM_ID.id
        }
    }

    @Test
    fun `moveItemToSharedVault saves share parent when item is at root`() = runTest {
        getItemById.emit(
            shareId = SHARE_ID,
            itemId = ITEM_ID,
            value = Result.success(
                ItemTestFactory.create(
                    shareId = SHARE_ID,
                    itemId = ITEM_ID,
                    folderId = null
                )
            )
        )
        val viewModel = createViewModel()

        viewModel.moveItemToSharedVault()
        advanceUntilIdle()

        val selection = bulkMoveToVaultRepository.observe().first().value()
        assertThat(selection).isEqualTo(
            mapOf(
                SHARE_ID to mapOf(
                    ParentContainer.Share to setOf(ITEM_ID)
                )
            )
        )
    }

    @Test
    fun `moveItemToSharedVault saves folder parent when item is in folder`() = runTest {
        val folderId = FolderId("folder-id")
        getItemById.emit(
            shareId = SHARE_ID,
            itemId = ITEM_ID,
            value = Result.success(
                ItemTestFactory.create(
                    shareId = SHARE_ID,
                    itemId = ITEM_ID,
                    folderId = folderId
                )
            )
        )
        val viewModel = createViewModel()

        viewModel.moveItemToSharedVault()
        advanceUntilIdle()

        val selection = bulkMoveToVaultRepository.observe().first().value()
        assertThat(selection).isEqualTo(
            mapOf(
                SHARE_ID to mapOf(
                    ParentContainer.Folder(folderId) to setOf(ITEM_ID)
                )
            )
        )
    }

    @Test
    fun `item sharing is available for a Basic user with item sharing enabled`() = runTest {
        assertThat(canShareViaItemSharing(UserAccessDataTestFactory.basic(itemSharing = true))).isTrue()
    }

    @Test
    fun `item sharing is unavailable when the backend disables it`() = runTest {
        assertThat(canShareViaItemSharing(UserAccessDataTestFactory.basic(itemSharing = false))).isFalse()
    }

    @Test
    fun `item sharing is unavailable without access data`() = runTest {
        assertThat(canShareViaItemSharing(null)).isFalse()
    }

    @Test
    fun `item sharing is available for an organization member when policy and plan allow it`() = runTest {
        val allowed = canShareViaItemSharing(
            UserAccessDataTestFactory.basic(itemSharing = true),
            organization(OrganizationItemShareMode.Enabled)
        )
        assertThat(allowed).isTrue()
    }

    @Test
    fun `item sharing is unavailable for an organization that disables it`() = runTest {
        val allowed = canShareViaItemSharing(
            UserAccessDataTestFactory.basic(itemSharing = true),
            organization(OrganizationItemShareMode.Disabled)
        )
        assertThat(allowed).isFalse()
    }

    private suspend fun TestScope.canShareViaItemSharing(
        accessData: UserAccessData?,
        organizationSettings: OrganizationSettings = OrganizationSettings.NotAnOrganization
    ): Boolean {
        getItemById.emit(
            shareId = SHARE_ID,
            itemId = ITEM_ID,
            value = Result.success(ItemTestFactory.create(shareId = SHARE_ID, itemId = ITEM_ID))
        )
        observeShare.emitValue(
            ShareTestFactory.Vault.create(id = SHARE_ID.id, shareRole = ShareRole.Admin, isOwner = true)
        )
        observeOrganizationSettings.emitValue(organizationSettings)
        observeUserAccessData.sendValue(accessData)
        val viewModel = createViewModel()
        backgroundScope.launch { viewModel.stateFlow.collect {} }
        advanceUntilIdle()
        return viewModel.stateFlow.value.canShareViaItemSharing
    }

    private fun organization(itemShareMode: OrganizationItemShareMode) = OrganizationSettings.Organization(
        canUpdate = false,
        shareMode = OrganizationShareMode.Unrestricted,
        forceLockSeconds = ForceLockSeconds.NotEnforced,
        passwordPolicy = OrganizationPasswordPolicy(),
        vaultsPolicy = OrganizationVaultsPolicy(vaultCreateMode = OrganizationVaultCreateMode.AllUsers),
        sharingPolicy = OrganizationSharingPolicy(
            itemShareMode = itemShareMode,
            secureLinkMode = OrganizationSecureLinkMode.Enabled
        ),
        aliasMode = OrganizationAliasMode.AllowedForAllMembers
    )

    private fun createViewModel() = ShareFromItemViewModel(
        bulkMoveToVaultRepository = bulkMoveToVaultRepository,
        savedStateHandleProvider = savedStateHandleProvider,
        observeUserAccessData = observeUserAccessData,
        getItemById = getItemById,
        observeShare = observeShare,
        observeOrganizationSettings = observeOrganizationSettings,
        canCreateSecureLink = FakeCanCreateSecureLink()
    )

    private companion object {
        private val SHARE_ID = ShareId("share-id")
        private val ITEM_ID = ItemId("item-id")
    }
}
