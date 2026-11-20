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

package proton.android.pass.features.itemcreate.identity

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.features.itemcreate.identity.ui.inputfields.CityInput
import proton.android.pass.features.itemcreate.identity.ui.inputfields.FirstNameInput
import proton.android.pass.test.HiltComponentActivity
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@HiltAndroidTest
class IdentityInputsTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltComponentActivity>()

    private val firstNameChanges = mutableListOf<String>()
    private val cityChanges = mutableListOf<String>()
    private val firstNameFocusEvents = mutableListOf<Boolean>()
    private var firstName by mutableStateOf("")
    private var city by mutableStateOf("")

    @Test
    fun insertMidTextKeepsTheCursorAfterTheInsertedCharacter() {
        show()
        typeAbcdAndPlaceCursorAfterB(firstNameField())

        firstNameField().performTextInput("X")
        composeTestRule.waitForIdle()

        assertEquals("abXcd", textOf(firstNameField()))
        assertEquals(TextRange(3), selectionOf(firstNameField()))
        assertEquals("abXcd", firstNameChanges.last())
    }

    @Test
    fun cursorStaysPutAfterTheEchoSettleWindowHasPassed() {
        show()
        typeAbcdAndPlaceCursorAfterB(firstNameField())
        firstNameField().performTextInput("X")
        composeTestRule.waitForIdle()

        Thread.sleep(SETTLE_WAIT_MILLIS)
        composeTestRule.waitForIdle()

        assertEquals("abXcd", textOf(firstNameField()))
        assertEquals(TextRange(3), selectionOf(firstNameField()))
    }

    @Test
    fun showsAValueThatArrivesAfterTheUserStartedTyping() {
        show()
        firstNameField().performTextInput("a")
        composeTestRule.waitForIdle()
        firstNameChanges.clear()

        firstName = LOADED
        composeTestRule.waitForIdle()

        assertEquals(LOADED, textOf(firstNameField()))
        assertEquals(TextRange(LOADED.length), selectionOf(firstNameField()))
        assertTrue(firstNameChanges.isEmpty())
    }

    @Test
    fun aFieldWithoutAFocusCallbackKeepsTheCursorAfterAMidTextInsert() {
        show()
        typeAbcdAndPlaceCursorAfterB(cityField())

        cityField().performTextInput("X")
        composeTestRule.waitForIdle()
        Thread.sleep(SETTLE_WAIT_MILLIS)
        composeTestRule.waitForIdle()

        assertEquals("abXcd", textOf(cityField()))
        assertEquals(TextRange(3), selectionOf(cityField()))
        assertEquals("abXcd", cityChanges.last())
    }

    @Test
    fun softKeyboardNextMovesFocusFromOneIdentityFieldToTheNext() {
        show()
        firstNameField().performTextInput("abcd")
        composeTestRule.waitForIdle()
        cityField().assertIsNotFocused()

        firstNameField().performImeAction()
        composeTestRule.waitForIdle()

        cityField().assertIsFocused()
        assertEquals("abcd", textOf(firstNameField()))
        assertEquals(true, firstNameFocusEvents.first())
        assertEquals(false, firstNameFocusEvents.last())
    }

    private fun show() {
        composeTestRule.setContent {
            PassTheme {
                Column {
                    FirstNameInput(
                        value = firstName,
                        enabled = true,
                        onChange = {
                            firstNameChanges.add(it)
                            firstName = it
                        },
                        onFocusChange = { firstNameFocusEvents.add(it) }
                    )
                    CityInput(
                        value = city,
                        enabled = true,
                        onChange = {
                            cityChanges.add(it)
                            city = it
                        }
                    )
                }
            }
        }
    }

    private fun typeAbcdAndPlaceCursorAfterB(field: SemanticsNodeInteraction) {
        field.performTextInput("abcd")
        composeTestRule.waitForIdle()
        field.performTextInputSelection(TextRange(2))
        composeTestRule.waitForIdle()
    }

    private fun firstNameField(): SemanticsNodeInteraction = composeTestRule.onAllNodes(hasSetTextAction())[0]

    private fun cityField(): SemanticsNodeInteraction = composeTestRule.onAllNodes(hasSetTextAction())[1]

    private fun nodeOf(field: SemanticsNodeInteraction): SemanticsNode = field.fetchSemanticsNode()

    private fun textOf(field: SemanticsNodeInteraction): String = nodeOf(field)
        .config
        .getOrNull(SemanticsProperties.EditableText)
        ?.text
        .orEmpty()

    private fun selectionOf(field: SemanticsNodeInteraction): TextRange? = nodeOf(field)
        .config
        .getOrNull(SemanticsProperties.TextSelectionRange)

    private companion object {
        const val LOADED = "loaded value"
        const val SETTLE_WAIT_MILLIS = 1300L
    }
}
