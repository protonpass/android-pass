/*
 * Copyright (c) 2025-2026 Proton AG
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

package proton.android.pass.features.itemcreate.custom.createupdate.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import me.proton.core.compose.theme.ProtonTheme
import me.proton.core.compose.theme.defaultNorm
import proton.android.pass.commonui.api.Spacing
import proton.android.pass.composecomponents.impl.form.ProtonStateTextField
import proton.android.pass.composecomponents.impl.form.ProtonTextFieldLabel
import proton.android.pass.composecomponents.impl.form.ProtonTextFieldPlaceHolder
import proton.android.pass.composecomponents.impl.form.SmallCrossIconButton
import proton.android.pass.features.itemcreate.R

@Composable
internal fun PublicKeyInput(
    modifier: Modifier = Modifier,
    text: String,
    isEditAllowed: Boolean,
    onChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit
) {
    ProtonStateTextField(
        modifier = modifier.padding(
            start = Spacing.medium,
            top = Spacing.medium,
            end = Spacing.extraSmall,
            bottom = Spacing.medium
        ),
        value = text,
        editable = isEditAllowed,
        onChange = onChange,
        lineLimits = TextFieldLineLimits.Default,
        onFocusChange = onFocusChange,
        textStyle = ProtonTheme.typography.defaultNorm(isEditAllowed),
        trailingIcon = {
            if (text.isNotEmpty()) {
                SmallCrossIconButton { onChange("") }
            }
        },
        label = {
            ProtonTextFieldLabel(
                text = stringResource(R.string.template_ssh_key_field_public_key)
            )
        },
        placeholder = {
            ProtonTextFieldPlaceHolder(text = stringResource(R.string.add_public_key_placeholder))
        }
    )
}
