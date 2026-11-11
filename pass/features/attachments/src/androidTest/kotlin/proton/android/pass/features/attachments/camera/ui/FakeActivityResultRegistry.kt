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

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityOptionsCompat
import java.util.concurrent.atomic.AtomicInteger

class FakeActivityResultRegistry : ActivityResultRegistry() {

    private var takePictureRequestCode: Int? = null
    private var pickerRequestCode: Int? = null
    private val launches = AtomicInteger(0)
    private val pickerLaunches = AtomicInteger(0)

    val takePictureLaunchCount: Int get() = launches.get()
    val pickerLaunchCount: Int get() = pickerLaunches.get()

    override fun <I, O> onLaunch(
        requestCode: Int,
        contract: ActivityResultContract<I, O>,
        input: I,
        options: ActivityOptionsCompat?
    ) {
        when (contract) {
            is ActivityResultContracts.RequestPermission -> dispatchResult(requestCode, true)
            is ActivityResultContracts.TakePicture -> {
                takePictureRequestCode = requestCode
                launches.incrementAndGet()
            }
            is ActivityResultContracts.GetContent,
            is ActivityResultContracts.PickVisualMedia -> {
                pickerRequestCode = requestCode
                pickerLaunches.incrementAndGet()
            }
            else -> dispatchResult(requestCode, Activity.RESULT_CANCELED, Intent())
        }
    }

    fun deliverPickedUri(uri: Uri?) {
        val requestCode = checkNotNull(pickerRequestCode) { "Picker was never launched" }
        dispatchResult(requestCode, uri)
    }

    fun deliverPhotoTaken(hasImage: Boolean) {
        val requestCode = checkNotNull(takePictureRequestCode) { "TakePicture was never launched" }
        dispatchResult(requestCode, hasImage)
    }
}
