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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.composecomponents.impl.form.EmailInput
import proton.android.pass.test.HiltComponentActivity
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@HiltAndroidTest
class EmailInputTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltComponentActivity>()

    private val changes = mutableListOf<String>()
    private var hostValue by mutableStateOf("")

    @Test
    fun insertMidTextKeepsTheCursorAfterTheInsertedCharacter() {
        show()
        typeAbcdAndPlaceCursorAfterB()

        field().performTextInput("X")
        composeTestRule.waitForIdle()

        assertEquals("abXcd", fieldText())
        assertEquals(TextRange(3), fieldSelection())
        assertEquals("abXcd", changes.last())
    }

    @Test
    fun cursorStaysPutAfterTheEchoSettleWindowHasPassed() {
        show()
        typeAbcdAndPlaceCursorAfterB()
        field().performTextInput("X")
        composeTestRule.waitForIdle()

        Thread.sleep(SETTLE_WAIT_MILLIS)
        composeTestRule.waitForIdle()

        assertEquals("abXcd", fieldText())
        assertEquals(TextRange(3), fieldSelection())
    }

    @Test
    fun aHostThatTrimsTheValueEndsUpWithTheTrimmedTextAndCursorAtTheEnd() {
        show(rewrite = { it.trim() })
        field().performTextInput("abcd ")
        composeTestRule.waitForIdle()

        Thread.sleep(SETTLE_WAIT_MILLIS)
        composeTestRule.waitForIdle()

        assertEquals("abcd", fieldText())
        assertEquals(TextRange(4), fieldSelection())
    }

    @Test
    fun showsAValueThatArrivesAfterTheUserStartedTyping() {
        show()
        field().performTextInput("a")
        composeTestRule.waitForIdle()
        changes.clear()

        hostValue = LOADED
        composeTestRule.waitForIdle()

        assertEquals(LOADED, fieldText())
        assertEquals(TextRange(LOADED.length), fieldSelection())
        assertTrue(changes.isEmpty())
    }

    @Test
    fun aPlainEmailFieldIsNotFlaggedAsAPassword() {
        show()

        assertTrue(SemanticsProperties.Password !in fieldNode().config)
    }

    @Test
    fun softKeyboardNextMovesFocusToTheNextField() {
        showWithNextField()
        field().performTextInput("abcd")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(NEXT_FIELD_TAG).assertIsNotFocused()

        field().performImeAction()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(NEXT_FIELD_TAG).assertIsFocused()
        assertEquals("abcd", fieldText())
    }

    private fun show(rewrite: (String) -> String = { it }) {
        composeTestRule.setContent {
            PassTheme {
                EmailInput(
                    value = hostValue,
                    onChange = { onTyped(stored = rewrite(it), typed = it) }
                )
            }
        }
    }

    private fun showWithNextField() {
        composeTestRule.setContent {
            PassTheme {
                Column {
                    EmailInput(
                        value = hostValue,
                        onChange = { onTyped(stored = it, typed = it) }
                    )
                    BasicTextField(
                        state = rememberTextFieldState(),
                        modifier = Modifier.testTag(NEXT_FIELD_TAG)
                    )
                }
            }
        }
    }

    private fun onTyped(stored: String, typed: String) {
        changes.add(typed)
        hostValue = stored
    }

    private fun typeAbcdAndPlaceCursorAfterB() {
        field().performTextInput("abcd")
        composeTestRule.waitForIdle()
        field().performTextInputSelection(TextRange(2))
        composeTestRule.waitForIdle()
    }

    private fun field(): SemanticsNodeInteraction = composeTestRule.onAllNodes(hasSetTextAction())[0]

    private fun fieldNode(): SemanticsNode = field().fetchSemanticsNode()

    private fun fieldText(): String = fieldNode()
        .config
        .getOrNull(SemanticsProperties.EditableText)
        ?.text
        .orEmpty()

    private fun fieldSelection(): TextRange? = fieldNode()
        .config
        .getOrNull(SemanticsProperties.TextSelectionRange)

    private companion object {
        const val NEXT_FIELD_TAG = "nextField"
        const val LOADED = "loaded@example.com"
        const val SETTLE_WAIT_MILLIS = 1300L
    }
}
