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

package proton.android.pass.composecomponents.impl.form

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.then
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import me.proton.core.compose.theme.ProtonTheme
import me.proton.core.compose.theme.captionNorm
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.commonui.api.Spacing

private const val ECHO_SETTLE_MILLIS = 1000L

private fun Char.isLineBreak(): Boolean = this == '\n' || this == '\r'

private object StripLineBreaksTransformation : InputTransformation {

    override fun TextFieldBuffer.transformInput() {
        val typed = asCharSequence().toString()
        if (typed.any { it.isLineBreak() }) {
            val cursor = typed.take(selection.end).count { !it.isLineBreak() }
            val stripped = typed.filterNot { it.isLineBreak() }
            replace(0, length, stripped)
            placeCursorBeforeCharAt(cursor.coerceAtMost(stripped.length))
        }
    }
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun ProtonStateTextField(
    value: String,
    textStyle: TextStyle,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    textFieldModifier: Modifier = Modifier.fillMaxWidth(),
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    editable: Boolean = true,
    passTapsToParent: Boolean = false,
    isError: Boolean = false,
    errorMessage: String = "",
    showClearButton: Boolean = false,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    errorMessageModifier: Modifier = if (leadingIcon == null) {
        Modifier
    } else {
        Modifier.padding(start = 50.dp)
    },
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    verticalArrangement: Arrangement.Vertical = Arrangement.Center,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    obfuscationMode: TextObfuscationMode? = null,
    moveToNextOnEnter: Boolean = false,
    onKeyboardAction: (() -> Unit)? = null,
    onFocusChange: ((Boolean) -> Unit)? = null
) {
    val focusManager = LocalFocusManager.current
    val effectiveKeyboardAction: (() -> Unit)? = if (moveToNextOnEnter) {
        { focusManager.moveFocus(FocusDirection.Down) }
    } else {
        onKeyboardAction
    }
    var hasBeenFocused: Boolean by rememberSaveable { mutableStateOf(false) }
    val sync = remember { TextFieldStateSync(value) }
    val textFieldState = sync.textFieldState
    val interactionSource = remember { MutableInteractionSource() }
    var typedCount by remember { mutableIntStateOf(0) }
    val currentOnChange by rememberUpdatedState(onChange)
    val currentValue by rememberUpdatedState(value)

    LaunchedEffect(value) {
        sync.applyExternal(value)
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { text ->
            if (sync.shouldForward(text)) {
                typedCount++
                currentOnChange(text)
            }
        }
    }

    LaunchedEffect(typedCount) {
        if (typedCount > 0) {
            delay(ECHO_SETTLE_MILLIS)
            sync.settle(currentValue)
        }
    }

    val effectiveTrailingIcon: @Composable (() -> Unit)? = trailingIcon
        ?: if (showClearButton && editable && textFieldState.text.isNotBlank()) {
            { SmallCrossIconButton { textFieldState.clearText() } }
        } else {
            null
        }
    val singleLine = lineLimits == TextFieldLineLimits.SingleLine
    val hasNoImeAction = keyboardOptions.imeAction == ImeAction.Default ||
        keyboardOptions.imeAction == ImeAction.Unspecified
    val effectiveKeyboardOptions =
        if (singleLine && effectiveKeyboardAction != null && hasNoImeAction) {
            keyboardOptions.copy(imeAction = if (moveToNextOnEnter) ImeAction.Next else ImeAction.Done)
        } else {
            keyboardOptions
        }
    val effectiveTransformation = when {
        !singleLine -> inputTransformation
        inputTransformation == null -> StripLineBreaksTransformation
        else -> StripLineBreaksTransformation.then(inputTransformation)
    }

    val fieldModifier = textFieldModifier.onPreviewKeyEvent { keyEvent ->
        val action = effectiveKeyboardAction
        if (singleLine && action != null && keyEvent.key == Key.Enter) {
            if (keyEvent.type == KeyEventType.KeyDown) {
                action()
            }
            true
        } else {
            false
        }
    }.onFocusChanged { focusState ->
        if (onFocusChange != null && (focusState.isFocused || hasBeenFocused)) {
            hasBeenFocused = true
            onFocusChange(focusState.isFocused)
        }
    }
    val keyboardActionHandler = effectiveKeyboardAction?.let { action -> KeyboardActionHandler { action() } }
    val cursorBrush = SolidColor(ProtonTheme.colors.textNorm)
    val decorationBox: @Composable (@Composable () -> Unit) -> Unit = { innerTextField ->
        TextFieldDefaults.TextFieldDecorationBox(
            value = textFieldState.text.toString(),
            visualTransformation = VisualTransformation.None,
            innerTextField = innerTextField,
            placeholder = placeholder,
            singleLine = singleLine,
            enabled = editable,
            interactionSource = interactionSource,
            contentPadding = PaddingValues(Spacing.none),
            label = label,
            leadingIcon = leadingIcon,
            trailingIcon = effectiveTrailingIcon,
            isError = isError,
            colors = TextFieldDefaults.textFieldColors(
                backgroundColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )
    }
    val decorator = TextFieldDecorator { innerTextField -> decorationBox(innerTextField) }
    val isPlainReadOnly = passTapsToParent && !editable && obfuscationMode == null && outputTransformation == null

    Column(modifier = modifier, verticalArrangement = verticalArrangement) {
        if (isPlainReadOnly) {
            Box(modifier = textFieldModifier, propagateMinConstraints = true) {
                decorationBox {
                    Text(
                        text = textFieldState.text.toString(),
                        style = textStyle,
                        minLines = (lineLimits as? TextFieldLineLimits.MultiLine)?.minHeightInLines ?: 1,
                        maxLines = when (lineLimits) {
                            is TextFieldLineLimits.MultiLine -> lineLimits.maxHeightInLines
                            else -> 1
                        },
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else if (obfuscationMode != null) {
            BasicSecureTextField(
                state = textFieldState,
                modifier = fieldModifier,
                enabled = editable,
                readOnly = !editable,
                textStyle = textStyle,
                inputTransformation = effectiveTransformation,
                keyboardOptions = effectiveKeyboardOptions,
                onKeyboardAction = keyboardActionHandler,
                interactionSource = interactionSource,
                cursorBrush = cursorBrush,
                decorator = decorator,
                textObfuscationMode = obfuscationMode
            )
        } else {
            BasicTextField(
                state = textFieldState,
                modifier = fieldModifier,
                enabled = editable,
                readOnly = !editable,
                textStyle = textStyle,
                inputTransformation = effectiveTransformation,
                keyboardOptions = effectiveKeyboardOptions,
                onKeyboardAction = keyboardActionHandler,
                lineLimits = lineLimits,
                interactionSource = interactionSource,
                cursorBrush = cursorBrush,
                outputTransformation = outputTransformation,
                decorator = decorator
            )
        }
        AnimatedVisibility(
            visible = isError && errorMessage.isNotBlank(),
            label = "ProtonStateTextField-errorMessage"
        ) {
            Text(
                modifier = errorMessageModifier,
                text = errorMessage,
                style = ProtonTheme.typography.captionNorm,
                color = PassTheme.colors.signalDanger
            )
        }
    }
}
