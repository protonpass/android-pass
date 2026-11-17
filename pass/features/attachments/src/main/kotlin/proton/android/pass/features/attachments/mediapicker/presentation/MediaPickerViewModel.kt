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

package proton.android.pass.features.attachments.mediapicker.presentation

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import proton.android.pass.biometry.AuthOverrideState
import proton.android.pass.biometry.ExtendAuthTime
import proton.android.pass.data.api.repositories.DraftAttachmentRepository
import proton.android.pass.data.api.repositories.MetadataResolver
import proton.android.pass.domain.attachments.DraftAttachment
import proton.android.pass.domain.attachments.FileMetadata
import proton.android.pass.notifications.api.SnackbarDispatcher
import java.net.URI
import javax.inject.Inject

@HiltViewModel
class MediaPickerViewModel @Inject constructor(
    private val draftAttachmentRepository: DraftAttachmentRepository,
    private val metadataResolver: MetadataResolver,
    private val snackbarDispatcher: SnackbarDispatcher,
    private val authOverrideState: AuthOverrideState,
    private val extendAuthTime: ExtendAuthTime,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val eventFlow = MutableStateFlow<MediaPickerEvent>(MediaPickerEvent.Idle)
    val state = eventFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MediaPickerEvent.Idle
    )

    fun onMediaPicked(contentUri: Uri) {
        savedStateHandle[KEY_RESULT_HANDLED] = true
        authOverrideState.setAuthOverride(false)
        viewModelScope.launch {
            extendAuthTime.applyExpiredAuthOverride()
            val uri = URI.create(contentUri.toString())
            val fileMetadata = metadataResolver.extractMetadata(uri) ?: FileMetadata.unknown(uri)
            val draftAttachment = DraftAttachment.Loading(fileMetadata)
            draftAttachmentRepository.add(draftAttachment)
            eventFlow.update { MediaPickerEvent.Close }
        }
    }

    fun onCloseMediaPicker(message: MediaPickerSnackbarMessage? = null) {
        savedStateHandle[KEY_RESULT_HANDLED] = true
        authOverrideState.setAuthOverride(false)
        viewModelScope.launch {
            extendAuthTime.applyExpiredAuthOverride()
            message?.let { snackbarDispatcher(it) }
            eventFlow.update { MediaPickerEvent.Close }
        }
    }

    fun onConsumeEvent(event: MediaPickerEvent) {
        eventFlow.compareAndSet(event, MediaPickerEvent.Idle)
    }

    fun onOpenMediaPicker(): Boolean {
        if (savedStateHandle.get<Boolean>(KEY_LAUNCHED) == true) return false
        savedStateHandle[KEY_LAUNCHED] = true
        authOverrideState.setAuthOverride(true)
        return true
    }

    fun onScreenStopped() {
        if (savedStateHandle.get<Boolean>(KEY_LAUNCHED) == true) savedStateHandle[KEY_STOPPED_AFTER_LAUNCH] = true
    }

    fun onScreenResumed() {
        if (savedStateHandle.get<Boolean>(KEY_STOPPED_AFTER_LAUNCH) != true) return
        if (savedStateHandle.get<Boolean>(KEY_RESULT_HANDLED) == true) return
        if (eventFlow.value != MediaPickerEvent.Idle) return
        onCloseMediaPicker()
    }

    private companion object {
        private const val KEY_LAUNCHED = "picker_launched"
        private const val KEY_STOPPED_AFTER_LAUNCH = "picker_stopped_after_launch"
        private const val KEY_RESULT_HANDLED = "picker_result_handled"
    }
}
