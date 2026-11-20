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

package proton.android.pass.features.itemcreate.identity.ui.inputfields

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import proton.android.pass.features.itemcreate.R

@Composable
internal fun WorkPhoneNumberInput(
    modifier: Modifier = Modifier,
    value: String,
    enabled: Boolean,
    requestFocus: Boolean = false,
    onChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit
) {
    IdentityTextInput(
        modifier = modifier,
        value = value,
        enabled = enabled,
        titleRes = R.string.identity_field_work_phone_number_title,
        hintRes = R.string.identity_field_work_phone_number_hint,
        requestFocus = requestFocus,
        onChange = onChange,
        onFocusChange = onFocusChange
    )
}
