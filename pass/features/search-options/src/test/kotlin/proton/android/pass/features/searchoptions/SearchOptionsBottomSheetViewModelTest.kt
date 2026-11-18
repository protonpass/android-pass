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

package proton.android.pass.features.searchoptions

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonui.api.SavedStateHandleProvider
import proton.android.pass.data.api.ItemCountSummary
import proton.android.pass.data.api.usecases.capabilities.CanCreateFolderResult
import proton.android.pass.data.api.usecases.folders.FolderLimitsData
import proton.android.pass.data.fakes.usecases.FakeCanCreateFolder
import proton.android.pass.data.fakes.usecases.FakeObserveItemCount
import proton.android.pass.data.fakes.usecases.FakeObservePinnedItemCount
import proton.android.pass.data.fakes.usecases.folders.FakeGetFolder
import proton.android.pass.data.fakes.usecases.folders.FakeObserveFolderLimits
import proton.android.pass.data.fakes.usecases.folders.FakeObserveFoldersByParentId
import proton.android.pass.data.fakes.usecases.items.FakeObserveSharedItemCountSummary
import proton.android.pass.domain.FolderId
import proton.android.pass.domain.ShareId
import proton.android.pass.preferences.FakeFeatureFlagsPreferenceRepository
import proton.android.pass.preferences.FeatureFlag
import proton.android.pass.searchoptions.api.VaultSelectionOption
import proton.android.pass.searchoptions.fakes.FakeHomeSearchOptionsRepository
import proton.android.pass.test.MainDispatcherRule

internal class SearchOptionsBottomSheetViewModelTest {

    @get:Rule
    internal val dispatcherRule = MainDispatcherRule()

    private lateinit var observeItemCount: FakeObserveItemCount
    private lateinit var observePinnedItemCount: FakeObservePinnedItemCount
    private lateinit var observeSharedItemCountSummary: FakeObserveSharedItemCountSummary
    private lateinit var homeSearchOptionsRepository: FakeHomeSearchOptionsRepository
    private lateinit var savedStateHandleProvider: SavedStateHandleProvider
    private lateinit var canCreateFolder: FakeCanCreateFolder
    private lateinit var getFolder: FakeGetFolder
    private lateinit var observeFoldersByParentId: FakeObserveFoldersByParentId
    private lateinit var observeFolderLimits: FakeObserveFolderLimits
    private lateinit var featureFlags: FakeFeatureFlagsPreferenceRepository

    @Before
    internal fun setup() {
        observeItemCount = FakeObserveItemCount()
        observePinnedItemCount = FakeObservePinnedItemCount()
        observeSharedItemCountSummary = FakeObserveSharedItemCountSummary()
        homeSearchOptionsRepository = FakeHomeSearchOptionsRepository()
        canCreateFolder = FakeCanCreateFolder()
        getFolder = FakeGetFolder()
        observeFoldersByParentId = FakeObserveFoldersByParentId()
        observeFolderLimits = FakeObserveFolderLimits()
        featureFlags = FakeFeatureFlagsPreferenceRepository()
        featureFlags.set(FeatureFlag.PASS_FOLDER_NAVIGATION, true)

        val savedStateHandle = SavedStateHandle(
            mapOf("bulk_actions_enabled" to true)
        )
        savedStateHandleProvider = object : SavedStateHandleProvider {
            override fun get() = savedStateHandle
        }

        observeItemCount.sendResult(Result.success(ItemCountSummary.Initial))
        observePinnedItemCount.sendResult(Result.success(ItemCountSummary.Initial))
        observeSharedItemCountSummary.emit(ItemCountSummary.Initial)
    }

    private fun createViewModel() = SearchOptionsBottomSheetViewModel(
        homeSearchOptionsRepository = homeSearchOptionsRepository,
        observeItemCount = observeItemCount,
        observePinnedItemCount = observePinnedItemCount,
        observeSharedItemCountSummary = observeSharedItemCountSummary,
        canCreateFolder = canCreateFolder,
        getFolder = getFolder,
        observeFoldersByParentId = observeFoldersByParentId,
        observeFolderLimits = observeFolderLimits,
        featureFlagsPreferencesRepository = featureFlags,
        savedStateHandleProvider = savedStateHandleProvider
    )

    @Test
    internal fun `when vault selected, restrictToRootFolder is true`() = runTest {
        val shareId = ShareId("share-1")

        val viewModel = createViewModel()

        homeSearchOptionsRepository.setVaultSelectionOption(
            VaultSelectionOption.Vault(shareId = shareId)
        )

        viewModel.state.test {
            awaitItem()

            assertThat(observeItemCount.lastRestrictToRootFolder).isTrue()
        }
    }

    @Test
    internal fun `when folder selected, query uses folder share selection`() = runTest {
        val shareId = ShareId("share-1")
        val folderId = FolderId("folder-1")

        val viewModel = createViewModel()

        homeSearchOptionsRepository.setVaultSelectionOption(
            VaultSelectionOption.Folder(shareId = shareId, folderId = folderId)
        )

        viewModel.state.test {
            awaitItem()

            assertThat(observeItemCount.lastShareSelection).isNotNull()
        }
    }

    @Test
    internal fun `state contains correct vault selection option`() = runTest {
        val shareId = ShareId("share-1")

        val viewModel = createViewModel()

        val vaultOption = VaultSelectionOption.Vault(shareId = shareId)
        homeSearchOptionsRepository.setVaultSelectionOption(vaultOption)

        viewModel.state.test {
            val state = awaitItem()

            assertThat(state.vaultSelectionOption).isEqualTo(vaultOption)
        }
    }

    @Test
    internal fun `resetFilters resets to default filter type and sorting type`() = runTest {

        val viewModel = createViewModel()

        viewModel.state.test {
            val initialState = awaitItem()
            assertThat(initialState.event).isEqualTo(SearchOptionsEvent.Idle)

            viewModel.resetFilters()

            val resetState = awaitItem()
            assertThat(resetState.event).isEqualTo(SearchOptionsEvent.Close)
        }
    }

    @Test
    internal fun `vault selected allows creating a folder`() = runTest {
        homeSearchOptionsRepository.setVaultSelectionOption(
            VaultSelectionOption.Vault(shareId = ShareId("share-1"))
        )

        createViewModel().state.test {
            val state = expectMostRecentItem()

            assertThat(state.folderActions.canCreate).isTrue()
            assertThat(state.folderActions.canManage).isFalse()
            assertThat(state.folderActions.canDelete).isFalse()
        }
    }

    @Test
    internal fun `folder actions are hidden when folder navigation flag is off`() = runTest {
        featureFlags.set(FeatureFlag.PASS_FOLDER_NAVIGATION, false)
        homeSearchOptionsRepository.setVaultSelectionOption(
            VaultSelectionOption.Vault(shareId = ShareId("share-1"))
        )

        createViewModel().state.test {
            assertThat(expectMostRecentItem().folderActions)
                .isEqualTo(FolderActions.None)
        }
    }

    @Test
    internal fun `vault selected hides create folder when role does not allow`() = runTest {
        canCreateFolder.sendValue(CanCreateFolderResult(roleAllows = false, planAllows = true))
        homeSearchOptionsRepository.setVaultSelectionOption(
            VaultSelectionOption.Vault(shareId = ShareId("share-1"))
        )

        createViewModel().state.test {
            assertThat(expectMostRecentItem().folderActions.canCreate).isFalse()
        }
    }

    @Test
    internal fun `folder selected exposes create, rename and delete`() = runTest {
        homeSearchOptionsRepository.setVaultSelectionOption(
            VaultSelectionOption.Folder(shareId = ShareId("share-1"), folderId = FolderId("folder-1"))
        )

        createViewModel().state.test {
            val actions = expectMostRecentItem().folderActions

            assertThat(actions.canCreate).isTrue()
            assertThat(actions.canManage).isTrue()
            assertThat(actions.canDelete).isTrue()
        }
    }

    @Test
    internal fun `folder selected hides actions when role does not allow`() = runTest {
        canCreateFolder.sendValue(CanCreateFolderResult(roleAllows = false, planAllows = true))
        homeSearchOptionsRepository.setVaultSelectionOption(
            VaultSelectionOption.Folder(shareId = ShareId("share-1"), folderId = FolderId("folder-1"))
        )

        createViewModel().state.test {
            assertThat(expectMostRecentItem().folderActions).isEqualTo(FolderActions.None)
        }
    }

    @Test
    internal fun `folder selected hides create and rename when plan does not allow but keeps delete`() = runTest {
        canCreateFolder.sendValue(CanCreateFolderResult(roleAllows = true, planAllows = false))
        homeSearchOptionsRepository.setVaultSelectionOption(
            VaultSelectionOption.Folder(shareId = ShareId("share-1"), folderId = FolderId("folder-1"))
        )

        createViewModel().state.test {
            val actions = expectMostRecentItem().folderActions

            assertThat(actions.canCreate).isFalse()
            assertThat(actions.canManage).isFalse()
            assertThat(actions.canDelete).isTrue()
        }
    }

    @Test
    internal fun `folder selected hides create when max depth is reached`() = runTest {
        observeFolderLimits.sendValue(FolderLimitsData(maxCount = 100, maxChildren = 100, maxDepth = 1))
        homeSearchOptionsRepository.setVaultSelectionOption(
            VaultSelectionOption.Folder(shareId = ShareId("share-1"), folderId = FolderId("folder-1"))
        )

        createViewModel().state.test {
            val actions = expectMostRecentItem().folderActions

            assertThat(actions.canCreate).isFalse()
            assertThat(actions.canManage).isTrue()
        }
    }

    @Test
    internal fun `folder selected falls back to no actions when folder cannot be loaded`() = runTest {
        getFolder.setResult(Result.failure(IllegalStateException("missing")))
        homeSearchOptionsRepository.setVaultSelectionOption(
            VaultSelectionOption.Folder(shareId = ShareId("share-1"), folderId = FolderId("folder-1"))
        )

        createViewModel().state.test {
            assertThat(expectMostRecentItem().folderActions).isEqualTo(FolderActions.None)
        }
    }

}
