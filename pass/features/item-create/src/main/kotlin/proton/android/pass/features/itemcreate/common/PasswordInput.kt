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

package proton.android.pass.features.itemcreate.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.TextFieldDefaults
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.Icon
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import me.proton.core.compose.theme.ProtonTheme
import kotlinx.coroutines.launch
import me.proton.core.compose.theme.defaultNorm
import proton.android.pass.common.api.PasswordStrength
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.commonui.api.Spacing
import proton.android.pass.commonui.api.ThemePairPreviewProvider
import proton.android.pass.commonui.api.applyIf
import proton.android.pass.commonuimodels.api.passwords.PasswordChecksUiState
import proton.android.pass.composecomponents.impl.form.ProtonTextFieldLabel
import proton.android.pass.composecomponents.impl.form.ProtonTextFieldPlaceHolder
import proton.android.pass.composecomponents.impl.form.SmallCrossIconButton
import proton.android.pass.composecomponents.impl.icon.PassPasswordStrengthIcon
import proton.android.pass.composecomponents.impl.item.PassPasswordChecksList
import proton.android.pass.composecomponents.impl.labels.PassPasswordStrengthLabel
import proton.android.pass.features.itemcreate.R
import proton.android.pass.features.itemcreate.login.PASSWORD_CONCEALED_LENGTH
import proton.android.pass.features.itemcreate.login.PasswordInputPreviewParams
import proton.android.pass.features.itemcreate.login.PasswordInputPreviewProvider

const val PASSWORD_INPUT_TAG = "password_input_field"

@Composable
internal fun PasswordInput(
    value: UIHiddenState,
    passwordStrength: PasswordStrength,
    modifier: Modifier = Modifier,
    revision: Int = 0,
    passwordChecks: PasswordChecksUiState,
    isPasswordChecksEnabled: Boolean,
    placeholder: String = stringResource(id = R.string.field_password_hint),
    isEditAllowed: Boolean,
    showLeadingIcon: Boolean = true,
    bottomOverlap: Dp = 0.dp,
    viewportBottomPx: Float = 0f,
    onChange: (String) -> Unit,
    onFocus: (Boolean) -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    var restoreFocus by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()
    val bottomOverlapPx = with(LocalDensity.current) { bottomOverlap.toPx() }
    val arePasswordChecksVisible = isFocused && isPasswordChecksEnabled
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        if (isFocused) {
            restoreFocus = true
            focusManager.clearFocus()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (restoreFocus) {
            restoreFocus = false
            focusRequester.requestFocus()
        }
    }

    LaunchedEffect(viewportBottomPx) {
        if (arePasswordChecksVisible && fieldSize != IntSize.Zero) {
            bringIntoViewRequester.bringIntoView(
                Rect(0f, 0f, fieldSize.width.toFloat(), fieldSize.height + bottomOverlapPx)
            )
        }
    }

    PasswordInputContent(
        value = value,
        revision = revision,
        passwordStrength = passwordStrength,
        modifier = modifier
            .bringIntoViewRequester(bringIntoViewRequester)
            .onSizeChanged { size ->
                fieldSize = size
                if (arePasswordChecksVisible) {
                    coroutineScope.launch {
                        bringIntoViewRequester.bringIntoView(
                            Rect(
                                left = 0f,
                                top = 0f,
                                right = size.width.toFloat(),
                                bottom = size.height + bottomOverlapPx
                            )
                        )
                    }
                }
            },
        passwordChecks = passwordChecks,
        arePasswordChecksVisible = arePasswordChecksVisible,
        placeholder = placeholder,
        isEditAllowed = isEditAllowed,
        showLeadingIcon = showLeadingIcon,
        focusRequester = focusRequester,
        onChange = onChange,
        onFocusChange = { focused ->
            isFocused = focused
            onFocus(focused)
        }
    )
}

@Composable
private fun PasswordInputContent(
    value: UIHiddenState,
    revision: Int,
    passwordStrength: PasswordStrength,
    modifier: Modifier = Modifier,
    passwordChecks: PasswordChecksUiState,
    arePasswordChecksVisible: Boolean,
    placeholder: String,
    isEditAllowed: Boolean,
    showLeadingIcon: Boolean,
    focusRequester: FocusRequester,
    onChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit
) {
    PasswordTextField(
        modifier = modifier
            .padding(
                start = Spacing.none,
                top = Spacing.medium,
                end = Spacing.extraSmall,
                bottom = Spacing.medium
            )
            .applyIf(!showLeadingIcon, { padding(start = Spacing.medium) }),
        textFieldModifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .testTag(PASSWORD_INPUT_TAG),
        label = {
            Column {
                PasswordInputLabel(
                    passwordStrength = passwordStrength
                )

                AnimatedVisibility(
                    visible = arePasswordChecksVisible
                ) {
                    Column {
                        PassPasswordChecksList(
                            modifier = Modifier.padding(
                                top = Spacing.small
                            ),
                            checks = passwordChecks
                        )

                        Text(text = "")
                    }
                }
            }
        },
        value = value,
        revision = revision,
        editable = isEditAllowed,
        textStyle = ProtonTheme.typography.defaultNorm(isEditAllowed)
            .copy(fontFamily = FontFamily.Monospace),
        onChange = onChange,
        placeholder = { ProtonTextFieldPlaceHolder(text = placeholder) },
        leadingIcon = if (showLeadingIcon) {
            { PasswordInputLeadingIcon(passwordStrength) }
        } else null,
        onFocusChange = onFocusChange
    )
}

private val MaskOutputTransformation = OutputTransformation {
    val length = length
    replace(0, length, "\u2022".repeat(length))
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
private fun PasswordTextField(
    value: UIHiddenState,
    revision: Int,
    textStyle: TextStyle,
    onChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    textFieldModifier: Modifier = Modifier,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    editable: Boolean = true
) {
    val focusManager = LocalFocusManager.current
    val sync = remember { PasswordFieldSync(value, revision) }
    val textFieldState = sync.textFieldState
    val interactionSource = remember { MutableInteractionSource() }
    var hasBeenFocused by rememberSaveable { mutableStateOf(false) }
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onChange)
    val isMasked = value is UIHiddenState.Concealed

    LaunchedEffect(value.mode(), revision) {
        sync.applyExternal(currentValue, revision)
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { text ->
            if (!sync.consumeProgrammatic(text)) {
                currentOnChange(text)
            }
        }
    }

    val trailingIcon: @Composable (() -> Unit)? = if (value is UIHiddenState.Revealed &&
        textFieldState.text.isNotEmpty()
    ) {
        { SmallCrossIconButton { textFieldState.clearText() } }
    } else null

    Column(modifier = modifier, verticalArrangement = Arrangement.Center) {
        BasicTextField(
            state = textFieldState,
            modifier = textFieldModifier.onFocusChanged { focusState ->
                if (focusState.isFocused || hasBeenFocused) {
                    hasBeenFocused = true
                    onFocusChange(focusState.isFocused)
                }
            },
            enabled = editable,
            readOnly = !editable,
            textStyle = textStyle,
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next
            ),
            onKeyboardAction = { focusManager.moveFocus(FocusDirection.Down) },
            lineLimits = TextFieldLineLimits.SingleLine,
            interactionSource = interactionSource,
            cursorBrush = SolidColor(ProtonTheme.colors.textNorm),
            outputTransformation = if (isMasked) MaskOutputTransformation else null,
            decorator = { innerTextField ->
                TextFieldDefaults.TextFieldDecorationBox(
                    value = textFieldState.text.toString(),
                    placeholder = placeholder,
                    visualTransformation = VisualTransformation.None,
                    innerTextField = innerTextField,
                    singleLine = true,
                    enabled = editable,
                    interactionSource = interactionSource,
                    contentPadding = PaddingValues(Spacing.none),
                    label = label,
                    trailingIcon = trailingIcon,
                    leadingIcon = leadingIcon,
                    colors = TextFieldDefaults.textFieldColors(
                        backgroundColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    )
                )
            }
        )
    }
}

private enum class PasswordFieldMode { Empty, Concealed, Revealed }

private fun UIHiddenState.mode() = when (this) {
    is UIHiddenState.Empty -> PasswordFieldMode.Empty
    is UIHiddenState.Concealed -> PasswordFieldMode.Concealed
    is UIHiddenState.Revealed -> PasswordFieldMode.Revealed
}

internal class PasswordFieldSync(initial: UIHiddenState, private var revision: Int) {

    private var mode = initial.mode()
    private var programmaticText: String? = displayText(initial)

    val textFieldState = TextFieldState(initialText = displayText(initial))

    fun applyExternal(value: UIHiddenState, newRevision: Int) {
        if (value.mode() == mode && newRevision == revision) return
        val changedByTyping = newRevision == revision &&
            mode != PasswordFieldMode.Concealed &&
            value.mode() != PasswordFieldMode.Concealed
        mode = value.mode()
        revision = newRevision
        if (changedByTyping) return
        val text = displayText(value)
        if (textFieldState.text.toString() == text) return
        programmaticText = text
        textFieldState.setTextAndPlaceCursorAtEnd(text)
    }

    fun consumeProgrammatic(text: String): Boolean {
        val expected = programmaticText
        programmaticText = null
        return expected == text
    }

    private fun displayText(value: UIHiddenState) = when (value) {
        is UIHiddenState.Concealed -> "x".repeat(PASSWORD_CONCEALED_LENGTH)
        is UIHiddenState.Revealed -> value.clearText
        is UIHiddenState.Empty -> ""
    }
}

@Composable
private fun PasswordInputLabel(passwordStrength: PasswordStrength, modifier: Modifier = Modifier) {
    val text = stringResource(id = R.string.field_password_title)

    when (passwordStrength) {
        PasswordStrength.None -> ProtonTextFieldLabel(
            text = text,
            modifier = modifier
        )

        PasswordStrength.Strong,
        PasswordStrength.Vulnerable,
        PasswordStrength.Weak -> PassPasswordStrengthLabel(
            passwordStrength = passwordStrength,
            modifier = modifier,
            labelPrefix = text
        )
    }
}

@Composable
fun PasswordInputLeadingIcon(passwordStrength: PasswordStrength, modifier: Modifier = Modifier) {
    when (passwordStrength) {
        PasswordStrength.None -> Icon(
            modifier = modifier,
            painter = painterResource(me.proton.core.presentation.R.drawable.ic_proton_key),
            tint = ProtonTheme.colors.iconWeak,
            contentDescription = null
        )

        PasswordStrength.Strong,
        PasswordStrength.Vulnerable,
        PasswordStrength.Weak -> PassPasswordStrengthIcon(
            passwordStrength = passwordStrength,
            modifier = modifier
        )
    }
}

class ThemePasswordInputPreviewProvider :
    ThemePairPreviewProvider<PasswordInputPreviewParams>(PasswordInputPreviewProvider())

@Preview
@Composable
fun PasswordInputPreview(
    @PreviewParameter(ThemePasswordInputPreviewProvider::class) input: Pair<Boolean, PasswordInputPreviewParams>
) {
    PassTheme(isDark = input.first) {
        Surface {
            PasswordInputContent(
                value = input.second.hiddenState,
                revision = 0,
                passwordStrength = input.second.passwordStrength,
                passwordChecks = input.second.passwordChecks,
                arePasswordChecksVisible = input.second.arePasswordChecksVisible,
                placeholder = stringResource(id = R.string.field_password_hint),
                isEditAllowed = input.second.isEditAllowed,
                showLeadingIcon = true,
                focusRequester = remember { FocusRequester() },
                onChange = {},
                onFocusChange = {}
            )
        }
    }
}
