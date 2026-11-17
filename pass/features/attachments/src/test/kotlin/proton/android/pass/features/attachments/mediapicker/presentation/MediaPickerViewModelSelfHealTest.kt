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

package proton.android.pass.features.attachments.mediapicker.presentation

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import proton.android.pass.biometry.FakeAuthOverrideState
import proton.android.pass.biometry.FakeExtendAuthTime
import proton.android.pass.data.fakes.repositories.FakeDraftAttachmentRepository
import proton.android.pass.data.fakes.repositories.FakeMetadataResolver
import proton.android.pass.notifications.fakes.FakeSnackbarDispatcher
import proton.android.pass.test.MainDispatcherRule

class MediaPickerViewModelSelfHealTest {

    @get:Rule
    val dispatcherRule = MainDispatcherRule()

    private val authOverrideState = FakeAuthOverrideState()
    private val extendAuthTime = FakeExtendAuthTime()

    @Test
    fun `closes when resumed after launch with no result handled`() = runTest {
        val viewModel = createViewModel(SavedStateHandle(mapOf("picker_launched" to true)))
        authOverrideState.setAuthOverride(true)

        viewModel.state.test {
            assertThat(awaitItem()).isEqualTo(MediaPickerEvent.Idle)
            viewModel.onScreenStopped()
            viewModel.onScreenResumed()
            assertThat(awaitItem()).isEqualTo(MediaPickerEvent.Close)
        }
        assertThat(authOverrideState.isAuthOverrideActive()).isFalse()
    }

    @Test
    fun `does not close when never launched`() = runTest {
        val viewModel = createViewModel(SavedStateHandle())

        viewModel.state.test {
            assertThat(awaitItem()).isEqualTo(MediaPickerEvent.Idle)
            viewModel.onScreenResumed()
            expectNoEvents()
        }
    }

    @Test
    fun `does not close again when result was already handled`() = runTest {
        val viewModel = createViewModel(
            SavedStateHandle(mapOf("picker_launched" to true, "picker_result_handled" to true))
        )

        viewModel.state.test {
            assertThat(awaitItem()).isEqualTo(MediaPickerEvent.Idle)
            viewModel.onScreenResumed()
            expectNoEvents()
        }
    }

    @Test
    fun `does not close twice after close was requested by the result callback`() = runTest {
        val viewModel = createViewModel(SavedStateHandle(mapOf("picker_launched" to true)))

        viewModel.state.test {
            assertThat(awaitItem()).isEqualTo(MediaPickerEvent.Idle)
            viewModel.onCloseMediaPicker()
            assertThat(awaitItem()).isEqualTo(MediaPickerEvent.Close)
            viewModel.onConsumeEvent(MediaPickerEvent.Close)
            assertThat(awaitItem()).isEqualTo(MediaPickerEvent.Idle)
            viewModel.onScreenResumed()
            expectNoEvents()
        }
    }

    @Test
    fun `opening twice only launches once and heals when resumed without result`() = runTest {
        val viewModel = createViewModel(SavedStateHandle())

        assertThat(viewModel.onOpenMediaPicker()).isTrue()
        assertThat(viewModel.onOpenMediaPicker()).isFalse()

        viewModel.state.test {
            assertThat(awaitItem()).isEqualTo(MediaPickerEvent.Idle)
            viewModel.onScreenStopped()
            viewModel.onScreenResumed()
            assertThat(awaitItem()).isEqualTo(MediaPickerEvent.Close)
        }
    }

    @Test
    fun `does not close when resumed without leaving the foreground after launch`() = runTest {
        val viewModel = createViewModel(SavedStateHandle(mapOf("picker_launched" to true)))

        viewModel.state.test {
            assertThat(awaitItem()).isEqualTo(MediaPickerEvent.Idle)
            viewModel.onScreenResumed()
            expectNoEvents()
        }
    }

    @Test
    fun `applies the expired auth override when the picker is dismissed`() = runTest {
        val viewModel = createViewModel(SavedStateHandle(mapOf("picker_launched" to true)))

        viewModel.state.test {
            assertThat(awaitItem()).isEqualTo(MediaPickerEvent.Idle)
            viewModel.onCloseMediaPicker()
            assertThat(awaitItem()).isEqualTo(MediaPickerEvent.Close)
        }
        assertThat(extendAuthTime.applyExpiredAuthOverrideCalls).isEqualTo(1)
    }

    private fun createViewModel(savedStateHandle: SavedStateHandle) = MediaPickerViewModel(
        draftAttachmentRepository = FakeDraftAttachmentRepository(),
        metadataResolver = FakeMetadataResolver(),
        snackbarDispatcher = FakeSnackbarDispatcher(),
        authOverrideState = authOverrideState,
        extendAuthTime = extendAuthTime,
        savedStateHandle = savedStateHandle
    )
}
