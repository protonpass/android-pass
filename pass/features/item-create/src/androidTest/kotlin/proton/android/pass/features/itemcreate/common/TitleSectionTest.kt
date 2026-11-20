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
import androidx.compose.ui.input.key.Key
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
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.composecomponents.impl.form.TitleSection
import proton.android.pass.test.HiltComponentActivity
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@HiltAndroidTest
class TitleSectionTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltComponentActivity>()

    private val changes = mutableListOf<String>()
    private var doneClicks = 0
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
    fun enterCallsOnDoneClickWhenNotMovingToTheNextField() {
        show(moveToNextOnEnter = false)
        field().performTextInput("abcd")
        composeTestRule.waitForIdle()

        field().performKeyInput { pressKey(Key.Enter) }
        composeTestRule.waitForIdle()

        assertEquals(1, doneClicks)
        assertEquals("abcd", fieldText())
    }

    @Test
    fun aNewlineInsertedMidTextNeverReachesTheHostOrTheField() {
        show()
        typeAbcdAndPlaceCursorAfterB()

        field().performTextInput("\n")
        composeTestRule.waitForIdle()

        assertTrue(changes.none { it.contains('\n') })
        assertTrue(!fieldText().contains('\n'))
    }

    @Test
    fun enterMovesFocusToTheNextFieldWhenMovingToTheNextOnEnter() {
        showWithNextField()
        titleNode().performTextInput("abcd")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(NEXT_FIELD_TAG).assertIsNotFocused()

        titleNode().performKeyInput { pressKey(Key.Enter) }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(NEXT_FIELD_TAG).assertIsFocused()
        assertEquals(0, doneClicks)
        assertEquals("abcd", changes.last())
    }

    @Test
    fun softKeyboardNextMovesFocusToTheNextField() {
        showWithNextField()
        titleNode().performTextInput("abcd")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(NEXT_FIELD_TAG).assertIsNotFocused()

        titleNode().performImeAction()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(NEXT_FIELD_TAG).assertIsFocused()
        assertEquals(0, doneClicks)
    }

    @Test
    fun softKeyboardDoneCallsOnDoneClickWhenNotMovingToTheNextField() {
        show(moveToNextOnEnter = false)
        field().performTextInput("abcd")
        composeTestRule.waitForIdle()

        field().performImeAction()
        composeTestRule.waitForIdle()

        assertEquals(1, doneClicks)
        assertEquals("abcd", fieldText())
    }

    private fun showWithNextField() {
        composeTestRule.setContent {
            PassTheme {
                Column {
                    TitleSection(
                        value = hostValue,
                        onTitleRequiredError = false,
                        moveToNextOnEnter = true,
                        onChange = ::onTyped,
                        onDoneClick = { doneClicks++ }
                    )
                    BasicTextField(
                        state = rememberTextFieldState(),
                        modifier = Modifier.testTag(NEXT_FIELD_TAG)
                    )
                }
            }
        }
    }

    private fun titleNode(): SemanticsNodeInteraction = composeTestRule.onAllNodes(hasSetTextAction())[0]

    private fun show(moveToNextOnEnter: Boolean = true) {
        composeTestRule.setContent {
            PassTheme {
                TitleSection(
                    value = hostValue,
                    onTitleRequiredError = false,
                    moveToNextOnEnter = moveToNextOnEnter,
                    onChange = ::onTyped,
                    onDoneClick = { doneClicks++ }
                )
            }
        }
    }

    private fun typeAbcdAndPlaceCursorAfterB() {
        field().performTextInput("abcd")
        composeTestRule.waitForIdle()
        field().performTextInputSelection(TextRange(2))
        composeTestRule.waitForIdle()
    }

    private fun onTyped(text: String) {
        changes.add(text)
        hostValue = text
    }

    private fun field(): SemanticsNodeInteraction = composeTestRule.onNode(hasSetTextAction())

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
        const val LOADED = "loaded value"
        const val SETTLE_WAIT_MILLIS = 1300L
    }
}
