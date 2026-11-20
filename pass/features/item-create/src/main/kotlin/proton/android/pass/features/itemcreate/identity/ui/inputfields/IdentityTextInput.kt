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

package proton.android.pass.features.itemcreate.identity.ui.inputfields

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import me.proton.core.compose.theme.ProtonTheme
import me.proton.core.compose.theme.defaultNorm
import proton.android.pass.commonui.api.RequestFocusLaunchedEffect
import proton.android.pass.commonui.api.Spacing
import proton.android.pass.composecomponents.impl.form.ProtonStateTextField
import proton.android.pass.composecomponents.impl.form.ProtonTextFieldLabel
import proton.android.pass.composecomponents.impl.form.ProtonTextFieldPlaceHolder

@Composable
internal fun IdentityTextInput(
    value: String,
    enabled: Boolean,
    @StringRes titleRes: Int,
    @StringRes hintRes: Int,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    requestFocus: Boolean = false,
    onFocusChange: ((Boolean) -> Unit)? = null
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    ProtonStateTextField(
        modifier = modifier
            .padding(
                start = Spacing.medium,
                top = Spacing.medium,
                end = Spacing.small,
                bottom = Spacing.medium
            )
            .focusRequester(focusRequester),
        value = value,
        onChange = onChange,
        textStyle = ProtonTheme.typography.defaultNorm(enabled),
        editable = enabled,
        showClearButton = true,
        label = { ProtonTextFieldLabel(text = stringResource(id = titleRes)) },
        placeholder = { ProtonTextFieldPlaceHolder(text = stringResource(id = hintRes)) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        onKeyboardAction = { focusManager.moveFocus(FocusDirection.Down) },
        onFocusChange = onFocusChange
    )
    RequestFocusLaunchedEffect(focusRequester, requestFocus)
}
