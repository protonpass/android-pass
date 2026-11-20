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

package proton.android.pass.features.itemcreate.alias

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import proton.android.pass.composecomponents.impl.form.ProtonStateTextField

internal object AliasPrefixInputTransformation : InputTransformation {

    override fun TextFieldBuffer.transformInput() {
        val typed = asCharSequence().toString()
        val sanitised = AliasUtils.sanitizePrefix(typed)
        if (sanitised != typed) {
            val cursor = AliasUtils.sanitizePrefix(typed.take(selection.end)).length
            replace(0, length, sanitised)
            placeCursorBeforeCharAt(cursor.coerceAtMost(sanitised.length))
        }
    }
}

@Composable
internal fun AliasPrefixTextField(
    prefix: String,
    textStyle: TextStyle,
    onChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    editable: Boolean = true,
    isError: Boolean = false,
    imeAction: ImeAction = ImeAction.Next
) {
    ProtonStateTextField(
        value = prefix,
        textStyle = textStyle,
        onChange = onChange,
        modifier = modifier,
        label = label,
        editable = editable,
        isError = isError,
        showClearButton = true,
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            imeAction = imeAction
        ),
        inputTransformation = AliasPrefixInputTransformation,
        onKeyboardAction = onDone
    )
}
