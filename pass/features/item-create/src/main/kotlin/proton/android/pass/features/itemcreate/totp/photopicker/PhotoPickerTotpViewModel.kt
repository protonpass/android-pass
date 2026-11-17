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

package proton.android.pass.features.itemcreate.totp.photopicker

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import proton.android.pass.biometry.AuthOverrideState
import proton.android.pass.biometry.ExtendAuthTime
import proton.android.pass.common.api.AppDispatchers
import javax.inject.Inject

@HiltViewModel
class PhotoPickerTotpViewModel @Inject constructor(
    val appDispatchers: AppDispatchers,
    private val authOverrideState: AuthOverrideState,
    private val extendAuthTime: ExtendAuthTime,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    fun onOpenPhotoPicker(): Boolean {
        if (savedStateHandle.get<Boolean>(KEY_LAUNCHED) == true) return false
        savedStateHandle[KEY_LAUNCHED] = true
        authOverrideState.setAuthOverride(enabled = true)
        return true
    }

    fun onClosePhotoPicker() {
        authOverrideState.setAuthOverride(enabled = false)
        viewModelScope.launch { extendAuthTime.applyExpiredAuthOverride() }
    }

    private companion object {
        private const val KEY_LAUNCHED = "photo_picker_launched"
    }
}
