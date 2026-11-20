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

package proton.android.pass.features.itemcreate.creditcard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import org.junit.Rule
import org.junit.Test
import proton.android.pass.commonui.api.PassTheme
import proton.android.pass.test.HiltComponentActivity
import kotlin.test.assertEquals

@HiltAndroidTest
class CardInputsTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<HiltComponentActivity>()

    private val changes = mutableListOf<String>()
    private var hostValue by mutableStateOf("")

    @Test
    fun cardNumberIsShownInGroupsOfFourWhileTheHostKeepsTheRawDigits() {
        showCardNumber()

        field().performTextInput("1234567890123456")
        composeTestRule.waitForIdle()

        assertEquals("1234 5678 9012 3456", fieldText())
        assertEquals("1234567890123456", changes.last())
        assertEquals("1234567890123456", hostValue)
    }

    @Test
    fun cardNumberShortInputHasNoTrailingSeparator() {
        showCardNumber()

        field().performTextInput("1234")
        composeTestRule.waitForIdle()

        assertEquals("1234", fieldText())

        field().performTextInput("5")
        composeTestRule.waitForIdle()

        assertEquals("1234 5", fieldText())
    }

    @Test
    fun cardNumberInsertMidTextKeepsTheCursorAfterTheInsertedDigit() {
        showCardNumber()
        field().performTextInput("12345678")
        composeTestRule.waitForIdle()
        field().performTextInputSelection(TextRange(2))
        composeTestRule.waitForIdle()

        field().performTextInput("9")
        composeTestRule.waitForIdle()

        assertEquals("1293 4567 8", fieldText())
        assertEquals("129345678", hostValue)
        assertEquals(TextRange(3), fieldSelection())
    }

    @Test
    fun expirationDateIsShownWithTheSeparatorAfterTheMonth() {
        showExpirationDate()

        field().performTextInput("12")
        composeTestRule.waitForIdle()
        assertEquals("12", fieldText())

        field().performTextInput("48")
        composeTestRule.waitForIdle()

        assertEquals("12 / 48", fieldText())
        assertEquals("1248", changes.last())
    }

    private fun showCardNumber() {
        composeTestRule.setContent {
            PassTheme {
                CardNumberInput(
                    value = hostValue,
                    enabled = true,
                    onChange = {
                        changes.add(it)
                        hostValue = it
                    }
                )
            }
        }
    }

    private fun showExpirationDate() {
        composeTestRule.setContent {
            PassTheme {
                CardExpirationDateInput(
                    value = hostValue,
                    enabled = true,
                    hasError = false,
                    onChange = {
                        changes.add(it)
                        hostValue = it
                    }
                )
            }
        }
    }

    private fun field(): SemanticsNodeInteraction = composeTestRule.onAllNodes(hasSetTextAction())[0]

    private fun fieldText(): String = field().fetchSemanticsNode()
        .config
        .getOrNull(SemanticsProperties.EditableText)
        ?.text
        .orEmpty()

    private fun fieldSelection(): TextRange? = field().fetchSemanticsNode()
        .config
        .getOrNull(SemanticsProperties.TextSelectionRange)
}
