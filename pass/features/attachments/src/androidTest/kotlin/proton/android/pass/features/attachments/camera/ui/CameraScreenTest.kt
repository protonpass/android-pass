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

package proton.android.pass.features.attachments.camera.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.biometry.FakeAuthOverrideState
import proton.android.pass.biometry.FakeExtendAuthTime
import proton.android.pass.data.fakes.repositories.FakeDraftAttachmentRepository
import proton.android.pass.data.fakes.repositories.FakeMetadataResolver
import proton.android.pass.domain.attachments.DraftAttachment
import proton.android.pass.features.attachments.camera.presentation.CameraViewModel
import proton.android.pass.files.fakes.FakeFileUriGenerator
import proton.android.pass.notifications.fakes.FakeSnackbarDispatcher

class CameraScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val registry = FakeActivityResultRegistry()
    private val draftAttachmentRepository = FakeDraftAttachmentRepository()
    private lateinit var viewModel: CameraViewModel

    @Before
    fun setup() {
        viewModel = CameraViewModel(
            fileUriGenerator = FakeFileUriGenerator(),
            metadataResolver = FakeMetadataResolver(),
            draftAttachmentRepository = draftAttachmentRepository,
            snackbarDispatcher = FakeSnackbarDispatcher(),
            authOverrideState = FakeAuthOverrideState(),
            extendAuthTime = FakeExtendAuthTime(),
            savedStateHandle = SavedStateHandle()
        )
    }

    @Test
    fun photoTakenAfterStateRestorationIsAttached() {
        val restorationTester = StateRestorationTester(composeTestRule)
        restorationTester.setContent {
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides registryOwner(registry)
            ) {
                CameraScreen(onNavigate = {}, viewmodel = viewModel)
            }
        }
        composeTestRule.waitUntil { registry.takePictureLaunchCount == 1 }

        restorationTester.emulateSavedInstanceStateRestore()
        composeTestRule.waitForIdle()
        composeTestRule.runOnUiThread { registry.deliverPhotoTaken(hasImage = true) }
        composeTestRule.waitUntil { draftAttachmentRepository.added.isNotEmpty() }

        val added = draftAttachmentRepository.added.single()
        assertThat(added).isInstanceOf(DraftAttachment.Loading::class.java)
        assertThat(added.metadata.uri.toString()).isEqualTo("file:///fake")
        assertThat(registry.takePictureLaunchCount).isEqualTo(1)
    }

    private fun registryOwner(registry: ActivityResultRegistry) = object : ActivityResultRegistryOwner {
        override val activityResultRegistry: ActivityResultRegistry = registry
    }
}
