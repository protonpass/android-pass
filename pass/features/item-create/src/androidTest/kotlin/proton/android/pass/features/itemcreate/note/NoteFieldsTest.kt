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

package proton.android.pass.features.itemcreate.note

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
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.test.HiltComponentActivity
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@HiltAndroidTest
class NoteFieldsTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltComponentActivity>()

    private val changes = mutableListOf<String>()
    private var hostValue by mutableStateOf("")

    @Before
    fun setup() {
        hiltRule.inject()
        composeTestRule.setContent {
            PassTheme {
                RoundedNoteSection(
                    value = hostValue,
                    onChange = ::onTyped
                )
            }
        }
    }

    @Test
    fun insertMidTextKeepsTheCursorAfterTheInsertedCharacter() {
        typeAbcdAndPlaceCursorAfterB()

        field().performTextInput("X")
        composeTestRule.waitForIdle()

        assertEquals("abXcd", fieldText())
        assertEquals(TextRange(3), fieldSelection())
        assertEquals("abXcd", changes.last())
    }

    @Test
    fun cursorStaysPutAfterTheEchoSettleWindowHasPassed() {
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
    fun keepsTheNewlineInsertedMidText() {
        typeAbcdAndPlaceCursorAfterB()

        field().performTextInput("\n")
        composeTestRule.waitForIdle()

        assertEquals("ab\ncd", fieldText())
        assertEquals("ab\ncd", changes.last())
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
        const val LOADED = "loaded value"
        const val SETTLE_WAIT_MILLIS = 1300L
    }
}
