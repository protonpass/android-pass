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

package proton.android.pass.features.itemcreate.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.material.Text
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextStyle
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.composecomponents.impl.form.ProtonStateTextField
import proton.android.pass.test.HiltComponentActivity
import kotlin.test.assertEquals

@HiltAndroidTest
class ProtonStateTextFieldKeyboardActionTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltComponentActivity>()

    private var keyboardActions = 0

    @Test
    fun moveToNextOnEnterMovesFocusToTheNextField() {
        show(moveToNextOnEnter = true)
        field().performTextInput("abcd")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(NEXT_FIELD_TAG).assertIsNotFocused()

        field().performImeAction()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(NEXT_FIELD_TAG).assertIsFocused()
    }

    @Test
    fun moveToNextOnEnterTakesPrecedenceOverTheKeyboardAction() {
        show(moveToNextOnEnter = true, onKeyboardAction = { keyboardActions++ })
        field().performTextInput("abcd")
        composeTestRule.waitForIdle()

        field().performImeAction()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(NEXT_FIELD_TAG).assertIsFocused()
        assertEquals(0, keyboardActions)
    }

    @Test
    fun theKeyboardActionRunsAndFocusStaysWhenMoveToNextOnEnterIsOff() {
        show(moveToNextOnEnter = false, onKeyboardAction = { keyboardActions++ })
        field().performTextInput("abcd")
        composeTestRule.waitForIdle()

        field().performImeAction()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(NEXT_FIELD_TAG).assertIsNotFocused()
        assertEquals(1, keyboardActions)
    }

    private fun show(moveToNextOnEnter: Boolean, onKeyboardAction: (() -> Unit)? = null) {
        composeTestRule.setContent {
            PassTheme {
                Column {
                    ProtonStateTextField(
                        value = "",
                        textStyle = TextStyle.Default,
                        onChange = {},
                        placeholder = { Text("placeholder") },
                        moveToNextOnEnter = moveToNextOnEnter,
                        onKeyboardAction = onKeyboardAction
                    )
                    BasicTextField(
                        state = rememberTextFieldState(),
                        modifier = Modifier.testTag(NEXT_FIELD_TAG)
                    )
                }
            }
        }
    }

    private fun field(): SemanticsNodeInteraction = composeTestRule.onAllNodes(hasSetTextAction())[0]

    private companion object {
        const val NEXT_FIELD_TAG = "nextField"
    }
}
