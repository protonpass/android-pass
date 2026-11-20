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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.test.HiltComponentActivity
import kotlin.test.assertEquals

@HiltAndroidTest
class AliasPrefixTextFieldTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltComponentActivity>()

    private val changes = mutableListOf<String>()
    private var hostPrefix by mutableStateOf("")

    @Before
    fun setup() {
        hiltRule.inject()
        composeTestRule.setContent {
            PassTheme {
                AliasPrefixTextField(
                    prefix = hostPrefix,
                    textStyle = TextStyle.Default,
                    onChange = {
                        changes.add(it)
                        hostPrefix = it
                    },
                    onDone = {}
                )
            }
        }
    }

    @Test
    fun cursorStaysPutAfterTheEchoSettleWindowHasPassed() {
        typeAndPlaceCursor(text = "abcd", cursor = 2)
        field().performTextInput("X")
        composeTestRule.waitForIdle()

        Thread.sleep(SETTLE_WAIT_MILLIS)
        composeTestRule.waitForIdle()

        assertEquals("abxcd", fieldText())
        assertEquals(TextRange(3), fieldSelection())
    }

    @Test
    fun capitalInTheMiddleIsLowercasedAndTheCursorStaysAfterIt() {
        typeAndPlaceCursor(text = "abcd", cursor = 2)

        field().performTextInput("X")
        composeTestRule.waitForIdle()

        assertEquals("abxcd", fieldText())
        assertEquals(TextRange(3), fieldSelection())
        assertEquals("abxcd", changes.last())
    }

    @Test
    fun spaceInTheMiddleIsStrippedAndTheCursorStaysWhereItWas() {
        typeAndPlaceCursor(text = "abcd", cursor = 2)

        field().performTextInput(" ")
        composeTestRule.waitForIdle()

        assertEquals("abcd", fieldText())
        assertEquals(TextRange(2), fieldSelection())
    }

    @Test
    fun capitalAtTheStartKeepsTheCursorRightAfterIt() {
        typeAndPlaceCursor(text = "abcd", cursor = 0)

        field().performTextInput("X")
        composeTestRule.waitForIdle()

        assertEquals("xabcd", fieldText())
        assertEquals(TextRange(1), fieldSelection())
    }

    private fun typeAndPlaceCursor(text: String, cursor: Int) {
        field().performTextInput(text)
        composeTestRule.waitForIdle()
        field().performTextInputSelection(TextRange(cursor))
        composeTestRule.waitForIdle()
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
        const val SETTLE_WAIT_MILLIS = 1300L
    }
}
